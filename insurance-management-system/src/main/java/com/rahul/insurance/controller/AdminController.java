package com.rahul.insurance.controller;

import com.rahul.insurance.dto.*;
import com.rahul.insurance.service.AuditService;
import com.rahul.insurance.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Admin-only: staff accounts and the audit log. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin", description = "User management and audit log (ADMIN only)")
public class AdminController {

    private final UserService userService;
    private final AuditService auditService;

    @GetMapping("/users")
    public List<UserResponse> users() {
        return userService.list();
    }

    @PostMapping("/users")
    public ResponseEntity<UserResponse> createStaff(@Valid @RequestBody CreateStaffRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createStaff(request));
    }

    public record CustomerLoginRequest(
        @jakarta.validation.constraints.NotBlank
        @jakarta.validation.constraints.Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
        @jakarta.validation.constraints.Pattern(regexp = PasswordRules.REGEX, message = PasswordRules.MESSAGE)
        String temporaryPassword) {}

    /** Create a sign-in for an existing customer record (e.g. data from before v2). */
    @PostMapping("/customers/{customerId}/login")
    public ResponseEntity<UserResponse> createCustomerLogin(@PathVariable Long customerId,
                                                           @Valid @RequestBody CustomerLoginRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createCustomerLogin(customerId, request.temporaryPassword()));
    }

    @PutMapping("/users/{id}/status")
    public UserResponse setStatus(@PathVariable Long id, @Valid @RequestBody UpdateUserStatusRequest request) {
        return userService.setEnabled(id, request.enabled());
    }

    @PostMapping("/users/{id}/unlock")
    public UserResponse unlock(@PathVariable Long id) {
        return userService.unlock(id);
    }

    @GetMapping("/audit-logs")
    public PageResponse<AuditLogResponse> auditLogs(
        @RequestParam(required = false) String action,
        @RequestParam(required = false) String actor,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "25") int size) {
        return auditService.search(action, actor, page, size);
    }
}
