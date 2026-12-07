package rw.ac.ur.internlink.web;

import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import rw.ac.ur.internlink.domain.ApplicationStatus;
import rw.ac.ur.internlink.domain.InternshipStatus;
import rw.ac.ur.internlink.domain.VerificationStatus;
import rw.ac.ur.internlink.dto.ApplicationDtos.ApplicationDetail;
import rw.ac.ur.internlink.dto.ApplicationDtos.ApplicationSummary;
import rw.ac.ur.internlink.dto.CompanyDtos.CompanyProfileResponse;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipSummary;
import rw.ac.ur.internlink.dto.MiscDtos.*;
import rw.ac.ur.internlink.dto.PageResponse;
import rw.ac.ur.internlink.dto.StudentDtos.StudentBrief;
import rw.ac.ur.internlink.security.AuthUser;
import rw.ac.ur.internlink.service.*;

import java.time.LocalDate;
import java.util.List;

/** The School of ICT internship office. Super admins can use all of it too. */
@RestController
@RequestMapping("/api/manage")
public class ManageController {

    private final ManageService manage;
    private final ApplicationService applications;
    private final AnnouncementService announcements;
    private final ReportService reports;
    private final StudentService students;
    private final Lookup lookup;

    public ManageController(ManageService manage, ApplicationService applications, AnnouncementService announcements,
                            ReportService reports, StudentService students, Lookup lookup) {
        this.manage = manage;
        this.applications = applications;
        this.announcements = announcements;
        this.reports = reports;
        this.students = students;
        this.lookup = lookup;
    }

    @GetMapping("/stats")
    public ManageStats stats() {
        return manage.stats();
    }

    @GetMapping("/companies")
    public PageResponse<CompanyProfileResponse> companies(@RequestParam(required = false) String q,
                                                          @RequestParam(required = false) VerificationStatus status,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        return manage.companies(q, status, page, size);
    }

    @GetMapping("/companies/{id}")
    public ManageService.CompanyDetail company(@PathVariable Long id) {
        return manage.company(id);
    }

    @PostMapping("/companies/{id}/verify")
    public CompanyProfileResponse verify(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                         @Valid @RequestBody(required = false) VerifyRequest req) {
        return manage.verify(me.id(), id, true, req == null ? null : req.note());
    }

    @PostMapping("/companies/{id}/reject")
    public CompanyProfileResponse reject(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                         @Valid @RequestBody VerifyRequest req) {
        return manage.verify(me.id(), id, false, req.note());
    }

    @GetMapping("/students")
    public PageResponse<StudentBrief> students(@RequestParam(required = false) String q,
                                               @RequestParam(required = false) String department,
                                               @RequestParam(required = false) Integer year,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return manage.students(q, department, year, page, size);
    }

    @GetMapping("/students/{id}")
    public ManageService.StudentDetail student(@PathVariable Long id) {
        return manage.student(id);
    }

    @GetMapping("/students/{id}/cv")
    public ResponseEntity<Resource> studentCv(@PathVariable Long id) {
        StudentService.CvFile cv = students.cv(lookup.student(id));
        return Downloads.pdf(cv.resource(), cv.name(), true);
    }

    @GetMapping("/internships")
    public PageResponse<InternshipSummary> internships(@RequestParam(required = false) String q,
                                                       @RequestParam(required = false) InternshipStatus status,
                                                       @RequestParam(defaultValue = "0") int page,
                                                       @RequestParam(defaultValue = "20") int size) {
        return manage.internships(q, status, page, size);
    }

    @PostMapping("/internships/{id}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void closeInternship(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        manage.closeInternship(me.id(), id);
    }

    @GetMapping("/applications")
    public PageResponse<ApplicationSummary> applications(@RequestParam(required = false) String q,
                                                         @RequestParam(required = false) ApplicationStatus status,
                                                         @RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "20") int size) {
        return manage.applications(q, status, page, size);
    }

    @GetMapping("/applications/{id}")
    public ApplicationDetail application(@PathVariable Long id) {
        return applications.anyDetail(id);
    }

    @GetMapping("/announcements")
    public List<AnnouncementResponse> announcements() {
        return announcements.all();
    }

    @PostMapping("/announcements")
    @ResponseStatus(HttpStatus.CREATED)
    public AnnouncementResponse createAnnouncement(@AuthenticationPrincipal AuthUser me,
                                                   @Valid @RequestBody AnnouncementRequest req) {
        return announcements.create(me.id(), req);
    }

    @PutMapping("/announcements/{id}")
    public AnnouncementResponse updateAnnouncement(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                                   @Valid @RequestBody AnnouncementRequest req) {
        return announcements.update(me.id(), id, req);
    }

    @DeleteMapping("/announcements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAnnouncement(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        announcements.delete(me.id(), id);
    }

    @GetMapping("/export/{kind}.csv")
    public ResponseEntity<byte[]> export(@PathVariable String kind) {
        return Downloads.csv(reports.export(kind), "internlink-" + kind + "-" + LocalDate.now() + ".csv");
    }
}
