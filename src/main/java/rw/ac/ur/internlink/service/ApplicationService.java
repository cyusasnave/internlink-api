package rw.ac.ur.internlink.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ac.ur.internlink.domain.*;
import rw.ac.ur.internlink.dto.ApplicationDtos.*;
import rw.ac.ur.internlink.dto.StudentDtos.SendListRequest;
import rw.ac.ur.internlink.dto.StudentDtos.SendListResponse;
import rw.ac.ur.internlink.repo.ApplicationEventRepository;
import rw.ac.ur.internlink.repo.ApplicationRepository;
import rw.ac.ur.internlink.repo.ListItemRepository;
import rw.ac.ur.internlink.repo.MessageRepository;

import java.time.Instant;
import java.util.*;

@Service
public class ApplicationService {

    private static final Set<ApplicationStatus> COMPANY_TARGETS =
            EnumSet.of(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.ACCEPTED, ApplicationStatus.DECLINED);

    private final ApplicationRepository applications;
    private final ApplicationEventRepository events;
    private final ListItemRepository listItems;
    private final MessageRepository messages;
    private final Lookup lookup;
    private final Mappers mappers;
    private final InternshipService internshipService;
    private final NotificationService notifications;
    private final MailService mail;
    private final EmailTemplates templates;
    private final AuditService audit;

    public ApplicationService(ApplicationRepository applications, ApplicationEventRepository events,
                              ListItemRepository listItems, MessageRepository messages, Lookup lookup,
                              Mappers mappers, InternshipService internshipService, NotificationService notifications,
                              MailService mail, EmailTemplates templates, AuditService audit) {
        this.applications = applications;
        this.events = events;
        this.listItems = listItems;
        this.messages = messages;
        this.lookup = lookup;
        this.mappers = mappers;
        this.internshipService = internshipService;
        this.notifications = notifications;
        this.mail = mail;
        this.templates = templates;
        this.audit = audit;
    }

    // ---------- student ----------

    /** "Review and send": turns the items in My list into applications. */
    @Transactional
    public SendListResponse sendList(Long studentUserId, SendListRequest req) {
        StudentProfile student = lookup.studentByUser(studentUserId);
        if (!student.readyToApply()) {
            throw ApiException.badRequest("profile_incomplete",
                    "Finish your profile and add your CV before you send applications.");
        }
        Set<Long> chosen = req == null || req.internshipIds() == null || req.internshipIds().isEmpty()
                ? null : new HashSet<>(req.internshipIds());
        List<ListItem> items = listItems.findByStudentIdOrderByCreatedAtDesc(student.getId()).stream()
                .filter(li -> chosen == null || chosen.contains(li.getInternship().getId()))
                .toList();
        if (items.isEmpty()) {
            throw ApiException.badRequest("empty_list", "Add internships to My list first.");
        }
        String note = req == null ? null : InternshipService.blankToNull(req.coverNote());
        List<ApplicationSummary> sent = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (ListItem item : items) {
            Internship internship = item.getInternship();
            if (applications.existsByStudentIdAndInternshipId(student.getId(), internship.getId())) {
                skipped.add(internship.getTitle());
                listItems.delete(item);
                continue;
            }
            if (!internship.isAcceptingApplications()) {
                skipped.add(internship.getTitle());
                continue;
            }
            Application a = new Application();
            a.setStudent(student);
            a.setInternship(internship);
            a.setStatus(ApplicationStatus.SUBMITTED);
            a.setCoverNote(note);
            applications.save(a);
            events.save(new ApplicationEvent(a, ApplicationStatus.SUBMITTED, null, student.getUser()));
            listItems.delete(item);
            sent.add(mappers.application(a, false));

            User companyUser = internship.getCompany().getUser();
            notifications.notify(companyUser, "NEW_APPLICATION",
                    Map.of("student", student.getUser().getFullName(), "internship", internship.getTitle()),
                    "/company/applications/" + a.getId());
            mail.notify(companyUser, templates.newApplication(companyUser.getLocale(), companyUser.getFullName(),
                    student.getUser().getFullName(), internship.getTitle(), a.getId()));
        }
        audit.log(studentUserId, "SEND_APPLICATIONS", "STUDENT", student.getId(), sent.size() + " sent");
        return new SendListResponse(sent.size(), sent, skipped);
    }

    @Transactional(readOnly = true)
    public List<ApplicationSummary> studentApplications(Long studentUserId, ApplicationStatus status) {
        StudentProfile student = lookup.studentByUser(studentUserId);
        return applications.findByStudentIdOrderByUpdatedAtDesc(student.getId()).stream()
                .filter(a -> status == null || a.getStatus() == status)
                .map(a -> mappers.application(a, false)).toList();
    }

    @Transactional(readOnly = true)
    public ApplicationDetail studentDetail(Long studentUserId, Long id) {
        return detail(lookup.studentApplication(studentUserId, id));
    }

    @Transactional
    public ApplicationDetail withdraw(Long studentUserId, Long id) {
        Application a = lookup.studentApplication(studentUserId, id);
        if (a.getStatus().isFinal()) {
            throw ApiException.badRequest("cannot_withdraw", "This application already has a final answer.");
        }
        a.setPreviousStatus(a.getStatus());
        changeStatus(a, ApplicationStatus.WITHDRAWN, null, a.getStudent().getUser());

        User companyUser = a.getInternship().getCompany().getUser();
        String studentName = a.getStudent().getUser().getFullName();
        notifications.notify(companyUser, "APPLICATION_WITHDRAWN",
                Map.of("student", studentName, "internship", a.getInternship().getTitle()),
                "/company/applications/" + a.getId());
        mail.notify(companyUser, templates.applicationWithdrawn(companyUser.getLocale(), companyUser.getFullName(),
                studentName, a.getInternship().getTitle()));
        return detail(a);
    }

    @Transactional
    public ApplicationDetail undoWithdraw(Long studentUserId, Long id) {
        Application a = lookup.studentApplication(studentUserId, id);
        if (a.getStatus() != ApplicationStatus.WITHDRAWN || a.getPreviousStatus() == null) {
            throw ApiException.badRequest("cannot_undo", "There is nothing to undo on this application.");
        }
        ApplicationStatus back = a.getPreviousStatus();
        a.setPreviousStatus(null);
        changeStatus(a, back, "Withdrawal undone", a.getStudent().getUser());
        return detail(a);
    }

    // ---------- company ----------

    @Transactional(readOnly = true)
    public List<ApplicationSummary> companyApplications(Long companyUserId, Long internshipId,
                                                        ApplicationStatus status, Boolean shortlisted) {
        Company company = lookup.companyByUser(companyUserId);
        List<Application> list = internshipId != null
                ? applications.findByInternshipIdOrderByCreatedAtDesc(lookup.ownInternship(companyUserId, internshipId).getId())
                : applications.findByInternshipCompanyIdOrderByUpdatedAtDesc(company.getId());
        return list.stream()
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> shortlisted == null || a.isShortlisted() == shortlisted)
                .map(a -> mappers.application(a, true)).toList();
    }

    /** Opening a new application marks it "Under review", so the student sees it was read. */
    @Transactional
    public ApplicationDetail companyDetail(Long companyUserId, Long id) {
        Application a = lookup.companyApplication(companyUserId, id);
        if (a.getStatus() == ApplicationStatus.SUBMITTED) {
            User actor = a.getInternship().getCompany().getUser();
            changeStatus(a, ApplicationStatus.UNDER_REVIEW, null, actor);
            tellStudent(a);
        }
        return detail(a);
    }

    @Transactional
    public ApplicationDetail companyChangeStatus(Long companyUserId, Long id, StatusChangeRequest req) {
        Application a = lookup.companyApplication(companyUserId, id);
        if (a.getStatus() == ApplicationStatus.WITHDRAWN) {
            throw ApiException.badRequest("withdrawn", "The student withdrew this application.");
        }
        if (req.status() == ApplicationStatus.INTERVIEW) {
            throw ApiException.badRequest("needs_interview_time", "Use Schedule interview to pick a date and time.");
        }
        if (!COMPANY_TARGETS.contains(req.status())) {
            throw ApiException.badRequest("bad_status", "Pick Under review, Accepted or Declined.");
        }
        if (a.getStatus() == req.status()) {
            return detail(a);
        }
        String note = InternshipService.blankToNull(req.note());
        if (req.status() == ApplicationStatus.ACCEPTED || req.status() == ApplicationStatus.DECLINED) {
            a.setDecisionNote(note);
        }
        changeStatus(a, req.status(), note, a.getInternship().getCompany().getUser());
        tellStudent(a);
        audit.log(companyUserId, "APPLICATION_" + req.status().name(), "APPLICATION", a.getId(), null);
        return detail(a);
    }

    @Transactional
    public ApplicationDetail scheduleInterview(Long companyUserId, Long id, InterviewRequest req) {
        Application a = lookup.companyApplication(companyUserId, id);
        if (a.getStatus().isFinal()) {
            throw ApiException.badRequest("final", "This application already has a final answer.");
        }
        a.setInterviewAt(req.at());
        a.setInterviewLocation(req.location().trim());
        a.setInterviewNote(InternshipService.blankToNull(req.note()));
        changeStatus(a, ApplicationStatus.INTERVIEW, null, a.getInternship().getCompany().getUser());

        User studentUser = a.getStudent().getUser();
        String company = a.getInternship().getCompany().getName();
        notifications.notify(studentUser, "INTERVIEW_SCHEDULED",
                Map.of("internship", a.getInternship().getTitle(), "company", company,
                        "at", req.at().toString(), "location", a.getInterviewLocation()),
                "/student/applications/" + a.getId());
        mail.notify(studentUser, templates.interviewScheduled(studentUser.getLocale(), studentUser.getFullName(),
                a.getInternship().getTitle(), company, req.at(), a.getInterviewLocation(), a.getId()));
        audit.log(companyUserId, "SCHEDULE_INTERVIEW", "APPLICATION", a.getId(), req.at().toString());
        return detail(a);
    }

    @Transactional
    public ApplicationSummary shortlist(Long companyUserId, Long id, boolean on) {
        Application a = lookup.companyApplication(companyUserId, id);
        a.setShortlisted(on);
        return mappers.application(a, true);
    }

    // ---------- shared ----------

    @Transactional(readOnly = true)
    public ApplicationDetail anyDetail(Long id) {
        return detail(lookup.application(id));
    }

    private void changeStatus(Application a, ApplicationStatus status, String note, User actor) {
        a.setStatus(status);
        a.setUpdatedAt(Instant.now());
        events.save(new ApplicationEvent(a, status, note, actor));
    }

    private void tellStudent(Application a) {
        User studentUser = a.getStudent().getUser();
        String title = a.getInternship().getTitle();
        String company = a.getInternship().getCompany().getName();
        notifications.notify(studentUser, "STATUS_CHANGED",
                Map.of("internship", title, "company", company, "status", a.getStatus().name()),
                "/student/applications/" + a.getId());
        mail.notify(studentUser, templates.statusChanged(studentUser.getLocale(), studentUser.getFullName(), title,
                company, a.getStatus(), a.getId()));
    }

    ApplicationDetail detail(Application a) {
        List<EventResponse> history = events.findByApplicationIdOrderByCreatedAtAsc(a.getId()).stream()
                .map(e -> new EventResponse(e.getStatus(), e.getNote(), e.getCreatedAt())).toList();
        long messageCount = messages.findByApplicationIdOrderByCreatedAtAsc(a.getId()).size();
        Mappers.Flags flags = internshipService.flagsForStudent(a.getStudent().getId());
        return new ApplicationDetail(a.getId(), a.getStatus(), a.getPreviousStatus(),
                mappers.internship(a.getInternship(), flags, null, null), mappers.student(a.getStudent()),
                a.getCoverNote(), a.isShortlisted(), a.getInterviewAt(), a.getInterviewLocation(),
                a.getInterviewNote(), a.getDecisionNote(), history,
                !a.getStatus().isFinal(),
                a.getStatus() == ApplicationStatus.WITHDRAWN && a.getPreviousStatus() != null,
                messageCount, a.getCreatedAt(), a.getUpdatedAt());
    }
}
