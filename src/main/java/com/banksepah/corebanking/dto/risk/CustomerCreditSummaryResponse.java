package com.banksepah.corebanking.dto.risk;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record CustomerCreditSummaryResponse(
        UUID customerId,
        Integer creditScore,
        BigDecimal monthlyIncome,
        BigDecimal existingDebtObligations,
        BigDecimal debtToIncomeRatio,
        Boolean hasActiveDefault,
        int activeLoansCount,
        BigDecimal totalOutstandingBalance,
        BigDecimal totalMonthlyInstallmentObligations,
        long overdueInstallmentsCount,
        String creditRiskTier,
        LocalDateTime lastEvaluatedAt
) {}
