package rw.ac.ur.internlink.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import rw.ac.ur.internlink.dto.AuthDtos.AccountResponse;
import rw.ac.ur.internlink.dto.AuthDtos.ChangePasswordRequest;
import rw.ac.ur.internlink.dto.AuthDtos.UpdateAccountRequest;
import rw.ac.ur.internlink.dto.MiscDtos.AnnouncementResponse;
import rw.ac.ur.internlink.dto.MiscDtos.NotificationResponse;
import rw.ac.ur.internlink.security.AuthUser;
import rw.ac.ur.internlink.service.AnnouncementService;
import rw.ac.ur.internlink.service.AuthService;
import rw.ac.ur.internlink.service.NotificationService;

import java.util.List;
import java.util.Map;

/** Things every signed-in person has: their account, notifications and announcements. */
@RestController
@RequestMapping("/api")
public class AccountController {

    private final AuthService auth;
    private final NotificationService notifications;
    private final AnnouncementService announcements;

    public AccountController(AuthService auth, NotificationService notifications, AnnouncementService announcements) {
        this.auth = auth;
        this.notifications = notifications;
        this.announcements = announcements;
    }

    @GetMapping("/account")
    public AccountResponse me(@AuthenticationPrincipal AuthUser me) {
        return auth.account(me.id());
    }

    @PatchMapping("/account")
    public AccountResponse update(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody UpdateAccountRequest req) {
        return auth.updateAccount(me.id(), req);
    }

    @PostMapping("/account/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void password(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody ChangePasswordRequest req) {
        auth.changePassword(me.id(), req);
    }

    @PostMapping("/account/resend-verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resend(@AuthenticationPrincipal AuthUser me) {
        auth.resendVerification(me.id());
    }

    @GetMapping("/notifications")
    public List<NotificationResponse> notifications(@AuthenticationPrincipal AuthUser me) {
        return notifications.list(me.id());
    }

    @GetMapping("/notifications/unread-count")
    public Map<String, Long> unread(@AuthenticationPrincipal AuthUser me) {
        return Map.of("count", notifications.unread(me.id()));
    }

    @PostMapping("/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        notifications.markRead(me.id(), id);
    }

    @PostMapping("/notifications/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll(@AuthenticationPrincipal AuthUser me) {
        notifications.markAllRead(me.id());
    }

    @GetMapping("/announcements")
    public List<AnnouncementResponse> announcements(@AuthenticationPrincipal AuthUser me) {
        return announcements.activeFor(me.role());
    }
}
