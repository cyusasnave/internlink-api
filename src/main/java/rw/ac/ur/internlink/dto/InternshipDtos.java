package rw.ac.ur.internlink.dto;

import jakarta.validation.constraints.*;
import rw.ac.ur.internlink.domain.InternshipStatus;
import rw.ac.ur.internlink.domain.VerificationStatus;
import rw.ac.ur.internlink.domain.WorkMode;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class InternshipDtos {
    private InternshipDtos() {
    }

    public record CompanyBrief(Long id, String name, boolean verified, VerificationStatus verificationStatus,
                               String logoUrl, String district, String industry, String website) {
    }

    public record InternshipSummary(Long id, String title, CompanyBrief company, String district, WorkMode workMode,
                                    int durationMonths, boolean paid, Integer stipendRwf, int slots,
                                    LocalDate deadline, InternshipStatus status, List<String> skills,
                                    Instant createdAt, boolean acceptingApplications,
                                    boolean inList, boolean saved, boolean applied,
                                    Long applicantCount, Integer matchScore) {
    }

    public record InternshipDetail(InternshipSummary summary, String description, String responsibilities,
                                   String requirements, LocalDate startDate, String companyDescription,
                                   Long myApplicationId) {
    }

    public record InternshipRequest(
            @NotBlank(message = "Enter a title.") @Size(max = 160) String title,
            @NotBlank(message = "Describe the internship.") @Size(max = 8000) String description,
            @Size(max = 8000) String responsibilities,
            @Size(max = 8000) String requirements,
            @NotBlank(message = "Pick a district.") String district,
            @NotNull(message = "Pick a work mode.") WorkMode workMode,
            @NotNull(message = "Enter the duration.") @Min(value = 1, message = "Internships last at least 1 month.") @Max(value = 24, message = "Internships last at most 24 months.") Integer durationMonths,
            @NotNull Boolean paid,
            @Min(0) Integer stipendRwf,
            @NotNull @Min(value = 1, message = "Offer at least 1 place.") @Max(100) Integer slots,
            @NotNull(message = "Pick a deadline.") @FutureOrPresent(message = "The deadline cannot be in the past.") LocalDate deadline,
            LocalDate startDate,
            @Size(max = 15, message = "Pick at most 15 skills.") List<String> skills) {
    }
}
