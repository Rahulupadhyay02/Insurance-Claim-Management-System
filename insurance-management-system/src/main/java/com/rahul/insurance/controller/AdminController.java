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
