package rw.ac.ur.internlink.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ac.ur.internlink.domain.Role;
import rw.ac.ur.internlink.domain.User;
import rw.ac.ur.internlink.dto.MiscDtos.AuditRow;
import rw.ac.ur.internlink.dto.MiscDtos.CreateUserRequest;
import rw.ac.ur.internlink.dto.MiscDtos.UserRow;
import rw.ac.ur.internlink.dto.PageResponse;
import rw.ac.ur.internlink.repo.AuditLogRepository;
import rw.ac.ur.internlink.repo.UserRepository;

import java.util.Locale;
import java.util.Set;

/** Super admin: every account, staff accounts and the audit log. */
@Service
public class AdminService {

    private static final Set<Role> STAFF = Set.of(Role.COORDINATOR, Role.SUPER_ADMIN);

    private final UserRepository users;
    private final AuditLogRepository auditLogs;
    private final PasswordEncoder encoder;
    private final Mappers mappers;
    private final MailService mail;
    private final EmailTemplates templates;
    private final AuditService audit;

    public AdminService(UserRepository users, AuditLogRepository auditLogs, PasswordEncoder encoder, Mappers mappers,
                        MailService mail, EmailTemplates templates, AuditService audit) {
        this.users = users;
        this.auditLogs = auditLogs;
        this.encoder = encoder;
        this.mappers = mappers;
        this.mail = mail;
        this.templates = templates;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserRow> users(String q, Role role, Boolean enabled, int page, int size) {
        Specification<User> spec = (root, query, cb) -> cb.conjunction();
        if (role != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("role"), role));
        }
        if (enabled != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("enabled"), enabled));
        }
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.or(cb.like(cb.lower(root.<String>get("fullName")), like),
                    cb.like(cb.lower(root.<String>get("email")), like)));
        }
        Page<User> result = users.findAll(spec, PageRequest.of(Math.max(page, 0), InternshipService.clamp(size),
                Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.of(result, result.getContent().stream().map(mappers::userRow).toList());
    }

    @Transactional
    public UserRow createStaff(Long actorId, CreateUserRequest req) {
        if (!STAFF.contains(req.role())) {
            throw ApiException.badRequest("bad_role",
                    "Create coordinators and super admins here. Students and companies sign up themselves.");
        }
        String email = AuthService.normalizeEmail(req.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("email_taken", "An account with this email already exists.");
        }
        User u = new User();
        u.setFullName(req.fullName().trim());
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(req.password()));
        u.setRole(req.role());
        u.setEmailVerified(true);
        users.save(u);
        mail.send(u.getEmail(), templates.welcomeStaff(u.getLocale(), u.getFullName(),
                req.role() == Role.SUPER_ADMIN ? "super admin" : "coordinator"));
        audit.log(actorId, "CREATE_USER", "USER", u.getId(), req.role() + " " + email);
        return mappers.userRow(u);
    }

    @Transactional
    public UserRow setEnabled(Long actorId, Long id, boolean enabled) {
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("We could not find that account."));
        if (u.getId().equals(actorId) && !enabled) {
            throw ApiException.badRequest("self", "You cannot turn off your own account.");
        }
        if (!enabled && u.getRole() == Role.SUPER_ADMIN && activeAdmins() <= 1) {
            throw ApiException.badRequest("last_admin", "Keep at least one active super admin.");
        }
        u.setEnabled(enabled);
        audit.log(actorId, enabled ? "ENABLE_USER" : "DISABLE_USER", "USER", id, u.getEmail());
        return mappers.userRow(u);
    }

    @Transactional
    public UserRow setRole(Long actorId, Long id, Role role) {
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("We could not find that account."));
        if (!STAFF.contains(u.getRole()) || !STAFF.contains(role)) {
            throw ApiException.badRequest("bad_role", "Only staff accounts can switch between coordinator and super admin.");
        }
        if (u.getRole() == Role.SUPER_ADMIN && role != Role.SUPER_ADMIN && activeAdmins() <= 1) {
            throw ApiException.badRequest("last_admin", "Keep at least one active super admin.");
        }
        u.setRole(role);
        audit.log(actorId, "CHANGE_ROLE", "USER", id, u.getEmail() + " -> " + role);
        return mappers.userRow(u);
    }

    @Transactional
    public void delete(Long actorId, Long id) {
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("We could not find that account."));
        if (u.getId().equals(actorId)) {
            throw ApiException.badRequest("self", "You cannot delete your own account.");
        }
        if (u.getRole() == Role.SUPER_ADMIN && activeAdmins() <= 1) {
            throw ApiException.badRequest("last_admin", "Keep at least one active super admin.");
        }
        users.delete(u);
        audit.log(actorId, "DELETE_USER", "USER", id, u.getEmail());
    }

    private long activeAdmins() {
        return users.count((root, q, cb) -> cb.and(cb.equal(root.get("role"), Role.SUPER_ADMIN),
                cb.isTrue(root.<Boolean>get("enabled"))));
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditRow> auditLog(int page, int size) {
        var result = auditLogs.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(page, 0), InternshipService.clamp(size)));
        return PageResponse.of(result, result.getContent().stream().map(l -> new AuditRow(l.getId(),
                l.getActor() == null ? null : l.getActor().getFullName(),
                l.getActor() == null ? null : l.getActor().getEmail(),
                l.getAction(), l.getTargetType(), l.getTargetId(), l.getDetails(), l.getCreatedAt())).toList());
    }
}
