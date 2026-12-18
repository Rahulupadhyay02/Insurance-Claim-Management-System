package com.rahul.insurance.service;

import com.rahul.insurance.dto.PolicyRequest;
import com.rahul.insurance.dto.PolicyResponse;
import com.rahul.insurance.entity.Customer;
import com.rahul.insurance.entity.Policy;
import com.rahul.insurance.exception.BusinessException;
import com.rahul.insurance.exception.ResourceNotFoundException;
import com.rahul.insurance.repository.PolicyRepository;
import com.rahul.insurance.security.AuthUser;
import com.rahul.insurance.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Policies. Admins create them; customers see only their own.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class PolicyService {

    public static final Set<String> POLICY_TYPES = Set.of("HEALTH", "AUTO", "HOME", "LIFE", "TRAVEL");

    private final PolicyRepository policyRepository;
    private final CustomerService customerService;
    private final CurrentUser currentUser;
    private final AuditService auditService;

    public PolicyResponse createPolicy(PolicyRequest request) {
        if (!request.getEndDate().isAfter(request.getStartDate())) {
            throw new BusinessException("End date must be after start date");
        }
        String type = request.getPolicyType().trim().toUpperCase(Locale.ROOT);
        if (!POLICY_TYPES.contains(type)) {
            throw new BusinessException("Policy type must be one of " + POLICY_TYPES);
        }
        String number = request.getPolicyNumber().trim().toUpperCase(Locale.ROOT);
        if (policyRepository.existsByPolicyNumber(number)) {
            throw new BusinessException("Policy number '" + number + "' already exists");
        }

        Customer customer = customerService.getEntity(request.getCustomerId());
        Policy saved = policyRepository.save(Policy.builder()
            .policyNumber(number)
            .policyType(type)
            .coverageAmount(request.getCoverageAmount())
            .premiumAmount(request.getPremiumAmount())
            .startDate(request.getStartDate())
            .endDate(request.getEndDate())
            .status(Policy.PolicyStatus.ACTIVE)
            .customer(customer)
            .build());
        auditService.record("POLICY_CREATED", "Policy", saved.getId(), number + " for customer " + customer.getId());
        return PolicyResponse.from(saved);
    }

    /** Staff get every policy; a customer gets only their own. */
    @Transactional(readOnly = true)
    public List<PolicyResponse> getVisiblePolicies() {
        AuthUser user = currentUser.get();
        List<Policy> policies = user.isStaff()
            ? policyRepository.findAllWithCustomer()
            : policyRepository.findByCustomerId(user.customerId());
        return policies.stream().map(PolicyResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public PolicyResponse getPolicy(Long id) {
        Policy policy = getEntity(id);
        currentUser.checkCanAccessCustomer(policy.getCustomer().getId(), "Policy", id);
        return PolicyResponse.from(policy);
    }

    @Transactional(readOnly = true)
    public List<PolicyResponse> getPoliciesByCustomer(Long customerId) {
        currentUser.checkCanAccessCustomer(customerId, "Customer", customerId);
        customerService.getEntity(customerId);
        return policyRepository.findByCustomerId(customerId).stream().map(PolicyResponse::from).toList();
    }

    public PolicyResponse updateStatus(Long id, Policy.PolicyStatus status) {
        Policy policy = getEntity(id);
        Policy.PolicyStatus old = policy.getStatus();
        policy.setStatus(status);
        auditService.record("POLICY_STATUS_CHANGED", "Policy", id, old + " -> " + status);
        return PolicyResponse.from(policy);
    }

    /** Internal use: the entity without access checks. */
    @Transactional(readOnly = true)
    public Policy getEntity(Long id) {
        return policyRepository.findWithCustomerById(id).orElseThrow(() -> new ResourceNotFoundException("Policy", id));
    }

    /** Every night at 1 am, mark policies past their end date as EXPIRED. */
    @Scheduled(cron = "0 0 1 * * *")
    public void expireOldPolicies() {
        LocalDate today = LocalDate.now();
        policyRepository.findByStatus(Policy.PolicyStatus.ACTIVE).stream()
            .filter(p -> p.getEndDate().isBefore(today))
            .forEach(p -> {
                p.setStatus(Policy.PolicyStatus.EXPIRED);
                auditService.recordSystem("POLICY_EXPIRED", "Policy", p.getId(), p.getPolicyNumber());
            });
    }
}
