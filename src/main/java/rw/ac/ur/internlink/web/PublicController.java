package rw.ac.ur.internlink.web;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import rw.ac.ur.internlink.domain.WorkMode;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipDetail;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipSummary;
import rw.ac.ur.internlink.dto.MiscDtos.AnnouncementResponse;
import rw.ac.ur.internlink.dto.MiscDtos.MetaResponse;
import rw.ac.ur.internlink.dto.MiscDtos.PublicStats;
import rw.ac.ur.internlink.dto.PageResponse;
import rw.ac.ur.internlink.dto.StudentDtos;
import rw.ac.ur.internlink.security.AuthUser;
import rw.ac.ur.internlink.service.*;

import java.time.Duration;
import java.util.List;

/** Open to everyone; a signed-in student also gets "in my list / saved / applied" flags. */
@RestController
@RequestMapping("/api")
public class PublicController {

    private final InternshipService internships;
    private final AnnouncementService announcements;
    private final ManageService manage;
    private final FileStorageService files;

    public PublicController(InternshipService internships, AnnouncementService announcements, ManageService manage,
                            FileStorageService files) {
        this.internships = internships;
        this.announcements = announcements;
        this.manage = manage;
        this.files = files;
    }

    @GetMapping("/meta")
    public MetaResponse meta() {
        return new MetaResponse(Catalog.DISTRICTS, Catalog.DEPARTMENTS, Catalog.SKILLS, Catalog.INDUSTRIES,
                StudentDtos.SCHOOL);
    }

    @GetMapping("/stats/public")
    public PublicStats stats() {
        return manage.publicStats();
    }

    @GetMapping("/announcements/public")
    public List<AnnouncementResponse> publicAnnouncements() {
        return announcements.publicOnes();
    }

    @GetMapping("/internships")
    public PageResponse<InternshipSummary> search(@AuthenticationPrincipal AuthUser me,
                                                  @RequestParam(required = false) String q,
                                                  @RequestParam(required = false) String district,
                                                  @RequestParam(required = false) Boolean paid,
                                                  @RequestParam(required = false) Integer maxMonths,
                                                  @RequestParam(required = false) WorkMode workMode,
                                                  @RequestParam(required = false) List<String> skills,
                                                  @RequestParam(required = false) String sort,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "12") int size) {
        return internships.search(me, new InternshipService.SearchFilter(q, district, paid, maxMonths, workMode,
                skills, sort), page, size);
    }

    @GetMapping("/internships/{id}")
    public InternshipDetail detail(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return internships.detail(me, id);
    }

    @GetMapping("/files/logos/{name:[A-Za-z0-9.-]+}")
    public ResponseEntity<Resource> logo(@PathVariable String name) {
        Resource r = files.load("logos/" + name);
        MediaType type = MediaTypeFactory.getMediaType(r).orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok().contentType(type).cacheControl(CacheControl.maxAge(Duration.ofDays(30)))
                .header("X-Content-Type-Options", "nosniff").body(r);
    }
}
