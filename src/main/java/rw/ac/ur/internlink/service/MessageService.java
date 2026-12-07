package rw.ac.ur.internlink.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ac.ur.internlink.domain.*;
import rw.ac.ur.internlink.dto.MiscDtos.MessageResponse;
import rw.ac.ur.internlink.dto.MiscDtos.ThreadResponse;
import rw.ac.ur.internlink.repo.ApplicationRepository;
import rw.ac.ur.internlink.repo.MessageRepository;
import rw.ac.ur.internlink.security.AuthUser;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** One conversation per application, between the student and the company. Live over /user/queue/messages. */
@Service
public class MessageService {

    private final MessageRepository messages;
    private final ApplicationRepository applications;
    private final Lookup lookup;
    private final Mappers mappers;
    private final NotificationService notifications;

    public MessageService(MessageRepository messages, ApplicationRepository applications, Lookup lookup,
                          Mappers mappers, NotificationService notifications) {
        this.messages = messages;
        this.applications = applications;
        this.lookup = lookup;
        this.mappers = mappers;
        this.notifications = notifications;
    }

    private Application access(AuthUser me, Long applicationId) {
        return switch (me.role()) {
            case STUDENT -> lookup.studentApplication(me.id(), applicationId);
            case COMPANY -> lookup.companyApplication(me.id(), applicationId);
            default -> throw ApiException.forbidden("forbidden", "Only the student and the company can see this conversation.");
        };
    }

    @Transactional(readOnly = true)
    public List<ThreadResponse> threads(AuthUser me) {
        List<Long> ids = switch (me.role()) {
            case STUDENT -> messages.threadIdsForStudent(me.id());
            case COMPANY -> messages.threadIdsForCompany(me.id());
            default -> List.of();
        };
        return applications.findAllById(ids).stream()
                .map(a -> thread(me, a))
                .sorted(Comparator.comparing((ThreadResponse t) ->
                        t.lastMessage() == null ? Instant.EPOCH : t.lastMessage().createdAt()).reversed())
                .toList();
    }

    @Transactional(readOnly = true)
    public ThreadResponse threadInfo(AuthUser me, Long applicationId) {
        return thread(me, access(me, applicationId));
    }

    private ThreadResponse thread(AuthUser me, Application a) {
        String student = a.getStudent().getUser().getFullName();
        String company = a.getInternship().getCompany().getName();
        MessageResponse last = messages.findFirstByApplicationIdOrderByCreatedAtDesc(a.getId())
                .map(mappers::message).orElse(null);
        long unread = messages.countByApplicationIdAndSenderIdNotAndReadAtIsNull(a.getId(), me.id());
        return new ThreadResponse(a.getId(), a.getInternship().getTitle(), company, student,
                me.role() == Role.STUDENT ? company : student, a.getStatus(), last, unread);
    }

    @Transactional
    public List<MessageResponse> messages(AuthUser me, Long applicationId) {
        Application a = access(me, applicationId);
        if (messages.markRead(a.getId(), me.id(), Instant.now()) > 0) {
            notifications.push(otherParty(a, me.id()).getId(), "/queue/read", Map.of("applicationId", a.getId()));
        }
        return messages.findByApplicationIdOrderByCreatedAtAsc(a.getId()).stream().map(mappers::message).toList();
    }

    @Transactional
    public MessageResponse send(AuthUser me, Long applicationId, String body) {
        Application a = access(me, applicationId);
        User sender = lookup.user(me.id());
        User recipient = otherParty(a, me.id());
        boolean firstUnread = messages.countByApplicationIdAndSenderIdNotAndReadAtIsNull(a.getId(), recipient.getId()) == 0;
        Message m = messages.save(new Message(a, sender, body.trim()));
        MessageResponse payload = mappers.message(m);
        notifications.push(sender.getId(), "/queue/messages", payload);
        notifications.push(recipient.getId(), "/queue/messages", payload);
        if (firstUnread) {
            String from = me.role() == Role.STUDENT ? sender.getFullName() : a.getInternship().getCompany().getName();
            String link = (recipient.getRole() == Role.STUDENT ? "/student/messages?thread=" : "/company/messages?thread=")
                    + a.getId();
            notifications.notify(recipient, "NEW_MESSAGE", Map.of("from", from, "internship", a.getInternship().getTitle()), link);
        }
        return payload;
    }

    @Transactional(readOnly = true)
    public long unread(AuthUser me) {
        return switch (me.role()) {
            case STUDENT -> messages.unreadForStudent(me.id());
            case COMPANY -> messages.unreadForCompany(me.id());
            default -> 0;
        };
    }

    private static User otherParty(Application a, Long userId) {
        User student = a.getStudent().getUser();
        return student.getId().equals(userId) ? a.getInternship().getCompany().getUser() : student;
    }
}
