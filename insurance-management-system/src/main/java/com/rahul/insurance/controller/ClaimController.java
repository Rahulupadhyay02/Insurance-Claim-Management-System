package com.rahul.insurance.controller;

import com.rahul.insurance.dto.*;
import com.rahul.insurance.entity.Claim;
import com.rahul.insurance.service.ClaimService;
import com.rahul.insurance.service.DocumentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/claims")
@RequiredArgsConstructor
@Tag(name = "Claims", description = "File, review and decide claims")
public class ClaimController {

    private final ClaimService claimService;
    private final DocumentService documentService;

    /** Customers file on their own policies; admins may file on behalf of a customer. */
    @PostMapping
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public ResponseEntity<ClaimResponse> submitClaim(@Valid @RequestBody ClaimRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(claimService.submitClaim(request));
    }

    /** Paged and filtered. status can be a claim status or OPEN. Customers only get their own claims. */
    @GetMapping
    public PageResponse<ClaimResponse> search(
        @RequestParam(required = false) String status,
        @RequestParam(required = false) Claim.RiskLevel risk,
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "createdAt") String sort,
        @RequestParam(defaultValue = "desc") String direction) {
        return claimService.search(status, risk, q, page, size, sort, direction);
    }

    @GetMapping("/{id}")
    public ClaimResponse getClaim(@PathVariable Long id) {
        return claimService.getClaim(id);
    }

    @GetMapping("/{id}/timeline")
    public List<TimelineEvent> timeline(@PathVariable Long id) {
        return claimService.getTimeline(id);
    }

    @GetMapping("/policy/{policyId}")
    public List<ClaimResponse> getClaimsByPolicy(@PathVariable Long policyId) {
        return claimService.getClaimsByPolicy(policyId);
    }

    @PutMapping("/{id}/start-review")
    @PreAuthorize("hasAnyRole('ADJUSTER','ADMIN')")
    public ClaimResponse startReview(@PathVariable Long id) {
        return claimService.startReview(id);
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADJUSTER','ADMIN')")
    public ClaimResponse approve(@PathVariable Long id, @Valid @RequestBody ReviewRequest request) {
        return claimService.approveClaim(id, request.reviewNotes());
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADJUSTER','ADMIN')")
    public ClaimResponse reject(@PathVariable Long id, @Valid @RequestBody ReviewRequest request) {
        return claimService.rejectClaim(id, request.reviewNotes());
    }

    @PostMapping("/{id}/recalculate-risk")
    @PreAuthorize("hasAnyRole('ADJUSTER','ADMIN')")
    public ClaimResponse recalculateRisk(@PathVariable Long id) {
        return claimService.recalculateRisk(id);
    }

    @PostMapping("/recalculate-all")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Integer> recalculateAll() {
        return Map.of("queued", claimService.recalculateUnscored());
    }

    // ── Documents ──────────────────────────────────────────────────────────

    @PostMapping(value = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentResponse> upload(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(documentService.upload(id, file));
    }

    @GetMapping("/{id}/documents")
    public List<DocumentResponse> documents(@PathVariable Long id) {
        return documentService.list(id);
    }

    /** Always sent as a download (attachment), never rendered inline by the browser. */
    @GetMapping("/documents/{documentId}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long documentId) {
        DocumentService.Download d = documentService.download(documentId);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(d.contentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(d.fileName()).build().toString())
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(d.data());
    }
}
