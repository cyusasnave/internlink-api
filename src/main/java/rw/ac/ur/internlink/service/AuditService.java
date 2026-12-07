package rw.ac.ur.internlink.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ac.ur.internlink.domain.AuditLog;
import rw.ac.ur.internlink.repo.AuditLogRepository;
import rw.ac.ur.internlink.repo.UserRepository;

@Service
public class AuditService {

    private final AuditLogRepository logs;
    private final UserRepository users;

    public AuditService(AuditLogRepository logs, UserRepository users) {
        this.logs = logs;
        this.users = users;
    }

    @Transactional
    public void log(Long actorId, String action, String targetType, Long targetId, String details) {
        logs.save(new AuditLog(actorId == null ? null : users.getReferenceById(actorId), action, targetType,
                targetId, details));
    }
}
