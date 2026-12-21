package com.rahul.insurance.service;

import com.rahul.insurance.dto.AuditLogResponse;
import com.rahul.insurance.dto.PageResponse;
import com.rahul.insurance.entity.AuditLog;
import com.rahul.insurance.repository.AuditLogRepository;
import com.rahul.insurance.security.AuthUser;
import com.rahul.insurance.security.ClientIp;
import com.rahul.insurance.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Writes the audit trail: logins, claim decisions, uploads, admin actions.
 * Never put passwords, tokens or file contents in the details.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    public static final String SYSTEM = "system";

    private final AuditLogRepository repository;
    private final CurrentUser currentUser;

    /** Records an action by the logged-in user. */
    @Transactional
    public void record(String action, String entityType, Long entityId, String details) {
        AuthUser user = currentUser.find().orElse(null);
        record(user != null ? user.email() : "anonymous", user != null ? user.role().name() : null,
            action, entityType, entityId, details);
    }

    /** Records an action by a background job. */
    @Transactional
    public void recordSystem(String action, String entityType, Long entityId, String details) {
        record(SYSTEM, "SYSTEM", action, entityType, entityId, details);
    }

    @Transactional
    public void record(String actor, String actorRole, String action, String entityType, Long entityId, String details) {
        repository.save(AuditLog.builder()
            .actor(clean(actor, 255))
            .actorRole(actorRole)
            .action(action)
            .entityType(entityType)
            .entityId(entityId)
            .details(clean(details, 1000))
            .ipAddress(ClientIp.current())
            .build());
    }

    @Transactional(readOnly = true)
    public List<AuditLog> forEntity(String entityType, Long entityId) {
        return repository.findByEntityTypeAndEntityIdOrderByCreatedAtAsc(entityType, entityId);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(String action, String actor, int page, int size) {
        String a = (action == null || action.isBlank()) ? null : action.trim().toUpperCase();
        String who = (actor == null || actor.isBlank()) ? null : actor.trim();
        return PageResponse.of(repository.search(a, who, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100))),
            AuditLogResponse::from);
    }

    /** Removes line breaks and control characters (stops fake log lines) and trims to length. */
    private static String clean(String value, int max) {
        if (value == null) return null;
        String s = value.replaceAll("[\\p{Cntrl}]", " ").trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}
