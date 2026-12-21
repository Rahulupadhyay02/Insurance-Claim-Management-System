package com.rahul.insurance.dto;

/** Numbers for a customer's own home page. */
public record CustomerStatsResponse(long policies, long activePolicies, long claims, long pending, long approved, long rejected) {}
