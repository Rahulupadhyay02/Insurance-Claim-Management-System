package com.rahul.insurance.dto;

import com.rahul.insurance.entity.User;

import java.time.LocalDateTime;

public record UserResponse(
    Long id, String email, String fullName, User.Role role, Long customerId,
    boolean enabled, boolean locked, LocalDateTime lastLoginAt, LocalDateTime createdAt
) {
    public static UserResponse from(User u) {
        Long customerId = u.getCustomer() != null ? u.getCustomer().getId() : null;
        return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), customerId,
            u.isEnabled(), u.isLocked(), u.getLastLoginAt(), u.getCreatedAt());
    }
}
