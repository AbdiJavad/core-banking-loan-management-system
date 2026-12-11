package com.banksepah.corebanking.dto.risk;

import com.banksepah.corebanking.domain.Loan.LoanStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DefaultPredictionResponse(
        UUID loanId,
        LoanStatus loanStatus,
        LocalDate asOfDate,
        RiskLevel riskLevel,
        long maxDaysPastDue,
        BigDecimal overdueAmount,
        int overdueInstallmentCount,
        List<OverdueInstallment> overdueInstallments
) {
    public enum RiskLevel {
        NOT_ASSESSED,
        CURRENT,
        WATCHLIST,
        SUBSTANDARD,
        DEFAULTED
    }

    public record OverdueInstallment(
            int installmentNumber,
            LocalDate dueDate,
            long daysPastDue,
            BigDecimal overdueAmount
    ) {}
}
