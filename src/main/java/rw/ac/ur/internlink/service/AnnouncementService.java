package rw.ac.ur.internlink.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ac.ur.internlink.domain.Announcement;
import rw.ac.ur.internlink.domain.Audience;
import rw.ac.ur.internlink.domain.Role;
import rw.ac.ur.internlink.dto.MiscDtos.AnnouncementRequest;
import rw.ac.ur.internlink.dto.MiscDtos.AnnouncementResponse;
import rw.ac.ur.internlink.repo.AnnouncementRepository;
import rw.ac.ur.internlink.repo.UserRepository;

import java.time.LocalDate;
import java.util.List;

@Service
public class AnnouncementService {

    private final AnnouncementRepository announcements;
    private final UserRepository users;
    private final Mappers mappers;
    private final AuditService audit;

    public AnnouncementService(AnnouncementRepository announcements, UserRepository users, Mappers mappers,
                               AuditService audit) {
        this.announcements = announcements;
        this.users = users;
        this.mappers = mappers;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<AnnouncementResponse> activeFor(Role role) {
        List<Audience> audiences = switch (role == null ? Role.SUPER_ADMIN : role) {
            case STUDENT -> List.of(Audience.ALL, Audience.STUDENTS);
            case COMPANY -> List.of(Audience.ALL, Audience.COMPANIES);
            default -> List.of(Audience.ALL, Audience.STUDENTS, Audience.COMPANIES);
        };
        return announcements.findActive(audiences, LocalDate.now()).stream().map(mappers::announcement).toList();
    }

    @Transactional(readOnly = true)
    public List<AnnouncementResponse> publicOnes() {
        return announcements.findActive(List.of(Audience.ALL), LocalDate.now()).stream()
                .limit(1).map(mappers::announcement).toList();
    }

    @Transactional(readOnly = true)
    public List<AnnouncementResponse> all() {
        return announcements.findAllByOrderByCreatedAtDesc().stream().map(mappers::announcement).toList();
    }

    @Transactional
    public AnnouncementResponse create(Long actorId, AnnouncementRequest req) {
        Announcement a = new Announcement();
        apply(a, req);
        a.setCreatedBy(users.getReferenceById(actorId));
        announcements.save(a);
        audit.log(actorId, "CREATE_ANNOUNCEMENT", "ANNOUNCEMENT", a.getId(), a.getTitle());
        return mappers.announcement(a);
    }

    @Transactional
    public AnnouncementResponse update(Long actorId, Long id, AnnouncementRequest req) {
        Announcement a = announcements.findById(id)
                .orElseThrow(() -> ApiException.notFound("We could not find that announcement."));
        apply(a, req);
        audit.log(actorId, "UPDATE_ANNOUNCEMENT", "ANNOUNCEMENT", a.getId(), a.getTitle());
        return mappers.announcement(a);
    }

    @Transactional
    public void delete(Long actorId, Long id) {
        Announcement a = announcements.findById(id)
                .orElseThrow(() -> ApiException.notFound("We could not find that announcement."));
        announcements.delete(a);
        audit.log(actorId, "DELETE_ANNOUNCEMENT", "ANNOUNCEMENT", id, a.getTitle());
    }

    private void apply(Announcement a, AnnouncementRequest req) {
        a.setTitle(req.title().trim());
        a.setBody(InternshipService.blankToNull(req.body()));
        a.setAudience(req.audience());
        a.setActive(req.active() == null || req.active());
        a.setExpiresAt(req.expiresAt());
    }
}
