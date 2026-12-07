package rw.ac.ur.internlink.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import rw.ac.ur.internlink.domain.ApplicationStatus;
import rw.ac.ur.internlink.dto.InternshipDtos.CompanyBrief;
import rw.ac.ur.internlink.dto.InternshipDtos.InternshipSummary;
import rw.ac.ur.internlink.dto.StudentDtos.StudentBrief;
import rw.ac.ur.internlink.dto.StudentDtos.StudentProfileResponse;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ApplicationDtos {
    private ApplicationDtos() {
    }

    public record InternshipBrief(Long id, String title, CompanyBrief company, String district, LocalDate deadline) {
    }

    public record ApplicationSummary(Long id, ApplicationStatus status, InternshipBrief internship,
                                     StudentBrief student, boolean shortlisted, Instant interviewAt,
                                     String interviewLocation, Instant createdAt, Instant updatedAt) {
    }

    public record EventResponse(ApplicationStatus status, String note, Instant at) {
    }

    public record ApplicationDetail(Long id, ApplicationStatus status, ApplicationStatus previousStatus,
                                    InternshipSummary internship, StudentProfileResponse student,
                                    String coverNote, boolean shortlisted, Instant interviewAt,
                                    String interviewLocation, String interviewNote, String decisionNote,
                                    List<EventResponse> events, boolean canWithdraw, boolean canUndoWithdraw,
                                    long messageCount, Instant createdAt, Instant updatedAt) {
    }

    public record StatusChangeRequest(@NotNull(message = "Pick a status.") ApplicationStatus status,
                                      @Size(max = 2000) String note) {
    }

    public record InterviewRequest(
            @NotNull(message = "Pick a date and time.") @Future(message = "Pick a time in the future.") Instant at,
            @NotBlank(message = "Say where the interview happens.") @Size(max = 255) String location,
            @Size(max = 2000) String note) {
    }

    public record ShortlistRequest(boolean shortlisted) {
    }
}
