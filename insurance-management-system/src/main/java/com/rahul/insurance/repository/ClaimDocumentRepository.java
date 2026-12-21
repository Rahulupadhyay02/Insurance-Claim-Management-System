package com.rahul.insurance.repository;

import com.rahul.insurance.entity.ClaimDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ClaimDocumentRepository extends JpaRepository<ClaimDocument, Long> {

    /** Metadata only: the file bytes are not loaded for a list. */
    @Query("""
        SELECT new com.rahul.insurance.dto.DocumentResponse(d.id, d.fileName, d.contentType, d.sizeBytes, d.sha256, d.uploadedBy, d.uploadedAt)
        FROM ClaimDocument d WHERE d.claim.id = :claimId ORDER BY d.uploadedAt ASC
        """)
    List<com.rahul.insurance.dto.DocumentResponse> listForClaim(@Param("claimId") Long claimId);

    long countByClaimId(Long claimId);

    boolean existsByClaimIdAndSha256(Long claimId, String sha256);
}
