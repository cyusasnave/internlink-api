package rw.ac.ur.internlink.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import rw.ac.ur.internlink.domain.*;
import rw.ac.ur.internlink.dto.ApplicationDtos.ApplicationSummary;
import rw.ac.ur.internlink.dto.ApplicationDtos.InternshipBrief;
import rw.ac.ur.internlink.dto.CompanyDtos.CompanyProfileResponse;
import rw.ac.ur.internlink.dto.InternshipDtos.CompanyBrief;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipSummary;
import rw.ac.ur.internlink.dto.MiscDtos.*;
import rw.ac.ur.internlink.dto.StudentDtos;
import rw.ac.ur.internlink.dto.StudentDtos.StudentBrief;
import rw.ac.ur.internlink.dto.StudentDtos.StudentProfileResponse;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

/** Turns entities into the shapes the API returns. Entities never leave the service layer. */
@Component
public class Mappers {

    /** Which internships the viewing student has in their list, saved, or applied to. */
    public record Flags(Set<Long> inList, Set<Long> saved, Set<Long> applied) {
        public static final Flags NONE = new Flags(Set.of(), Set.of(), Set.of());
    }

    private final ObjectMapper objectMapper;

    public Mappers(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public static String logoUrl(Company c) {
        return c.getLogoPath() == null ? null : "/api/files/" + c.getLogoPath();
    }

    public CompanyBrief company(Company c) {
        return new CompanyBrief(c.getId(), c.getName(), c.isVerified(), c.getVerificationStatus(), logoUrl(c),
                c.getDistrict(), c.getIndustry(), c.getWebsite());
    }

    public InternshipSummary internship(Internship i, Flags flags, Long applicantCount, Integer matchScore) {
        Flags f = flags == null ? Flags.NONE : flags;
        return new InternshipSummary(i.getId(), i.getTitle(), company(i.getCompany()), i.getDistrict(),
                i.getWorkMode(), i.getDurationMonths(), i.isPaid(), i.getStipendRwf(), i.getSlots(),
                i.getDeadline(), i.getStatus(), new ArrayList<>(i.getSkills()), i.getCreatedAt(),
                i.isAcceptingApplications(),
                f.inList().contains(i.getId()), f.saved().contains(i.getId()), f.applied().contains(i.getId()),
                applicantCount, matchScore);
    }

    public InternshipBrief internshipBrief(Internship i) {
        return new InternshipBrief(i.getId(), i.getTitle(), company(i.getCompany()), i.getDistrict(), i.getDeadline());
    }

    public StudentProfileResponse student(StudentProfile p) {
        User u = p.getUser();
        return new StudentProfileResponse(p.getId(), u.getId(), u.getFullName(), u.getEmail(), p.getStudentNumber(),
                StudentDtos.SCHOOL, p.getPhone(), p.getGender(), p.getDateOfBirth(), p.getDistrict(),
                p.getDepartment(), p.getYearOfStudy(), p.getBio(), p.getLinkedinUrl(), p.getGithubUrl(),
                new ArrayList<>(p.getSkills()), p.getCvPath() != null, p.getCvName(), p.getCvUploadedAt(),
                p.completion(), p.readyToApply(), p.getUpdatedAt());
    }

    public StudentBrief studentBrief(StudentProfile p) {
        User u = p.getUser();
        return new StudentBrief(p.getId(), u.getId(), u.getFullName(), u.getEmail(), p.getStudentNumber(),
                p.getDepartment(), p.getYearOfStudy(), p.getDistrict(), new ArrayList<>(p.getSkills()),
                p.getCvPath() != null, p.completion());
    }

    public ApplicationSummary application(Application a, boolean includeStudent) {
        return new ApplicationSummary(a.getId(), a.getStatus(), internshipBrief(a.getInternship()),
                includeStudent ? studentBrief(a.getStudent()) : null, a.isShortlisted(), a.getInterviewAt(),
                a.getInterviewLocation(), a.getCreatedAt(), a.getUpdatedAt());
    }

    public AnnouncementResponse announcement(Announcement a) {
        return new AnnouncementResponse(a.getId(), a.getTitle(), a.getBody(), a.getAudience(), a.isActive(),
                a.getExpiresAt(), a.getCreatedAt(), a.getCreatedBy() == null ? null : a.getCreatedBy().getFullName());
    }

    public NotificationResponse notification(Notification n) {
        Map<String, String> data = Map.of();
        if (n.getData() != null) {
            try {
                data = objectMapper.readValue(n.getData(), new TypeReference<Map<String, String>>() {
                });
            } catch (Exception ignored) {
                // Old or broken data shows as a notification without details.
            }
        }
        return new NotificationResponse(n.getId(), n.getType(), data, n.getLink(), n.isRead(), n.getCreatedAt());
    }

    public MessageResponse message(Message m) {
        return new MessageResponse(m.getId(), m.getApplication().getId(), m.getSender().getId(),
                m.getSender().getFullName(), m.getBody(), m.getCreatedAt(), m.getReadAt());
    }

    public CompanyProfileResponse companyProfile(Company c, long internshipCount) {
        User u = c.getUser();
        return new CompanyProfileResponse(c.getId(), c.getName(), c.getDescription(), c.getWebsite(),
                c.getIndustry(), c.getDistrict(), c.getAddress(), c.getPhone(), c.getRegistrationNumber(),
                logoUrl(c), c.getVerificationStatus(), c.getVerificationNote(), c.getVerifiedAt(), u.getId(),
                u.getFullName(), u.getEmail(), c.getCreatedAt(), internshipCount);
    }

    public UserRow userRow(User u) {
        return new UserRow(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.isEnabled(), u.isEmailVerified(),
                u.getCreatedAt(), u.getLastLoginAt());
    }

    public String json(Map<String, String> data) {
        try {
            return objectMapper.writeValueAsString(data);
        } catch (Exception e) {
            return "{}";
        }
    }
}
