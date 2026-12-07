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
import rw.ac.ur.internlink.dto.ApplicationDtos.ApplicationDetail;
import rw.ac.ur.internlink.dto.ApplicationDtos.ApplicationSummary;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipSummary;
import rw.ac.ur.internlink.dto.StudentDtos.*;
import rw.ac.ur.internlink.security.AuthUser;
import rw.ac.ur.internlink.service.ApplicationService;
import rw.ac.ur.internlink.service.StudentService;

import java.util.List;

@RestController
@RequestMapping("/api/student")
public class StudentController {

    private final StudentService students;
    private final ApplicationService applications;

    public StudentController(StudentService students, ApplicationService applications) {
        this.students = students;
        this.applications = applications;
    }

    @GetMapping("/dashboard")
    public StudentDashboard dashboard(@AuthenticationPrincipal AuthUser me) {
        return students.dashboard(me.id());
    }

    @GetMapping("/profile")
    public StudentProfileResponse profile(@AuthenticationPrincipal AuthUser me) {
        return students.profile(me.id());
    }

    @PatchMapping("/profile")
    public StudentProfileResponse update(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody StudentProfileUpdate req) {
        return students.updateProfile(me.id(), req);
    }

    @PutMapping("/profile/skills")
    public StudentProfileResponse skills(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody SkillsUpdate req) {
        return students.updateSkills(me.id(), req);
    }

    @PostMapping(value = "/profile/cv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public StudentProfileResponse uploadCv(@AuthenticationPrincipal AuthUser me, @RequestParam("file") MultipartFile file) {
        return students.uploadCv(me.id(), file);
    }

    @DeleteMapping("/profile/cv")
    public StudentProfileResponse deleteCv(@AuthenticationPrincipal AuthUser me) {
        return students.deleteCv(me.id());
    }

    @GetMapping("/profile/cv")
    public ResponseEntity<Resource> cv(@AuthenticationPrincipal AuthUser me) {
        StudentService.CvFile cv = students.ownCv(me.id());
        return Downloads.pdf(cv.resource(), cv.name(), true);
    }

    @GetMapping("/list")
    public List<InternshipSummary> list(@AuthenticationPrincipal AuthUser me) {
        return students.list(me.id());
    }

    @PostMapping("/list/{internshipId}")
    public List<InternshipSummary> add(@AuthenticationPrincipal AuthUser me, @PathVariable Long internshipId) {
        return students.addToList(me.id(), internshipId);
    }

    @DeleteMapping("/list/{internshipId}")
    public List<InternshipSummary> remove(@AuthenticationPrincipal AuthUser me, @PathVariable Long internshipId) {
        return students.removeFromList(me.id(), internshipId);
    }

    @PostMapping("/list/send")
    public SendListResponse send(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody(required = false) SendListRequest req) {
        return applications.sendList(me.id(), req);
    }

    @GetMapping("/saved")
    public List<InternshipSummary> saved(@AuthenticationPrincipal AuthUser me) {
        return students.saved(me.id());
    }

    @PostMapping("/saved/{internshipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@AuthenticationPrincipal AuthUser me, @PathVariable Long internshipId) {
        students.save(me.id(), internshipId, true);
    }

    @DeleteMapping("/saved/{internshipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsave(@AuthenticationPrincipal AuthUser me, @PathVariable Long internshipId) {
        students.save(me.id(), internshipId, false);
    }

    @GetMapping("/applications")
    public List<ApplicationSummary> applications(@AuthenticationPrincipal AuthUser me,
                                                 @RequestParam(required = false) ApplicationStatus status) {
        return applications.studentApplications(me.id(), status);
    }

    @GetMapping("/applications/{id}")
    public ApplicationDetail application(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return applications.studentDetail(me.id(), id);
    }

    @PostMapping("/applications/{id}/withdraw")
    public ApplicationDetail withdraw(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return applications.withdraw(me.id(), id);
    }

    @PostMapping("/applications/{id}/undo-withdraw")
    public ApplicationDetail undo(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return applications.undoWithdraw(me.id(), id);
    }
}
