package com.rahul.insurance.dto;

import com.rahul.insurance.entity.AuditLog;

import java.time.LocalDateTime;

public record AuditLogResponse(
    Long id, String actor, String actorRole, String action,
    String entityType, Long entityId, String details, String ipAddress, LocalDateTime createdAt
) {
    public static AuditLogResponse from(AuditLog a) {
        return new AuditLogResponse(a.getId(), a.getActor(), a.getActorRole(), a.getAction(),
            a.getEntityType(), a.getEntityId(), a.getDetails(), a.getIpAddress(), a.getCreatedAt());
    }
}
