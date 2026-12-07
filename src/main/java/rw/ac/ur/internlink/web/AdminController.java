package rw.ac.ur.internlink.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import rw.ac.ur.internlink.domain.Role;
import rw.ac.ur.internlink.dto.MiscDtos.AuditRow;
import rw.ac.ur.internlink.dto.MiscDtos.CreateUserRequest;
import rw.ac.ur.internlink.dto.MiscDtos.RoleUpdate;
import rw.ac.ur.internlink.dto.MiscDtos.UserRow;
import rw.ac.ur.internlink.dto.PageResponse;
import rw.ac.ur.internlink.security.AuthUser;
import rw.ac.ur.internlink.service.AdminService;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService admin;

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/users")
    public PageResponse<UserRow> users(@RequestParam(required = false) String q,
                                       @RequestParam(required = false) Role role,
                                       @RequestParam(required = false) Boolean enabled,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return admin.users(q, role, enabled, page, size);
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public UserRow create(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody CreateUserRequest req) {
        return admin.createStaff(me.id(), req);
    }

    @PostMapping("/users/{id}/enable")
    public UserRow enable(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return admin.setEnabled(me.id(), id, true);
    }

    @PostMapping("/users/{id}/disable")
    public UserRow disable(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return admin.setEnabled(me.id(), id, false);
    }

    @PutMapping("/users/{id}/role")
    public UserRow role(@AuthenticationPrincipal AuthUser me, @PathVariable Long id, @Valid @RequestBody RoleUpdate req) {
        return admin.setRole(me.id(), id, req.role());
    }

    @DeleteMapping("/users/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        admin.delete(me.id(), id);
    }

    @GetMapping("/audit")
    public PageResponse<AuditRow> audit(@RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "30") int size) {
        return admin.auditLog(page, size);
    }
}
