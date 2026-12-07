package rw.ac.ur.internlink.service;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ac.ur.internlink.domain.Notification;
import rw.ac.ur.internlink.domain.Role;
import rw.ac.ur.internlink.domain.User;
import rw.ac.ur.internlink.dto.MiscDtos.NotificationResponse;
import rw.ac.ur.internlink.repo.NotificationRepository;
import rw.ac.ur.internlink.repo.UserRepository;

import java.util.List;
import java.util.Map;

/**
 * In-app notifications, pushed live over WebSocket to /user/queue/notifications.
 * Types: NEW_APPLICATION, STATUS_CHANGED, INTERVIEW_SCHEDULED, APPLICATION_WITHDRAWN, NEW_MESSAGE,
 * COMPANY_PENDING, COMPANY_VERIFIED, COMPANY_REJECTED, ANNOUNCEMENT.
 */
@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final SimpMessagingTemplate ws;
    private final Mappers mappers;

    public NotificationService(NotificationRepository notifications, UserRepository users, SimpMessagingTemplate ws,
                               Mappers mappers) {
        this.notifications = notifications;
        this.users = users;
        this.ws = ws;
        this.mappers = mappers;
    }

    @Transactional
    public void notify(User user, String type, Map<String, String> data, String link) {
        Notification saved = notifications.save(new Notification(user, type, mappers.json(data), link));
        NotificationResponse payload = mappers.notification(saved);
        String userId = String.valueOf(user.getId());
        AfterCommit.run(() -> ws.convertAndSendToUser(userId, "/queue/notifications", payload));
    }

    /** Tells every coordinator and super admin. */
    @Transactional
    public void notifyStaff(String type, Map<String, String> data, String link) {
        for (Role role : List.of(Role.COORDINATOR, Role.SUPER_ADMIN)) {
            users.findAll((root, q, cb) -> cb.and(cb.equal(root.get("role"), role), cb.isTrue(root.<Boolean>get("enabled"))))
                    .forEach(u -> notify(u, type, data, link));
        }
    }

    /** Pushes a live event without storing a notification (for example a new chat message). */
    public void push(Long userId, String destination, Object payload) {
        String id = String.valueOf(userId);
        AfterCommit.run(() -> ws.convertAndSendToUser(id, destination, payload));
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(Long userId) {
        return notifications.findTop50ByUserIdOrderByCreatedAtDesc(userId).stream().map(mappers::notification).toList();
    }

    @Transactional(readOnly = true)
    public long unread(Long userId) {
        return notifications.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markRead(Long userId, Long id) {
        Notification n = notifications.findById(id)
                .filter(x -> x.getUser().getId().equals(userId))
                .orElseThrow(() -> ApiException.notFound("We could not find that notification."));
        n.setRead(true);
    }

    @Transactional
    public void markAllRead(Long userId) {
        notifications.markAllRead(userId);
    }
}
