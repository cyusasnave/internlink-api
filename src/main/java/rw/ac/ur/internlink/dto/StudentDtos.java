package rw.ac.ur.internlink.dto;

import jakarta.validation.constraints.*;
import rw.ac.ur.internlink.dto.ApplicationDtos.ApplicationSummary;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipSummary;
import rw.ac.ur.internlink.dto.MiscDtos.AnnouncementResponse;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class StudentDtos {
    private StudentDtos() {
    }

    public static final String SCHOOL = "School of ICT";

    public record StudentProfileResponse(Long id, Long userId, String fullName, String email, String studentNumber,
                                         String school, String phone, String gender, LocalDate dateOfBirth,
                                         String district, String department, Integer yearOfStudy, String bio,
                                         String linkedinUrl, String githubUrl, List<String> skills,
                                         boolean hasCv, String cvName, Instant cvUploadedAt,
                                         int completion, boolean readyToApply, Instant updatedAt) {
    }

    /** Fields left null are not changed, so the profile form can save one step at a time. */
    public record StudentProfileUpdate(
            @Size(max = 160) String fullName,
            @Pattern(regexp = "^$|^\\+?[0-9 ]{9,16}$", message = "Phone numbers have 10 digits, like 0788 123 456.") String phone,
            @Size(max = 20) String gender,
            @Past(message = "Pick a date in the past.") LocalDate dateOfBirth,
            String district,
            String department,
            @Min(value = 1, message = "Pick a year from 1 to 5.") @Max(value = 5, message = "Pick a year from 1 to 5.") Integer yearOfStudy,
            @Size(max = 2000, message = "Keep your bio under 2000 characters.") String bio,
            @Size(max = 255) String linkedinUrl,
            @Size(max = 255) String githubUrl) {
    }

    public record SkillsUpdate(@NotNull @Size(max = 20, message = "Pick at most 20 skills.") List<String> skills) {
    }

    public record StudentBrief(Long id, Long userId, String fullName, String email, String studentNumber,
                               String department, Integer yearOfStudy, String district, List<String> skills,
                               boolean hasCv, int completion) {
    }

    public record StudentDashboard(String fullName, int profileCompletion, boolean readyToApply, long inList,
                                   Map<String, Long> applicationCounts, List<InternshipSummary> recommended,
                                   List<ApplicationSummary> recent, List<AnnouncementResponse> announcements,
                                   long unreadMessages) {
    }

    public record SendListRequest(List<Long> internshipIds, @Size(max = 2000) String coverNote) {
    }

    public record SendListResponse(int sent, List<ApplicationSummary> applications, List<String> skipped) {
    }
}
