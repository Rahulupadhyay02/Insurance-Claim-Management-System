package com.rahul.insurance.dto;

import java.time.LocalDateTime;

/**
 * One step in a claim's history, built from the audit log.
 * actor (an email) is only filled in for staff.
 */
public record TimelineEvent(String action, String label, String actor, String actorRole, String details, LocalDateTime at) {}
