package com.rahul.insurance.service;

import com.rahul.insurance.dto.ClaimRequest;
import com.rahul.insurance.dto.ClaimResponse;
import com.rahul.insurance.dto.PageResponse;
import com.rahul.insurance.dto.TimelineEvent;
import com.rahul.insurance.entity.AuditLog;
import com.rahul.insurance.entity.Claim;
import com.rahul.insurance.entity.Policy;
import com.rahul.insurance.entity.User;
import com.rahul.insurance.exception.ApiException;
import com.rahul.insurance.exception.BusinessException;
import com.rahul.insurance.exception.ResourceNotFoundException;
import com.rahul.insurance.repository.ClaimRepository;
import com.rahul.insurance.security.AuthUser;
import com.rahul.insurance.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Claim business rules.
 *
 * - Claims only on ACTIVE policies, and never above the coverage amount.
 * - A customer can file and see claims only on their own policies.
 * - Adjusters cannot file claims (separation of duties: the person who files
 *   should not be the person who approves).
 * - Only PENDING or UNDER_REVIEW claims can be decided, and only after scoring.
 * - HIGH-risk claims can be approved only by an ADMIN (four-eyes rule).
 * - Risk scoring runs in the background after the claim is saved.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class ClaimService {

    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "claimAmount", "riskScore", "incidentDate");

    private static final Map<String, String> TIMELINE_LABELS = Map.of(
        "CLAIM_SUBMITTED", "Claim submitted",
        "RISK_SCORED", "Automated risk check completed",
        "RISK_SCORING_FAILED", "Automated risk check failed",
        "RISK_RESCORE_REQUESTED", "Risk check re-run requested",
        "CLAIM_REVIEW_STARTED", "Review started",
        "CLAIM_APPROVED", "Claim approved",
        "CLAIM_REJECTED", "Claim rejected",
        "DOCUMENT_UPLOADED", "Document uploaded",
        "DOCUMENT_DOWNLOADED", "Document viewed");

    private final ClaimRepository claimRepository;
    private final PolicyService policyService;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;

    public ClaimResponse submitClaim(ClaimRequest request) {
        AuthUser user = currentUser.get();
        Policy policy = policyService.getEntity(request.getPolicyId());
        // A customer filing on someone else's policy gets "not found", not a hint that it exists.
        currentUser.checkCanAccessCustomer(policy.getCustomer().getId(), "Policy", policy.getId());

        if (policy.getStatus() != Policy.PolicyStatus.ACTIVE) {
            throw new BusinessException("Cannot submit a claim on a policy with status: " + policy.getStatus());
        }
        if (request.getClaimAmount().compareTo(policy.getCoverageAmount()) > 0) {
            throw new BusinessException("Claim amount (" + request.getClaimAmount()
                + ") exceeds policy coverage (" + policy.getCoverageAmount() + ")");
        }
        if (request.getIncidentDate().toLocalDate().isBefore(policy.getStartDate())) {
            throw new BusinessException("The incident happened before this policy started");
        }

        Claim saved = claimRepository.save(Claim.builder()
            .description(request.getDescription().trim())
            .claimAmount(request.getClaimAmount())
            .incidentDate(request.getIncidentDate())
            .status(Claim.ClaimStatus.PENDING)
            .scoringStatus(Claim.ScoringStatus.PENDING)
            .policy(policy)
            .build());

        auditService.record("CLAIM_SUBMITTED", "Claim", saved.getId(),
            "Amount " + saved.getClaimAmount() + " on policy " + policy.getPolicyNumber());
        events.publishEvent(new ClaimSubmittedEvent(saved.getId()));
        log.info("Claim {} submitted by {} on policy {}", saved.getId(), user.email(), policy.getPolicyNumber());
        return ClaimResponse.from(saved, user.isStaff());
    }

    @Transactional(readOnly = true)
    /**
     * @param status a claim status, "OPEN" for pending + in review, or null for all
     */
    public PageResponse<ClaimResponse> search(String status, Claim.RiskLevel risk, String q,
                                              int page, int size, String sort, String direction) {
        AuthUser user = currentUser.get();
        Long customerFilter = user.isStaff() ? null : user.customerId();
        String field = SORT_FIELDS.contains(sort) ? sort : "createdAt";
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String query = (q == null || q.isBlank()) ? null : q.trim();

        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
            Sort.by(dir, field).and(Sort.by(Sort.Direction.DESC, "id")));
        boolean openOnly = "OPEN".equalsIgnoreCase(status);
        Claim.ClaimStatus exact = null;
        if (status != null && !status.isBlank() && !openOnly) {
            try {
                exact = Claim.ClaimStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new BusinessException("Unknown status: " + status);
            }
        }
        return PageResponse.of(claimRepository.search(customerFilter, exact, openOnly,
                List.of(Claim.ClaimStatus.PENDING, Claim.ClaimStatus.UNDER_REVIEW), risk, query, pageable),
            c -> ClaimResponse.from(c, user.isStaff()));
    }

    @Transactional(readOnly = true)
    public ClaimResponse getClaim(Long id) {
        return ClaimResponse.from(getAccessibleClaim(id), currentUser.get().isStaff());
    }

    @Transactional(readOnly = true)
    public List<ClaimResponse> getClaimsByPolicy(Long policyId) {
        Policy policy = policyService.getEntity(policyId);
        currentUser.checkCanAccessCustomer(policy.getCustomer().getId(), "Policy", policyId);
        boolean staff = currentUser.get().isStaff();
        return claimRepository.findByPolicyId(policyId).stream().map(c -> ClaimResponse.from(c, staff)).toList();
    }

    public ClaimResponse startReview(Long id) {
        Claim claim = getAccessibleClaim(id);
        if (claim.getStatus() != Claim.ClaimStatus.PENDING) {
            throw new BusinessException("Only PENDING claims can be moved to review");
        }
        claim.setStatus(Claim.ClaimStatus.UNDER_REVIEW);
        auditService.record("CLAIM_REVIEW_STARTED", "Claim", id, null);
        return ClaimResponse.from(claim, true);
    }

    public ClaimResponse approveClaim(Long id, String reviewNotes) {
        AuthUser user = currentUser.get();
        Claim claim = getAccessibleClaim(id);
        validateForDecision(claim);
        if (claim.getRiskLevel() == Claim.RiskLevel.HIGH && user.role() != User.Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "High-risk claims need an admin's approval");
        }
        decide(claim, Claim.ClaimStatus.APPROVED, reviewNotes, user);
        auditService.record("CLAIM_APPROVED", "Claim", id, reviewNotes);
        return ClaimResponse.from(claim, true);
    }

    public ClaimResponse rejectClaim(Long id, String reviewNotes) {
        AuthUser user = currentUser.get();
        Claim claim = getAccessibleClaim(id);
        validateForDecision(claim);
        decide(claim, Claim.ClaimStatus.REJECTED, reviewNotes, user);
        auditService.record("CLAIM_REJECTED", "Claim", id, reviewNotes);
        return ClaimResponse.from(claim, true);
    }

    public ClaimResponse recalculateRisk(Long id) {
        Claim claim = getAccessibleClaim(id);
        if (claim.getStatus() == Claim.ClaimStatus.APPROVED || claim.getStatus() == Claim.ClaimStatus.REJECTED) {
            throw new BusinessException("This claim is already decided, so its risk score is frozen");
        }
        claim.setScoringStatus(Claim.ScoringStatus.PENDING);
        auditService.record("RISK_RESCORE_REQUESTED", "Claim", id, null);
        events.publishEvent(new ClaimSubmittedEvent(id));
        return ClaimResponse.from(claim, true);
    }

    /** Re-score every claim that never got a score (e.g. from before the risk engine existed). */
    public int recalculateUnscored() {
        List<Claim> unscored = claimRepository.findByRiskScoreIsNull();
        unscored.forEach(c -> {
            c.setScoringStatus(Claim.ScoringStatus.PENDING);
            events.publishEvent(new ClaimSubmittedEvent(c.getId()));
        });
        auditService.record("RISK_RESCORE_ALL", "Claim", null, unscored.size() + " claims queued");
        return unscored.size();
    }

    /**
     * The claim's history. Customers see what happened, but not who on the
     * staff did it, and not the risk score details.
     */
    @Transactional(readOnly = true)
    public List<TimelineEvent> getTimeline(Long id) {
        getAccessibleClaim(id);
        boolean staff = currentUser.get().isStaff();
        return auditService.forEntity("Claim", id).stream()
            .filter(a -> TIMELINE_LABELS.containsKey(a.getAction()))
            .filter(a -> staff || !a.getAction().equals("DOCUMENT_DOWNLOADED"))
            .map(a -> toTimeline(a, staff))
            .toList();
    }

    /** Loads a claim, applying the ownership check. Used by DocumentService too. */
    @Transactional(readOnly = true)
    public Claim getAccessibleClaim(Long id) {
        Claim claim = claimRepository.findDetailedById(id).orElseThrow(() -> new ResourceNotFoundException("Claim", id));
        currentUser.checkCanAccessCustomer(claim.getPolicy().getCustomer().getId(), "Claim", id);
        return claim;
    }

    private TimelineEvent toTimeline(AuditLog a, boolean staff) {
        String details = a.getDetails();
        if (!staff && a.getAction().startsWith("RISK_")) {
            details = null;
        }
        return new TimelineEvent(a.getAction(), TIMELINE_LABELS.get(a.getAction()),
            staff ? a.getActor() : null, a.getActorRole(), details, a.getCreatedAt());
    }

    private void validateForDecision(Claim claim) {
        if (claim.getStatus() != Claim.ClaimStatus.PENDING && claim.getStatus() != Claim.ClaimStatus.UNDER_REVIEW) {
            throw new BusinessException("Claim is already " + claim.getStatus() + " and cannot be changed");
        }
        if (claim.effectiveScoringStatus() == Claim.ScoringStatus.PENDING) {
            throw new BusinessException("Please wait: the automated risk check is still running");
        }
    }

    private void decide(Claim claim, Claim.ClaimStatus status, String notes, AuthUser user) {
        claim.setStatus(status);
        claim.setReviewNotes(notes.trim());
        claim.setReviewedBy(user.email());
        claim.setReviewedAt(LocalDateTime.now());
    }
}
