package com.rahul.insurance.dto;

import com.rahul.insurance.entity.User;
import jakarta.validation.constraints.*;

public record CreateStaffRequest(
    @NotBlank(message = "Full name is required") @Size(max = 120) String fullName,
    @NotBlank(message = "Email is required") @Email(message = "Invalid email address") @Size(max = 120) String email,
    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
    @Pattern(regexp = PasswordRules.REGEX, message = PasswordRules.MESSAGE)
    String password,
    @NotNull(message = "Role is required") User.Role role
) {}
