package com.rahul.insurance.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Append-only record of who did what, and when.
 * Rows are only ever inserted, never updated or deleted by the application.
 */
@Entity
@Table(name = "audit_logs", indexes = {
    @Index(name = "idx_audit_entity", columnList = "entityType,entityId"),
    @Index(name = "idx_audit_created", columnList = "createdAt")
})
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Email of the person who acted, or "system" for background jobs. */
    @Column(nullable = false)
    private String actor;

    @Column(length = 20)
    private String actorRole;

    /** e.g. LOGIN_SUCCESS, CLAIM_SUBMITTED, CLAIM_APPROVED */
    @Column(nullable = false, length = 50)
    private String action;

    @Column(length = 30)
    private String entityType;

    private Long entityId;

    @Column(length = 1000)
    private String details;

    @Column(length = 64)
    private String ipAddress;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
