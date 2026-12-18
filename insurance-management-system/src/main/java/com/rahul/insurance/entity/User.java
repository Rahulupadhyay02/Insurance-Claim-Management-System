package com.rahul.insurance.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * A login account. Every user has exactly one role.
 * CUSTOMER accounts are linked to a Customer record so they can only see their own data.
 */
@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    /** BCrypt hash. The plain password is never stored. */
    @Column(nullable = false)
    @ToString.Exclude
    private String passwordHash;

    @Column(nullable = false)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /** Set only for CUSTOMER accounts. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", unique = true)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Customer customer;

    @Builder.Default
    @Column(nullable = false)
    private boolean enabled = true;

    /** Failed logins in a row. Reset after a successful login or a lockout. */
    @Builder.Default
    @Column(nullable = false)
    private int failedLoginAttempts = 0;

    /** While this is in the future, the account cannot log in. */
    private LocalDateTime lockedUntil;

    private LocalDateTime lastLoginAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public boolean isLocked() {
        return lockedUntil != null && lockedUntil.isAfter(LocalDateTime.now());
    }

    public enum Role {
        CUSTOMER, ADJUSTER, ADMIN
    }
}
