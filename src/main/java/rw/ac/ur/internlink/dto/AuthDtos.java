package rw.ac.ur.internlink.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import rw.ac.ur.internlink.domain.Role;
import rw.ac.ur.internlink.domain.VerificationStatus;

import java.time.Instant;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record RegisterStudentRequest(
            @NotBlank(message = "Enter your full name.") @Size(max = 160) String fullName,
            @NotBlank(message = "Enter your email.") @Email(message = "Enter a valid email address.") String email,
            @NotBlank(message = "Choose a password.") @Size(min = 8, max = 100, message = "Passwords need at least 8 characters.") String password,
            @NotBlank(message = "Enter your student number.") @Pattern(regexp = "\\d{9}", message = "Student numbers have 9 digits.") String studentNumber,
            String locale) {
    }

    public record RegisterCompanyRequest(
            @NotBlank(message = "Enter the contact person's name.") @Size(max = 160) String fullName,
            @NotBlank(message = "Enter your email.") @Email(message = "Enter a valid email address.") String email,
            @NotBlank(message = "Choose a password.") @Size(min = 8, max = 100, message = "Passwords need at least 8 characters.") String password,
            @NotBlank(message = "Enter the company name.") @Size(max = 160) String companyName,
            String locale) {
    }

    public record LoginRequest(
            @NotBlank(message = "Enter your email.") String email,
            @NotBlank(message = "Enter your password.") String password) {
    }

    public record AccountResponse(Long id, String email, String fullName, Role role, String locale,
                                  boolean emailVerified, boolean emailNotifications, Instant createdAt,
                                  VerificationStatus companyStatus, Integer profileCompletion) {
    }

    public record AuthResponse(String token, long expiresIn, AccountResponse user) {
    }

    public record UpdateAccountRequest(@Size(max = 160) String fullName,
                                       @Pattern(regexp = "en|fr", message = "Pick English or French.") String locale,
                                       Boolean emailNotifications) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Enter your current password.") String currentPassword,
            @NotBlank @Size(min = 8, max = 100, message = "Passwords need at least 8 characters.") String newPassword) {
    }

    public record ForgotPasswordRequest(@NotBlank(message = "Enter your email.") @Email String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, max = 100, message = "Passwords need at least 8 characters.") String password) {
    }

    public record TokenRequest(@NotBlank String token) {
    }
}
