package com.rahul.insurance.dto;

import com.rahul.insurance.entity.Customer;
import com.rahul.insurance.entity.Policy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record PolicyResponse(
    Long id, String policyNumber, String policyType,
    BigDecimal coverageAmount, BigDecimal premiumAmount,
    LocalDate startDate, LocalDate endDate, Policy.PolicyStatus status,
    Long customerId, String customerName, LocalDateTime createdAt
) {
    public static PolicyResponse from(Policy p) {
        Customer c = p.getCustomer();
        return new PolicyResponse(p.getId(), p.getPolicyNumber(), p.getPolicyType(),
            p.getCoverageAmount(), p.getPremiumAmount(), p.getStartDate(), p.getEndDate(), p.getStatus(),
            c != null ? c.getId() : null,
            c != null ? c.getFirstName() + " " + c.getLastName() : null,
            p.getCreatedAt());
    }
}
