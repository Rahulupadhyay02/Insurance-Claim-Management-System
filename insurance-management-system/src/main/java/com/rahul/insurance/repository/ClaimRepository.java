package com.rahul.insurance.repository;

import com.rahul.insurance.entity.Claim;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ClaimRepository extends JpaRepository<Claim, Long> {

    @EntityGraph(attributePaths = {"policy", "policy.customer"})
    @Query("SELECT c FROM Claim c WHERE c.id = :id")
    Optional<Claim> findDetailedById(@Param("id") Long id);

    /**
     * One query for the claims list with optional filters and paging.
     * customerId is set for customers, so they only ever get their own claims.
     */
    @EntityGraph(attributePaths = {"policy", "policy.customer"})
    @Query(value = """
        SELECT c FROM Claim c JOIN c.policy p JOIN p.customer cu
        WHERE (:customerId IS NULL OR cu.id = :customerId)
          AND (:status IS NULL OR c.status = :status)
          AND (:openOnly = false OR c.status IN :openStatuses)
          AND (:risk IS NULL OR c.riskLevel = :risk)
          AND (:q IS NULL
               OR LOWER(c.description) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(p.policyNumber) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(CONCAT(cu.firstName, ' ', cu.lastName)) LIKE LOWER(CONCAT('%', :q, '%')))
        """,
        countQuery = """
        SELECT COUNT(c) FROM Claim c JOIN c.policy p JOIN p.customer cu
        WHERE (:customerId IS NULL OR cu.id = :customerId)
          AND (:status IS NULL OR c.status = :status)
          AND (:openOnly = false OR c.status IN :openStatuses)
          AND (:risk IS NULL OR c.riskLevel = :risk)
          AND (:q IS NULL
               OR LOWER(c.description) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(p.policyNumber) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(CONCAT(cu.firstName, ' ', cu.lastName)) LIKE LOWER(CONCAT('%', :q, '%')))
        """)
    Page<Claim> search(@Param("customerId") Long customerId,
                       @Param("status") Claim.ClaimStatus status,
                       @Param("openOnly") boolean openOnly,
                       @Param("openStatuses") java.util.Collection<Claim.ClaimStatus> openStatuses,
                       @Param("risk") Claim.RiskLevel risk,
                       @Param("q") String q,
                       Pageable pageable);

    @EntityGraph(attributePaths = {"policy"})
    List<Claim> findByPolicyId(Long policyId);

    /** Used by the anomaly engine to read a customer's claim history. */
    List<Claim> findByPolicyCustomerId(Long customerId);

    List<Claim> findByRiskScoreIsNull();

    long countByStatus(Claim.ClaimStatus status);

    long countByRiskLevel(Claim.RiskLevel riskLevel);

    @Query("SELECT COUNT(c) FROM Claim c WHERE c.policy.customer.id = :customerId AND c.status = :status")
    long countByCustomerAndStatus(@Param("customerId") Long customerId, @Param("status") Claim.ClaimStatus status);

    long countByPolicyCustomerId(Long customerId);

    @Query("SELECT COALESCE(SUM(c.claimAmount), 0) FROM Claim c WHERE c.status = :status")
    BigDecimal sumAmountByStatus(@Param("status") Claim.ClaimStatus status);

    @Query("SELECT COALESCE(SUM(c.claimAmount), 0) FROM Claim c")
    BigDecimal sumAllAmounts();

    /** Demo data only: spread claims over past months so the charts have a shape. */
    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE Claim c SET c.createdAt = :when, c.updatedAt = :when WHERE c.id = :id")
    void backdate(@Param("id") Long id, @Param("when") LocalDateTime when);

    @Query("SELECT c.createdAt, c.claimAmount, c.riskLevel FROM Claim c WHERE c.createdAt >= :since")
    List<Object[]> findSince(@Param("since") LocalDateTime since);
}
