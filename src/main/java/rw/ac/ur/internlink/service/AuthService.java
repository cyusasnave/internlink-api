package rw.ac.ur.internlink.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ac.ur.internlink.domain.*;
import rw.ac.ur.internlink.dto.AuthDtos.*;
import rw.ac.ur.internlink.repo.CompanyRepository;
import rw.ac.ur.internlink.repo.StudentProfileRepository;
import rw.ac.ur.internlink.repo.UserRepository;
import rw.ac.ur.internlink.repo.UserTokenRepository;
import rw.ac.ur.internlink.security.JwtService;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final StudentProfileRepository students;
    private final CompanyRepository companies;
    private final UserTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final MailService mail;
    private final EmailTemplates templates;
    private final NotificationService notifications;
    private final AuditService audit;

    public AuthService(UserRepository users, StudentProfileRepository students, CompanyRepository companies,
                       UserTokenRepository tokens, PasswordEncoder encoder, JwtService jwt, MailService mail,
                       EmailTemplates templates, NotificationService notifications, AuditService audit) {
        this.users = users;
        this.students = students;
        this.companies = companies;
        this.tokens = tokens;
        this.encoder = encoder;
        this.jwt = jwt;
        this.mail = mail;
        this.templates = templates;
        this.notifications = notifications;
        this.audit = audit;
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public static String normalizeLocale(String locale) {
        return "fr".equalsIgnoreCase(locale) ? "fr" : "en";
    }

    @Transactional
    public AuthResponse registerStudent(RegisterStudentRequest req) {
        String email = normalizeEmail(req.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("email_taken", "An account with this email already exists. Sign in instead.");
        }
        if (students.existsByStudentNumber(req.studentNumber())) {
            throw ApiException.conflict("student_number_taken",
                    "This student number is already registered. Sign in, or contact the internship office.");
        }
        User user = newUser(req.fullName(), email, req.password(), Role.STUDENT, req.locale());
        StudentProfile profile = new StudentProfile();
        profile.setUser(user);
        profile.setStudentNumber(req.studentNumber());
        students.save(profile);
        sendVerification(user);
        audit.log(user.getId(), "REGISTER", "STUDENT", profile.getId(), email);
        return session(user);
    }

    @Transactional
    public AuthResponse registerCompany(RegisterCompanyRequest req) {
        String email = normalizeEmail(req.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("email_taken", "An account with this email already exists. Sign in instead.");
        }
        User user = newUser(req.fullName(), email, req.password(), Role.COMPANY, req.locale());
        Company company = new Company();
        company.setUser(user);
        company.setName(req.companyName().trim());
        companies.save(company);
        sendVerification(user);
        notifications.notifyStaff("COMPANY_PENDING", Map.of("company", company.getName()),
                "/manage/companies?status=PENDING");
        audit.log(user.getId(), "REGISTER", "COMPANY", company.getId(), company.getName());
        return session(user);
    }

    private User newUser(String fullName, String email, String password, Role role, String locale) {
        User user = new User();
        user.setFullName(fullName.trim());
        user.setEmail(email);
        user.setPasswordHash(encoder.encode(password));
        user.setRole(role);
        user.setLocale(normalizeLocale(locale));
        return users.save(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        User user = users.findByEmailIgnoreCase(normalizeEmail(req.email()))
                .filter(u -> encoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "bad_credentials",
                        "That email and password don't match. Check both and try again."));
        if (!user.isEnabled()) {
            throw ApiException.forbidden("account_disabled",
                    "This account is turned off. Contact the School of ICT internship office.");
        }
        user.setLastLoginAt(Instant.now());
        return session(user);
    }

    private AuthResponse session(User user) {
        return new AuthResponse(jwt.issue(user), jwt.getExpirationMs(), account(user));
    }

    @Transactional(readOnly = true)
    public AccountResponse account(Long userId) {
        return account(users.findById(userId).orElseThrow(() -> ApiException.notFound("Account not found.")));
    }

    private AccountResponse account(User user) {
        VerificationStatus companyStatus = null;
        Integer completion = null;
        if (user.getRole() == Role.COMPANY) {
            companyStatus = companies.findByUserId(user.getId()).map(Company::getVerificationStatus).orElse(null);
        } else if (user.getRole() == Role.STUDENT) {
            completion = students.findByUserId(user.getId()).map(StudentProfile::completion).orElse(0);
        }
        return new AccountResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole(),
                user.getLocale(), user.isEmailVerified(), user.isEmailNotifications(), user.getCreatedAt(),
                companyStatus, completion);
    }

    @Transactional
    public AccountResponse updateAccount(Long userId, UpdateAccountRequest req) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("Account not found."));
        if (req.fullName() != null && !req.fullName().isBlank()) {
            user.setFullName(req.fullName().trim());
        }
        if (req.locale() != null) {
            user.setLocale(normalizeLocale(req.locale()));
        }
        if (req.emailNotifications() != null) {
            user.setEmailNotifications(req.emailNotifications());
        }
        return account(user);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest req) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("Account not found."));
        if (!encoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("bad_password", "Your current password is not right. Try again.");
        }
        user.setPasswordHash(encoder.encode(req.newPassword()));
        audit.log(userId, "CHANGE_PASSWORD", "USER", userId, null);
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest req) {
        users.findByEmailIgnoreCase(normalizeEmail(req.email())).filter(User::isEnabled).ifPresent(user -> {
            String token = newToken(user, TokenType.RESET_PASSWORD, Duration.ofHours(1));
            mail.send(user.getEmail(), templates.resetPassword(user.getLocale(), user.getFullName(), token));
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        UserToken token = usableToken(req.token(), TokenType.RESET_PASSWORD,
                "This reset link has expired or was already used. Ask for a new one.");
        User user = token.getUser();
        user.setPasswordHash(encoder.encode(req.password()));
        token.setUsedAt(Instant.now());
        audit.log(user.getId(), "RESET_PASSWORD", "USER", user.getId(), null);
    }

    @Transactional
    public void verifyEmail(TokenRequest req) {
        UserToken token = usableToken(req.token(), TokenType.VERIFY_EMAIL,
                "This confirmation link has expired or was already used. Sign in and ask for a new one.");
        token.getUser().setEmailVerified(true);
        token.setUsedAt(Instant.now());
    }

    @Transactional
    public void resendVerification(Long userId) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("Account not found."));
        if (!user.isEmailVerified()) {
            sendVerification(user);
        }
    }

    private void sendVerification(User user) {
        String token = newToken(user, TokenType.VERIFY_EMAIL, Duration.ofHours(48));
        mail.send(user.getEmail(), templates.verifyEmail(user.getLocale(), user.getFullName(), token));
    }

    private String newToken(User user, TokenType type, Duration ttl) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new UserToken(user, value, type, Instant.now().plus(ttl)));
        return value;
    }

    private UserToken usableToken(String value, TokenType type, String message) {
        return tokens.findByToken(value)
                .filter(t -> t.getType() == type && t.isUsable())
                .orElseThrow(() -> ApiException.badRequest("invalid_token", message));
    }
}
