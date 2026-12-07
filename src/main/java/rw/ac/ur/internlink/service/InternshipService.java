package rw.ac.ur.internlink.service;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ac.ur.internlink.domain.*;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipDetail;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipRequest;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipSummary;
import rw.ac.ur.internlink.dto.PageResponse;
import rw.ac.ur.internlink.repo.*;
import rw.ac.ur.internlink.security.AuthUser;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class InternshipService {

    /** Filters for the public search. Null fields are ignored. */
    public record SearchFilter(String q, String district, Boolean paid, Integer maxMonths, WorkMode workMode,
                               List<String> skills, String sort) {
    }

    private final InternshipRepository internships;
    private final ApplicationRepository applications;
    private final ListItemRepository listItems;
    private final BookmarkRepository bookmarks;
    private final StudentProfileRepository students;
    private final Lookup lookup;
    private final Mappers mappers;
    private final AuditService audit;

    public InternshipService(InternshipRepository internships, ApplicationRepository applications,
                             ListItemRepository listItems, BookmarkRepository bookmarks,
                             StudentProfileRepository students, Lookup lookup, Mappers mappers, AuditService audit) {
        this.internships = internships;
        this.applications = applications;
        this.listItems = listItems;
        this.bookmarks = bookmarks;
        this.students = students;
        this.lookup = lookup;
        this.mappers = mappers;
        this.audit = audit;
    }

    // ---------- public search ----------

    /** Internships a student can apply to right now. */
    public static Specification<Internship> visible() {
        return (root, query, cb) -> cb.and(
                cb.equal(root.get("status"), InternshipStatus.OPEN),
                cb.greaterThanOrEqualTo(root.<LocalDate>get("deadline"), LocalDate.now()),
                cb.equal(root.get("company").get("verificationStatus"), VerificationStatus.VERIFIED));
    }

    @Transactional(readOnly = true)
    public PageResponse<InternshipSummary> search(AuthUser viewer, SearchFilter f, int page, int size) {
        Specification<Internship> spec = visible();
        if (f.q() != null && !f.q().isBlank()) {
            String like = "%" + f.q().trim().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.<String>get("title")), like),
                    cb.like(cb.lower(root.<String>get("description")), like),
                    cb.like(cb.lower(root.get("company").<String>get("name")), like)));
        }
        if (f.district() != null && !f.district().isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("district"), f.district()));
        }
        if (f.paid() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("paid"), f.paid()));
        }
        if (f.maxMonths() != null) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.<Integer>get("durationMonths"), f.maxMonths()));
        }
        if (f.workMode() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("workMode"), f.workMode()));
        }
        if (f.skills() != null && !f.skills().isEmpty()) {
            List<String> wanted = f.skills();
            spec = spec.and((root, query, cb) -> {
                query.distinct(true);
                Join<Internship, String> skills = root.join("skills", JoinType.INNER);
                return skills.in(wanted);
            });
        }
        Sort sort = "deadline".equals(f.sort())
                ? Sort.by(Sort.Direction.ASC, "deadline").and(Sort.by("id"))
                : Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));
        Page<Internship> result = internships.findAll(spec, PageRequest.of(Math.max(page, 0), clamp(size), sort));
        Mappers.Flags flags = flagsFor(viewer);
        List<InternshipSummary> content = result.getContent().stream()
                .map(i -> mappers.internship(i, flags, null, null)).toList();
        return PageResponse.of(result, content);
    }

    @Transactional(readOnly = true)
    public InternshipDetail detail(AuthUser viewer, Long id) {
        Internship i = lookup.internship(id);
        boolean owner = viewer != null && viewer.role() == Role.COMPANY
                && i.getCompany().getUser().getId().equals(viewer.id());
        boolean staff = viewer != null && (viewer.role() == Role.COORDINATOR || viewer.role() == Role.SUPER_ADMIN);
        Long myApplicationId = null;
        if (viewer != null && viewer.role() == Role.STUDENT) {
            myApplicationId = students.findByUserId(viewer.id())
                    .flatMap(s -> applications.findByStudentIdAndInternshipId(s.getId(), id))
                    .map(Application::getId).orElse(null);
        }
        if (!i.getCompany().isVerified() && !owner && !staff && myApplicationId == null) {
            throw ApiException.notFound("We could not find that internship. It may have been removed.");
        }
        Long count = owner || staff ? applications.countByInternshipId(id) : null;
        InternshipSummary summary = mappers.internship(i, flagsFor(viewer), count, null);
        return new InternshipDetail(summary, i.getDescription(), i.getResponsibilities(), i.getRequirements(),
                i.getStartDate(), i.getCompany().getDescription(), myApplicationId);
    }

    /** Open internships ranked by how many of the student's skills they ask for. */
    @Transactional(readOnly = true)
    public List<InternshipSummary> recommended(StudentProfile student, int limit) {
        Set<String> mine = new HashSet<>();
        student.getSkills().forEach(s -> mine.add(s.toLowerCase(Locale.ROOT)));
        Set<Long> applied = new HashSet<>(applications.internshipIds(student.getId()));
        Mappers.Flags flags = flagsForStudent(student.getId());
        List<Internship> open = internships.findAll(visible(), Sort.by(Sort.Direction.DESC, "createdAt"));
        record Scored(Internship i, int score) {
        }
        return open.stream()
                .filter(i -> !applied.contains(i.getId()))
                .map(i -> {
                    if (i.getSkills().isEmpty()) {
                        return new Scored(i, 0);
                    }
                    long hits = i.getSkills().stream().filter(s -> mine.contains(s.toLowerCase(Locale.ROOT))).count();
                    return new Scored(i, (int) Math.round(hits * 100.0 / i.getSkills().size()));
                })
                .sorted(Comparator.comparingInt(Scored::score).reversed())
                .limit(limit)
                .map(s -> mappers.internship(s.i(), flags, null, s.score()))
                .toList();
    }

    public Mappers.Flags flagsFor(AuthUser viewer) {
        if (viewer == null || viewer.role() != Role.STUDENT) {
            return Mappers.Flags.NONE;
        }
        return students.findByUserId(viewer.id()).map(s -> flagsForStudent(s.getId())).orElse(Mappers.Flags.NONE);
    }

    public Mappers.Flags flagsForStudent(Long studentId) {
        return new Mappers.Flags(new HashSet<>(listItems.internshipIds(studentId)),
                new HashSet<>(bookmarks.internshipIds(studentId)),
                new HashSet<>(applications.internshipIds(studentId)));
    }

    // ---------- company side ----------

    @Transactional(readOnly = true)
    public List<InternshipSummary> companyInternships(Long companyUserId) {
        Company company = lookup.companyByUser(companyUserId);
        return internships.findByCompanyIdOrderByCreatedAtDesc(company.getId()).stream()
                .map(i -> mappers.internship(i, Mappers.Flags.NONE, applications.countByInternshipId(i.getId()), null))
                .toList();
    }

    @Transactional
    public InternshipDetail create(Long companyUserId, InternshipRequest req) {
        Company company = lookup.companyByUser(companyUserId);
        if (!company.isVerified()) {
            throw ApiException.forbidden("company_not_verified",
                    "The internship office has not verified your company yet. You can post internships once it does.");
        }
        Internship i = new Internship();
        i.setCompany(company);
        apply(i, req);
        internships.save(i);
        audit.log(companyUserId, "CREATE_INTERNSHIP", "INTERNSHIP", i.getId(), i.getTitle());
        return detailFor(i);
    }

    @Transactional
    public InternshipDetail update(Long companyUserId, Long id, InternshipRequest req) {
        Internship i = lookup.ownInternship(companyUserId, id);
        apply(i, req);
        i.setUpdatedAt(Instant.now());
        return detailFor(i);
    }

    @Transactional
    public InternshipDetail setOpen(Long companyUserId, Long id, boolean open) {
        Internship i = lookup.ownInternship(companyUserId, id);
        if (open && i.getDeadline().isBefore(LocalDate.now())) {
            throw ApiException.badRequest("deadline_passed", "Set a new deadline before you reopen this internship.");
        }
        i.setStatus(open ? InternshipStatus.OPEN : InternshipStatus.CLOSED);
        i.setUpdatedAt(Instant.now());
        audit.log(companyUserId, open ? "REOPEN_INTERNSHIP" : "CLOSE_INTERNSHIP", "INTERNSHIP", id, i.getTitle());
        return detailFor(i);
    }

    @Transactional
    public void delete(Long companyUserId, Long id) {
        Internship i = lookup.ownInternship(companyUserId, id);
        if (applications.countByInternshipId(id) > 0) {
            throw ApiException.badRequest("has_applications", "Students have already applied, so close it instead.");
        }
        internships.delete(i);
        audit.log(companyUserId, "DELETE_INTERNSHIP", "INTERNSHIP", id, i.getTitle());
    }

    private InternshipDetail detailFor(Internship i) {
        long count = i.getId() == null ? 0 : applications.countByInternshipId(i.getId());
        return new InternshipDetail(mappers.internship(i, Mappers.Flags.NONE, count, null), i.getDescription(),
                i.getResponsibilities(), i.getRequirements(), i.getStartDate(), i.getCompany().getDescription(), null);
    }

    private void apply(Internship i, InternshipRequest req) {
        i.setTitle(req.title().trim());
        i.setDescription(req.description().trim());
        i.setResponsibilities(blankToNull(req.responsibilities()));
        i.setRequirements(blankToNull(req.requirements()));
        i.setDistrict(Catalog.require(Catalog.DISTRICTS, req.district(), "district"));
        i.setWorkMode(req.workMode());
        i.setDurationMonths(req.durationMonths());
        i.setPaid(Boolean.TRUE.equals(req.paid()));
        i.setStipendRwf(Boolean.TRUE.equals(req.paid()) ? req.stipendRwf() : null);
        i.setSlots(req.slots());
        i.setDeadline(req.deadline());
        if (req.startDate() != null && req.startDate().isBefore(req.deadline())) {
            throw ApiException.badRequest("start_before_deadline", "The start date must come after the deadline.");
        }
        i.setStartDate(req.startDate());
        i.getSkills().clear();
        i.getSkills().addAll(Catalog.normalizeSkills(req.skills(), 15));
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    static int clamp(int size) {
        return Math.min(Math.max(size, 1), 50);
    }
}
