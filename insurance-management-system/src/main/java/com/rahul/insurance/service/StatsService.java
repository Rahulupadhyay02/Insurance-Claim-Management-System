package com.rahul.insurance.service;

import com.rahul.insurance.dto.CustomerStatsResponse;
import com.rahul.insurance.dto.StatsResponse;
import com.rahul.insurance.entity.Claim;
import com.rahul.insurance.entity.Policy;
import com.rahul.insurance.repository.ClaimRepository;
import com.rahul.insurance.repository.CustomerRepository;
import com.rahul.insurance.repository.PolicyRepository;
import com.rahul.insurance.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatsService {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yy");

    private final ClaimRepository claimRepository;
    private final PolicyRepository policyRepository;
    private final CustomerRepository customerRepository;
    private final CurrentUser currentUser;

    public StatsResponse staffStats() {
        YearMonth now = YearMonth.now();
        YearMonth first = now.minusMonths(5);

        Map<YearMonth, long[]> counts = new LinkedHashMap<>();
        Map<YearMonth, BigDecimal> amounts = new LinkedHashMap<>();
        for (int i = 0; i < 6; i++) {
            YearMonth m = first.plusMonths(i);
            counts.put(m, new long[2]);
            amounts.put(m, BigDecimal.ZERO);
        }
        for (Object[] row : claimRepository.findSince(first.atDay(1).atStartOfDay())) {
            YearMonth m = YearMonth.from((LocalDateTime) row[0]);
            if (!counts.containsKey(m)) continue;
            counts.get(m)[0]++;
            if (row[2] == Claim.RiskLevel.HIGH) counts.get(m)[1]++;
            amounts.merge(m, (BigDecimal) row[1], BigDecimal::add);
        }
        List<StatsResponse.MonthPoint> monthly = new ArrayList<>();
        counts.forEach((m, c) -> monthly.add(new StatsResponse.MonthPoint(m.format(MONTH), c[0], amounts.get(m), c[1])));

        long scored = claimRepository.countByRiskLevel(Claim.RiskLevel.LOW)
            + claimRepository.countByRiskLevel(Claim.RiskLevel.MEDIUM)
            + claimRepository.countByRiskLevel(Claim.RiskLevel.HIGH);
        long total = claimRepository.count();

        return new StatsResponse(
            total,
            claimRepository.countByStatus(Claim.ClaimStatus.PENDING),
            claimRepository.countByStatus(Claim.ClaimStatus.UNDER_REVIEW),
            claimRepository.countByStatus(Claim.ClaimStatus.APPROVED),
            claimRepository.countByStatus(Claim.ClaimStatus.REJECTED),
            claimRepository.countByRiskLevel(Claim.RiskLevel.HIGH),
            claimRepository.countByRiskLevel(Claim.RiskLevel.MEDIUM),
            claimRepository.countByRiskLevel(Claim.RiskLevel.LOW),
            total - scored,
            claimRepository.sumAllAmounts(),
            claimRepository.sumAmountByStatus(Claim.ClaimStatus.APPROVED),
            customerRepository.count(),
            policyRepository.countByStatus(Policy.PolicyStatus.ACTIVE),
            monthly);
    }

    public CustomerStatsResponse myStats() {
        Long id = currentUser.get().customerId();
        if (id == null) return new CustomerStatsResponse(0, 0, 0, 0, 0, 0);
        return new CustomerStatsResponse(
            policyRepository.countByCustomerId(id),
            policyRepository.countByCustomerIdAndStatus(id, Policy.PolicyStatus.ACTIVE),
            claimRepository.countByPolicyCustomerId(id),
            claimRepository.countByCustomerAndStatus(id, Claim.ClaimStatus.PENDING)
                + claimRepository.countByCustomerAndStatus(id, Claim.ClaimStatus.UNDER_REVIEW),
            claimRepository.countByCustomerAndStatus(id, Claim.ClaimStatus.APPROVED),
            claimRepository.countByCustomerAndStatus(id, Claim.ClaimStatus.REJECTED));
    }
}
