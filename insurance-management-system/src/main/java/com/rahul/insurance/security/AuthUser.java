package com.rahul.insurance.security;

import com.rahul.insurance.entity.User;

/**
 * The logged-in user for the current request.
 * customerId is set only for CUSTOMER accounts.
 */
public record AuthUser(Long id, String email, String fullName, User.Role role, Long customerId) {

    public boolean isStaff() {
        return role == User.Role.ADJUSTER || role == User.Role.ADMIN;
    }

    public boolean isCustomer() {
        return role == User.Role.CUSTOMER;
    }
}
