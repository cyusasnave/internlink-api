package rw.ac.ur.internlink.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import rw.ac.ur.internlink.domain.ApplicationStatus;
import rw.ac.ur.internlink.domain.Audience;
import rw.ac.ur.internlink.domain.Role;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class MiscDtos {
    private MiscDtos() {
    }

    public record ApiError(int status, String code, String message, Map<String, String> fieldErrors) {
    }

    public record MetaResponse(List<String> districts, List<String> departments, List<String> skills,
                               List<String> industries, String school) {
    }

    public record PublicStats(long students, long companies, long openInternships, long placements) {
    }

    public record NotificationResponse(Long id, String type, Map<String, String> data, String link, boolean read,
                                       Instant createdAt) {
    }

    public record AnnouncementResponse(Long id, String title, String body, Audience audience, boolean active,
                                       LocalDate expiresAt, Instant createdAt, String createdByName) {
    }

    public record AnnouncementRequest(
            @NotBlank(message = "Enter a title.") @Size(max = 200) String title,
            @Size(max = 4000) String body,
            @NotNull(message = "Pick who sees it.") Audience audience,
            Boolean active,
            LocalDate expiresAt) {
    }

    public record MessageResponse(Long id, Long applicationId, Long senderId, String senderName, String body,
                                  Instant createdAt, Instant readAt) {
    }

    public record ThreadResponse(Long applicationId, String internshipTitle, String companyName,
                                 String studentName, String counterpartName, ApplicationStatus status,
                                 MessageResponse lastMessage, long unread) {
    }

    public record SendMessageRequest(@NotBlank(message = "Write a message.") @Size(max = 4000) String body) {
    }

    public record NameCount(String name, long count) {
    }

    public record ManageStats(long students, long companies, long verifiedCompanies, long pendingCompanies,
                              long openInternships, long totalInternships, long applications,
                              Map<String, Long> applicationsByStatus, long placements,
                              List<NameCount> topSkills, List<NameCount> placementsByDepartment,
                              long coordinators, long admins) {
    }

    public record VerifyRequest(@Size(max = 500) String note) {
    }

    public record UserRow(Long id, String email, String fullName, Role role, boolean enabled, boolean emailVerified,
                          Instant createdAt, Instant lastLoginAt) {
    }

    public record CreateUserRequest(
            @NotBlank(message = "Enter a name.") @Size(max = 160) String fullName,
            @NotBlank @Email(message = "Enter a valid email address.") String email,
            @NotBlank @Size(min = 8, max = 100, message = "Passwords need at least 8 characters.") String password,
            @NotNull Role role) {
    }

    public record RoleUpdate(@NotNull Role role) {
    }

    public record AuditRow(Long id, String actorName, String actorEmail, String action, String targetType,
                           Long targetId, String details, Instant createdAt) {
    }
}
