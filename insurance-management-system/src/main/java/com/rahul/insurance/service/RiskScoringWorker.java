package com.rahul.insurance.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rahul.insurance.dto.RiskEngineResult;
import com.rahul.insurance.entity.Claim;
import com.rahul.insurance.repository.ClaimRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Runs the risk engine in the background.
 *
 * Before: the customer waited for the LLM call (several seconds) when submitting.
 * Now: the claim is saved at once, and this worker scores it right after the
 * transaction commits. The database connection is NOT held during the LLM call.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RiskScoringWorker {

    private final ClaimRepository claimRepository;
    private final RiskAssessmentService riskAssessmentService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    @Async("riskScoringExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onClaimSubmitted(ClaimSubmittedEvent event) {
        score(event.claimId());
    }

    public void score(Long claimId) {
        // 1. Load the claim with its policy and customer (short transaction).
        Claim claim = transactionTemplate.execute(status -> claimRepository.findDetailedById(claimId).orElse(null));
        if (claim == null) {
            log.warn("Risk scoring skipped: claim {} no longer exists", claimId);
            return;
        }

        // 2. Slow part, outside any transaction: history analysis + LLM.
        RiskEngineResult result;
        try {
            result = riskAssessmentService.evaluateClaim(claim, claim.getPolicy());
        } catch (Exception e) {
            log.error("Risk scoring failed for claim {}", claimId, e);
            transactionTemplate.executeWithoutResult(status -> claimRepository.findById(claimId).ifPresent(c -> {
                c.setScoringStatus(Claim.ScoringStatus.FAILED);
                auditService.recordSystem("RISK_SCORING_FAILED", "Claim", claimId, "Risk engine error; manual review needed");
            }));
            return;
        }

        // 3. Save the result (short transaction).
        transactionTemplate.executeWithoutResult(status -> claimRepository.findById(claimId).ifPresent(c -> {
            apply(c, result);
            auditService.recordSystem("RISK_SCORED", "Claim", claimId,
                "Score " + result.getFinalRiskScore() + "/100, " + result.getRiskLevel()
                    + " risk, recommended " + result.getRecommendedAction());
        }));
    }

    private void apply(Claim claim, RiskEngineResult result) {
        claim.setRiskLevel(result.getRiskLevel());
        claim.setRiskScore(result.getFinalRiskScore());
        claim.setRecommendedAction(result.getRecommendedAction());
        claim.setScoringStatus(Claim.ScoringStatus.COMPLETED);

        if (result.getAnomalyResult() != null) {
            claim.setAnomalyScore(result.getAnomalyResult().getCompositeAnomalyScore());
            claim.setAnomalyBreakdown(toJson(result.getAnomalyResult()));
        }
        if (result.getLlmResult() != null) {
            claim.setLlmScore(result.getLlmResult().getLlmScore());
            claim.setLlmEvidence(result.getLlmResult().getEvidenceSummary());
            claim.setLlmDetails(toJson(result.getLlmResult()));
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }
}
