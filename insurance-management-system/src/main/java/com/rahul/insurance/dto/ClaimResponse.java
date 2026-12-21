package com.rahul.insurance.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rahul.insurance.entity.Claim;
import com.rahul.insurance.entity.Customer;
import com.rahul.insurance.entity.Policy;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * What the API returns for a claim.
 * The risk section is only filled in for staff: customers never see fraud scores,
 * because that would teach a fraudster how to beat the engine.
 */
public record ClaimResponse(
    Long id, String description, BigDecimal claimAmount, LocalDateTime incidentDate,
    Claim.ClaimStatus status, String reviewNotes, String reviewedBy, LocalDateTime reviewedAt,
    LocalDateTime createdAt, LocalDateTime updatedAt,
    PolicySummary policy, CustomerSummary customer, Risk risk
) {
    private static final ObjectMapper JSON = new ObjectMapper();

    public record PolicySummary(Long id, String policyNumber, String policyType, BigDecimal coverageAmount) {}

    public record CustomerSummary(Long id, String name, String email) {}

    public record Risk(
        Claim.ScoringStatus scoringStatus, Claim.RiskLevel level, Integer score, String recommendedAction,
        Double anomalyScore, Double llmScore, JsonNode anomalyBreakdown, String llmEvidence, JsonNode llmDetails
    ) {}

    public static ClaimResponse from(Claim c, boolean includeRisk) {
        Policy p = c.getPolicy();
        Customer cu = p != null ? p.getCustomer() : null;
        PolicySummary policy = p == null ? null
            : new PolicySummary(p.getId(), p.getPolicyNumber(), p.getPolicyType(), p.getCoverageAmount());
        CustomerSummary customer = cu == null ? null
            : new CustomerSummary(cu.getId(), cu.getFirstName() + " " + cu.getLastName(), cu.getEmail());

        Risk risk = null;
        if (includeRisk) {
            risk = new Risk(c.effectiveScoringStatus(), c.getRiskLevel(), c.getRiskScore(), c.getRecommendedAction(),
                c.getAnomalyScore(), c.getLlmScore(), parse(c.getAnomalyBreakdown()), c.getLlmEvidence(),
                parse(c.getLlmDetails()));
        }
        return new ClaimResponse(c.getId(), c.getDescription(), c.getClaimAmount(), c.getIncidentDate(),
            c.getStatus(), c.getReviewNotes(), includeRisk ? c.getReviewedBy() : null, c.getReviewedAt(),
            c.getCreatedAt(), c.getUpdatedAt(), policy, customer, risk);
    }

    private static JsonNode parse(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return JSON.readTree(json);
        } catch (Exception e) {
            return null;
        }
    }
}
