package rw.ac.ur.internlink.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ac.ur.internlink.domain.*;
import rw.ac.ur.internlink.dto.ApplicationDtos.ApplicationSummary;
import rw.ac.ur.internlink.dto.CompanyDtos.CompanyProfileResponse;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipSummary;
import rw.ac.ur.internlink.dto.MiscDtos.ManageStats;
import rw.ac.ur.internlink.dto.MiscDtos.NameCount;
import rw.ac.ur.internlink.dto.MiscDtos.PublicStats;
import rw.ac.ur.internlink.dto.PageResponse;
import rw.ac.ur.internlink.dto.StudentDtos.StudentBrief;
import rw.ac.ur.internlink.dto.StudentDtos.StudentProfileResponse;
import rw.ac.ur.internlink.repo.*;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/** What the School of ICT internship office (and the super admin) can see and do. */
@Service
public class ManageService {

    public record StudentDetail(StudentProfileResponse profile, List<ApplicationSummary> applications) {
    }

    public record CompanyDetail(CompanyProfileResponse profile, List<InternshipSummary> internships) {
    }

    private final UserRepository users;
    private final StudentProfileRepository students;
    private final CompanyRepository companies;
    private final InternshipRepository internships;
    private final ApplicationRepository applications;
    private final Lookup lookup;
    private final Mappers mappers;
    private final NotificationService notifications;
    private final MailService mail;
    private final EmailTemplates templates;
    private final AuditService audit;

    public ManageService(UserRepository users, StudentProfileRepository students, CompanyRepository companies,
                         InternshipRepository internships, ApplicationRepository applications, Lookup lookup,
                         Mappers mappers, NotificationService notifications, MailService mail,
                         EmailTemplates templates, AuditService audit) {
        this.users = users;
        this.students = students;
        this.companies = companies;
        this.internships = internships;
        this.applications = applications;
        this.lookup = lookup;
        this.mappers = mappers;
        this.notifications = notifications;
        this.mail = mail;
        this.templates = templates;
        this.audit = audit;
    }

    // ---------- stats ----------

    @Transactional(readOnly = true)
    public ManageStats stats() {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ApplicationStatus s : ApplicationStatus.values()) {
            byStatus.put(s.name(), 0L);
        }
        long total = 0;
        for (Object[] row : applications.countGroupedByStatus()) {
            long n = ((Number) row[1]).longValue();
            byStatus.put(((ApplicationStatus) row[0]).name(), n);
            total += n;
        }
        Map<String, Long> skillCounts = new HashMap<>();
        internships.findAll(InternshipService.visible())
                .forEach(i -> i.getSkills().forEach(s -> skillCounts.merge(s, 1L, Long::sum)));
        Map<String, Long> byDepartment = new HashMap<>();
        applications.findAll((root, q, cb) -> cb.equal(root.get("status"), ApplicationStatus.ACCEPTED))
                .forEach(a -> byDepartment.merge(Optional.ofNullable(a.getStudent().getDepartment()).orElse("Not set"),
                        1L, Long::sum));
        return new ManageStats(
                users.countByRole(Role.STUDENT),
                users.countByRole(Role.COMPANY),
                companies.countByVerificationStatus(VerificationStatus.VERIFIED),
                companies.countByVerificationStatus(VerificationStatus.PENDING),
                internships.count(InternshipService.visible()),
                internships.count(),
                total,
                byStatus,
                byStatus.get(ApplicationStatus.ACCEPTED.name()),
                top(skillCounts, 8),
                top(byDepartment, 10),
                users.countByRole(Role.COORDINATOR),
                users.countByRole(Role.SUPER_ADMIN));
    }

    @Transactional(readOnly = true)
    public PublicStats publicStats() {
        return new PublicStats(users.countByRole(Role.STUDENT),
                companies.countByVerificationStatus(VerificationStatus.VERIFIED),
                internships.count(InternshipService.visible()),
                applications.countByStatus(ApplicationStatus.ACCEPTED));
    }

    private static List<NameCount> top(Map<String, Long> counts, int n) {
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.<String, Long>comparingByKey()))
                .limit(n).map(e -> new NameCount(e.getKey(), e.getValue())).toList();
    }

    // ---------- companies ----------

    @Transactional(readOnly = true)
    public PageResponse<CompanyProfileResponse> companies(String q, VerificationStatus status, int page, int size) {
        Specification<Company> spec = (root, query, cb) -> cb.conjunction();
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("verificationStatus"), status));
        }
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.or(cb.like(cb.lower(root.<String>get("name")), like),
                    cb.like(cb.lower(root.get("user").<String>get("email")), like)));
        }
        Page<Company> result = companies.findAll(spec, PageRequest.of(Math.max(page, 0), InternshipService.clamp(size),
                Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.of(result, result.getContent().stream()
                .map(c -> mappers.companyProfile(c, internships.findByCompanyIdOrderByCreatedAtDesc(c.getId()).size()))
                .toList());
    }

    @Transactional(readOnly = true)
    public CompanyDetail company(Long id) {
        Company c = lookup.company(id);
        List<Internship> list = internships.findByCompanyIdOrderByCreatedAtDesc(id);
        return new CompanyDetail(mappers.companyProfile(c, list.size()), list.stream()
                .map(i -> mappers.internship(i, Mappers.Flags.NONE, applications.countByInternshipId(i.getId()), null))
                .toList());
    }

    @Transactional
    public CompanyProfileResponse verify(Long actorId, Long id, boolean approve, String note) {
        Company c = lookup.company(id);
        User contact = c.getUser();
        if (approve) {
            c.setVerificationStatus(VerificationStatus.VERIFIED);
            c.setVerifiedAt(Instant.now());
            c.setVerificationNote(InternshipService.blankToNull(note));
            notifications.notify(contact, "COMPANY_VERIFIED", Map.of("company", c.getName()), "/company");
            mail.send(contact.getEmail(), templates.companyVerified(contact.getLocale(), contact.getFullName(), c.getName()));
        } else {
            if (note == null || note.isBlank()) {
                throw ApiException.badRequest("note_required", "Tell the company why, so they can fix it.");
            }
            c.setVerificationStatus(VerificationStatus.REJECTED);
            c.setVerifiedAt(null);
            c.setVerificationNote(note.trim());
            notifications.notify(contact, "COMPANY_REJECTED", Map.of("company", c.getName(), "note", note.trim()),
                    "/company/profile");
            mail.send(contact.getEmail(), templates.companyRejected(contact.getLocale(), contact.getFullName(),
                    c.getName(), note.trim()));
        }
        audit.log(actorId, approve ? "VERIFY_COMPANY" : "REJECT_COMPANY", "COMPANY", id, c.getName());
        return mappers.companyProfile(c, internships.findByCompanyIdOrderByCreatedAtDesc(id).size());
    }

    // ---------- students ----------

    @Transactional(readOnly = true)
    public PageResponse<StudentBrief> students(String q, String department, Integer year, int page, int size) {
        Specification<StudentProfile> spec = (root, query, cb) -> cb.conjunction();
        if (department != null && !department.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("department"), department));
        }
        if (year != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("yearOfStudy"), year));
        }
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("user").<String>get("fullName")), like),
                    cb.like(cb.lower(root.get("user").<String>get("email")), like),
                    cb.like(root.<String>get("studentNumber"), like)));
        }
        Page<StudentProfile> result = students.findAll(spec, PageRequest.of(Math.max(page, 0),
                InternshipService.clamp(size), Sort.by(Sort.Direction.DESC, "id")));
        return PageResponse.of(result, result.getContent().stream().map(mappers::studentBrief).toList());
    }

    @Transactional(readOnly = true)
    public StudentDetail student(Long id) {
        StudentProfile p = lookup.student(id);
        return new StudentDetail(mappers.student(p), applications.findByStudentIdOrderByUpdatedAtDesc(id).stream()
                .map(a -> mappers.application(a, false)).toList());
    }

    // ---------- internships ----------

    @Transactional(readOnly = true)
    public PageResponse<InternshipSummary> internships(String q, InternshipStatus status, int page, int size) {
        Specification<Internship> spec = (root, query, cb) -> cb.conjunction();
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.or(cb.like(cb.lower(root.<String>get("title")), like),
                    cb.like(cb.lower(root.get("company").<String>get("name")), like)));
        }
        Page<Internship> result = internships.findAll(spec, PageRequest.of(Math.max(page, 0),
                InternshipService.clamp(size), Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.of(result, result.getContent().stream()
                .map(i -> mappers.internship(i, Mappers.Flags.NONE, applications.countByInternshipId(i.getId()), null))
                .toList());
    }

    @Transactional
    public void closeInternship(Long actorId, Long id) {
        Internship i = lookup.internship(id);
        i.setStatus(InternshipStatus.CLOSED);
        i.setUpdatedAt(Instant.now());
        audit.log(actorId, "CLOSE_INTERNSHIP", "INTERNSHIP", id, i.getTitle());
    }

    // ---------- applications ----------

    @Transactional(readOnly = true)
    public PageResponse<ApplicationSummary> applications(String q, ApplicationStatus status, int page, int size) {
        Specification<Application> spec = (root, query, cb) -> cb.conjunction();
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("student").get("user").<String>get("fullName")), like),
                    cb.like(cb.lower(root.get("internship").<String>get("title")), like),
                    cb.like(cb.lower(root.get("internship").get("company").<String>get("name")), like)));
        }
        Page<Application> result = applications.findAll(spec, PageRequest.of(Math.max(page, 0),
                InternshipService.clamp(size), Sort.by(Sort.Direction.DESC, "updatedAt")));
        return PageResponse.of(result, result.getContent().stream().map(a -> mappers.application(a, true)).toList());
    }

    @Transactional(readOnly = true)
    public List<Application> allApplications() {
        return applications.findAll(Sort.by(Sort.Direction.DESC, "updatedAt"));
    }

    @Transactional(readOnly = true)
    public Set<String> departments() {
        return students.findAll().stream().map(StudentProfile::getDepartment).filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
