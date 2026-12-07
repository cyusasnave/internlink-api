package rw.ac.ur.internlink.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import rw.ac.ur.internlink.domain.VerificationStatus;
import rw.ac.ur.internlink.dto.ApplicationDtos.ApplicationSummary;
import rw.ac.ur.internlink.dto.MiscDtos.AnnouncementResponse;

import java.time.Instant;
import java.util.List;

public final class CompanyDtos {
    private CompanyDtos() {
    }

    public record CompanyProfileResponse(Long id, String name, String description, String website, String industry,
                                         String district, String address, String phone, String registrationNumber,
                                         String logoUrl, VerificationStatus verificationStatus,
                                         String verificationNote, Instant verifiedAt, Long userId,
                                         String contactName, String contactEmail, Instant createdAt,
                                         long internshipCount) {
    }

    public record CompanyProfileUpdate(
            @NotBlank(message = "Enter the company name.") @Size(max = 160) String name,
            @Size(max = 4000) String description,
            @Size(max = 255) String website,
            String industry,
            String district,
            @Size(max = 255) String address,
            @Pattern(regexp = "^$|^\\+?[0-9 ]{9,16}$", message = "Phone numbers have 10 digits, like 0788 123 456.") String phone,
            @Size(max = 40) String registrationNumber) {
    }

    public record CompanyDashboard(String companyName, VerificationStatus verificationStatus,
                                   String verificationNote, long openInternships, long totalApplicants,
                                   long newApplicants, long upcomingInterviews, long accepted,
                                   List<ApplicationSummary> recent, List<AnnouncementResponse> announcements,
                                   long unreadMessages) {
    }
}
