package com.rahul.insurance.dto;

import jakarta.validation.constraints.*;

/**
 * Self sign-up for customers. Staff accounts are created by an admin.
 */
public record RegisterRequest(
    @NotBlank(message = "First name is required") @Size(max = 60) String firstName,
    @NotBlank(message = "Last name is required") @Size(max = 60) String lastName,
    @NotBlank(message = "Email is required") @Email(message = "Invalid email address") @Size(max = 120) String email,
    @NotBlank(message = "Phone is required") @Pattern(regexp = "^[0-9]{10}$", message = "Phone must be exactly 10 digits") String phone,
    @Size(max = 300) String address,
    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
    @Pattern(regexp = PasswordRules.REGEX, message = PasswordRules.MESSAGE)
    String password
) {}
