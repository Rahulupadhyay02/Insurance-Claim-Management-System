package com.rahul.insurance.controller;

import com.rahul.insurance.dto.PolicyRequest;
import com.rahul.insurance.dto.PolicyResponse;
import com.rahul.insurance.entity.Policy;
import com.rahul.insurance.service.PolicyService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/policies")
@RequiredArgsConstructor
@Tag(name = "Policies")
public class PolicyController {

    private final PolicyService policyService;

    public record StatusRequest(@NotNull Policy.PolicyStatus status) {}

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PolicyResponse> createPolicy(@Valid @RequestBody PolicyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(policyService.createPolicy(request));
    }

    /** Staff see all policies; customers see only their own. */
    @GetMapping
    public List<PolicyResponse> getPolicies() {
        return policyService.getVisiblePolicies();
    }

    @GetMapping("/{id}")
    public PolicyResponse getPolicy(@PathVariable Long id) {
        return policyService.getPolicy(id);
    }

    @GetMapping("/customer/{customerId}")
    public List<PolicyResponse> getPoliciesByCustomer(@PathVariable Long customerId) {
        return policyService.getPoliciesByCustomer(customerId);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public PolicyResponse updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        return policyService.updateStatus(id, request.status());
    }
}
