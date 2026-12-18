package com.rahul.insurance.dto;

import java.math.BigDecimal;
import java.util.List;

/** Numbers for the staff dashboard. */
public record StatsResponse(
    long totalClaims, long pending, long underReview, long approved, long rejected,
    long highRisk, long mediumRisk, long lowRisk, long scoringPending,
    BigDecimal totalClaimed, BigDecimal totalApproved,
    long customers, long activePolicies,
    List<MonthPoint> monthly
) {
    public record MonthPoint(String month, long claims, BigDecimal amount, long highRisk) {}
}
