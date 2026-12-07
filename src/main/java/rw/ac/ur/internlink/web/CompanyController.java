package rw.ac.ur.internlink.web;

import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import rw.ac.ur.internlink.domain.ApplicationStatus;
import rw.ac.ur.internlink.dto.ApplicationDtos.*;
import rw.ac.ur.internlink.dto.CompanyDtos.CompanyDashboard;
import rw.ac.ur.internlink.dto.CompanyDtos.CompanyProfileResponse;
import rw.ac.ur.internlink.dto.CompanyDtos.CompanyProfileUpdate;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipDetail;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipRequest;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipSummary;
import rw.ac.ur.internlink.security.AuthUser;
import rw.ac.ur.internlink.service.*;

import java.util.List;

@RestController
@RequestMapping("/api/company")
public class CompanyController {

    private final CompanyService companies;
    private final InternshipService internships;
    private final ApplicationService applications;
    private final StudentService students;
    private final Lookup lookup;

    public CompanyController(CompanyService companies, InternshipService internships, ApplicationService applications,
                             StudentService students, Lookup lookup) {
        this.companies = companies;
        this.internships = internships;
        this.applications = applications;
        this.students = students;
        this.lookup = lookup;
    }

    @GetMapping("/dashboard")
    public CompanyDashboard dashboard(@AuthenticationPrincipal AuthUser me) {
        return companies.dashboard(me.id());
    }

    @GetMapping("/profile")
    public CompanyProfileResponse profile(@AuthenticationPrincipal AuthUser me) {
        return companies.profile(me.id());
    }

    @PutMapping("/profile")
    public CompanyProfileResponse update(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody CompanyProfileUpdate req) {
        return companies.update(me.id(), req);
    }

    @PostMapping(value = "/profile/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CompanyProfileResponse logo(@AuthenticationPrincipal AuthUser me, @RequestParam("file") MultipartFile file) {
        return companies.uploadLogo(me.id(), file);
    }

    @GetMapping("/internships")
    public List<InternshipSummary> internships(@AuthenticationPrincipal AuthUser me) {
        return internships.companyInternships(me.id());
    }

    @PostMapping("/internships")
    @ResponseStatus(HttpStatus.CREATED)
    public InternshipDetail create(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody InternshipRequest req) {
        return internships.create(me.id(), req);
    }

    @GetMapping("/internships/{id}")
    public InternshipDetail internship(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        lookup.ownInternship(me.id(), id);
        return internships.detail(me, id);
    }

    @PutMapping("/internships/{id}")
    public InternshipDetail update(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                   @Valid @RequestBody InternshipRequest req) {
        return internships.update(me.id(), id, req);
    }

    @PostMapping("/internships/{id}/close")
    public InternshipDetail close(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return internships.setOpen(me.id(), id, false);
    }

    @PostMapping("/internships/{id}/reopen")
    public InternshipDetail reopen(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return internships.setOpen(me.id(), id, true);
    }

    @DeleteMapping("/internships/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        internships.delete(me.id(), id);
    }

    @GetMapping("/applications")
    public List<ApplicationSummary> applications(@AuthenticationPrincipal AuthUser me,
                                                 @RequestParam(required = false) Long internshipId,
                                                 @RequestParam(required = false) ApplicationStatus status,
                                                 @RequestParam(required = false) Boolean shortlisted) {
        return applications.companyApplications(me.id(), internshipId, status, shortlisted);
    }

    @GetMapping("/applications/{id}")
    public ApplicationDetail application(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return applications.companyDetail(me.id(), id);
    }

    @PostMapping("/applications/{id}/status")
    public ApplicationDetail status(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                    @Valid @RequestBody StatusChangeRequest req) {
        return applications.companyChangeStatus(me.id(), id, req);
    }

    @PostMapping("/applications/{id}/interview")
    public ApplicationDetail interview(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                       @Valid @RequestBody InterviewRequest req) {
        return applications.scheduleInterview(me.id(), id, req);
    }

    @PostMapping("/applications/{id}/shortlist")
    public ApplicationSummary shortlist(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                        @RequestBody ShortlistRequest req) {
        return applications.shortlist(me.id(), id, req.shortlisted());
    }

    @GetMapping("/applications/{id}/cv")
    public ResponseEntity<Resource> cv(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        StudentService.CvFile cv = students.cv(lookup.companyApplication(me.id(), id).getStudent());
        return Downloads.pdf(cv.resource(), cv.name(), true);
    }
}
