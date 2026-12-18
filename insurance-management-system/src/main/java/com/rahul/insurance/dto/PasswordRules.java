package com.rahul.insurance.dto;

/** One place for the password policy, shared by sign-up and staff creation. */
public final class PasswordRules {
    private PasswordRules() {}

    /** At least one lowercase letter, one uppercase letter and one digit. */
    public static final String REGEX = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$";
    public static final String MESSAGE = "Password needs an uppercase letter, a lowercase letter and a number";
}
