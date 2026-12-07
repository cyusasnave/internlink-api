package rw.ac.ur.internlink.service;

import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import rw.ac.ur.internlink.domain.*;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipSummary;
import rw.ac.ur.internlink.dto.StudentDtos.*;
import rw.ac.ur.internlink.repo.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class StudentService {

    private final Lookup lookup;
    private final Mappers mappers;
    private final FileStorageService files;
    private final ListItemRepository listItems;
    private final BookmarkRepository bookmarks;
    private final ApplicationRepository applications;
    private final MessageRepository messages;
    private final InternshipService internshipService;
    private final AnnouncementService announcements;

    public StudentService(Lookup lookup, Mappers mappers, FileStorageService files, ListItemRepository listItems,
                          BookmarkRepository bookmarks, ApplicationRepository applications,
                          MessageRepository messages, InternshipService internshipService,
                          AnnouncementService announcements) {
        this.lookup = lookup;
        this.mappers = mappers;
        this.files = files;
        this.listItems = listItems;
        this.bookmarks = bookmarks;
        this.applications = applications;
        this.messages = messages;
        this.internshipService = internshipService;
        this.announcements = announcements;
    }

    // ---------- profile ----------

    @Transactional(readOnly = true)
    public StudentProfileResponse profile(Long userId) {
        return mappers.student(lookup.studentByUser(userId));
    }

    @Transactional
    public StudentProfileResponse updateProfile(Long userId, StudentProfileUpdate req) {
        StudentProfile p = lookup.studentByUser(userId);
        if (req.fullName() != null && !req.fullName().isBlank()) {
            p.getUser().setFullName(req.fullName().trim());
        }
        if (req.phone() != null) p.setPhone(InternshipService.blankToNull(req.phone()));
        if (req.gender() != null) p.setGender(InternshipService.blankToNull(req.gender()));
        if (req.dateOfBirth() != null) p.setDateOfBirth(req.dateOfBirth());
        if (req.district() != null) {
            p.setDistrict(req.district().isBlank() ? null : Catalog.require(Catalog.DISTRICTS, req.district(), "district"));
        }
        if (req.department() != null) {
            p.setDepartment(req.department().isBlank() ? null
                    : Catalog.require(Catalog.DEPARTMENTS, req.department(), "department"));
        }
        if (req.yearOfStudy() != null) p.setYearOfStudy(req.yearOfStudy());
        if (req.bio() != null) p.setBio(InternshipService.blankToNull(req.bio()));
        if (req.linkedinUrl() != null) p.setLinkedinUrl(InternshipService.blankToNull(req.linkedinUrl()));
        if (req.githubUrl() != null) p.setGithubUrl(InternshipService.blankToNull(req.githubUrl()));
        p.setUpdatedAt(Instant.now());
        return mappers.student(p);
    }

    @Transactional
    public StudentProfileResponse updateSkills(Long userId, SkillsUpdate req) {
        StudentProfile p = lookup.studentByUser(userId);
        p.getSkills().clear();
        p.getSkills().addAll(Catalog.normalizeSkills(req.skills(), 20));
        p.setUpdatedAt(Instant.now());
        return mappers.student(p);
    }

    @Transactional
    public StudentProfileResponse uploadCv(Long userId, MultipartFile file) {
        StudentProfile p = lookup.studentByUser(userId);
        String old = p.getCvPath();
        p.setCvPath(files.storeCv(p.getId(), file));
        String original = file.getOriginalFilename();
        p.setCvName(original == null || original.isBlank() ? "CV.pdf" : original.replaceAll("[\\r\\n\"]", ""));
        p.setCvUploadedAt(Instant.now());
        p.setUpdatedAt(Instant.now());
        files.delete(old);
        return mappers.student(p);
    }

    @Transactional
    public StudentProfileResponse deleteCv(Long userId) {
        StudentProfile p = lookup.studentByUser(userId);
        files.delete(p.getCvPath());
        p.setCvPath(null);
        p.setCvName(null);
        p.setCvUploadedAt(null);
        p.setUpdatedAt(Instant.now());
        return mappers.student(p);
    }

    /** The CV file and the name to download it as. */
    public record CvFile(Resource resource, String name) {
    }

    @Transactional(readOnly = true)
    public CvFile cv(StudentProfile p) {
        if (p.getCvPath() == null) {
            throw ApiException.notFound("This student has not uploaded a CV yet.");
        }
        return new CvFile(files.load(p.getCvPath()), p.getCvName() == null ? "CV.pdf" : p.getCvName());
    }

    @Transactional(readOnly = true)
    public CvFile ownCv(Long userId) {
        return cv(lookup.studentByUser(userId));
    }

    // ---------- my list ----------

    @Transactional(readOnly = true)
    public List<InternshipSummary> list(Long userId) {
        StudentProfile p = lookup.studentByUser(userId);
        Mappers.Flags flags = internshipService.flagsForStudent(p.getId());
        return listItems.findByStudentIdOrderByCreatedAtDesc(p.getId()).stream()
                .map(li -> mappers.internship(li.getInternship(), flags, null, null)).toList();
    }

    @Transactional
    public List<InternshipSummary> addToList(Long userId, Long internshipId) {
        StudentProfile p = lookup.studentByUser(userId);
        Internship i = lookup.internship(internshipId);
        if (applications.existsByStudentIdAndInternshipId(p.getId(), internshipId)) {
            throw ApiException.conflict("already_applied", "You already applied to this internship.");
        }
        if (!i.isAcceptingApplications()) {
            throw ApiException.badRequest("closed", "This internship is no longer taking applications.");
        }
        if (!listItems.existsByStudentIdAndInternshipId(p.getId(), internshipId)) {
            listItems.save(new ListItem(p, i));
        }
        return list(userId);
    }

    @Transactional
    public List<InternshipSummary> removeFromList(Long userId, Long internshipId) {
        StudentProfile p = lookup.studentByUser(userId);
        listItems.findByStudentIdAndInternshipId(p.getId(), internshipId).ifPresent(listItems::delete);
        listItems.flush();
        return list(userId);
    }

    // ---------- saved ----------

    @Transactional(readOnly = true)
    public List<InternshipSummary> saved(Long userId) {
        StudentProfile p = lookup.studentByUser(userId);
        Mappers.Flags flags = internshipService.flagsForStudent(p.getId());
        return bookmarks.findByStudentIdOrderByCreatedAtDesc(p.getId()).stream()
                .map(b -> mappers.internship(b.getInternship(), flags, null, null)).toList();
    }

    @Transactional
    public void save(Long userId, Long internshipId, boolean on) {
        StudentProfile p = lookup.studentByUser(userId);
        if (on) {
            if (!bookmarks.existsByStudentIdAndInternshipId(p.getId(), internshipId)) {
                bookmarks.save(new Bookmark(p, lookup.internship(internshipId)));
            }
        } else {
            bookmarks.findByStudentIdAndInternshipId(p.getId(), internshipId).ifPresent(bookmarks::delete);
        }
    }

    // ---------- dashboard ----------

    @Transactional(readOnly = true)
    public StudentDashboard dashboard(Long userId) {
        StudentProfile p = lookup.studentByUser(userId);
        Map<String, Long> counts = new LinkedHashMap<>();
        for (ApplicationStatus s : ApplicationStatus.values()) {
            counts.put(s.name(), applications.countByStudentIdAndStatus(p.getId(), s));
        }
        var recent = applications.findByStudentIdOrderByUpdatedAtDesc(p.getId()).stream()
                .limit(5).map(a -> mappers.application(a, false)).toList();
        return new StudentDashboard(p.getUser().getFullName(), p.completion(), p.readyToApply(),
                listItems.countByStudentId(p.getId()), counts, internshipService.recommended(p, 6), recent,
                announcements.activeFor(Role.STUDENT), messages.unreadForStudent(userId));
    }
}
