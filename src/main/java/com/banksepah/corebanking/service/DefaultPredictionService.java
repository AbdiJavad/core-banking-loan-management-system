package com.banksepah.corebanking.service;

import com.banksepah.corebanking.domain.Loan;
import com.banksepah.corebanking.domain.Loan.LoanStatus;
import com.banksepah.corebanking.domain.LoanInstallment;
import com.banksepah.corebanking.dto.risk.DefaultPredictionResponse;
import com.banksepah.corebanking.dto.risk.DefaultPredictionResponse.OverdueInstallment;
import com.banksepah.corebanking.dto.risk.DefaultPredictionResponse.RiskLevel;
import com.banksepah.corebanking.repository.LoanInstallmentRepository;
import com.banksepah.corebanking.repository.LoanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DefaultPredictionService {

    private static final long WATCHLIST_MAX_DPD = 30;
    private static final long SUBSTANDARD_MAX_DPD = 90;

    private final LoanRepository loanRepository;
    private final LoanInstallmentRepository installmentRepository;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DefaultPredictionResponse getPrediction(UUID loanId) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> loanNotFound(loanId));
        return assess(loan, false);
    }

    @Transactional
    public DefaultPredictionResponse applyPrediction(UUID loanId) {
        Loan loan = loanRepository.findByIdForUpdate(loanId)
                .orElseThrow(() -> loanNotFound(loanId));
        return assess(loan, true);
    }

    private DefaultPredictionResponse assess(Loan loan, boolean applyDefault) {
        LocalDate asOfDate = LocalDate.now();
        if (loan.getStatus() != LoanStatus.ACTIVE && loan.getStatus() != LoanStatus.DEFAULTED) {
            return notAssessed(loan, asOfDate);
        }

        List<LoanInstallment> installments = installmentRepository
                .findByLoanIdOrderByInstallmentNumberAsc(loan.getId());
        if (installments.isEmpty()) {
            return notAssessed(loan, asOfDate);
        }

        List<OverdueInstallment> overdue = new ArrayList<>();
        long maxDpd = 0;
        BigDecimal overdueAmount = BigDecimal.ZERO.setScale(2);
        for (LoanInstallment installment : installments) {
            if (!installment.getDueDate().isBefore(asOfDate)) {
                continue;
            }

            BigDecimal outstanding = installment.getTotalAmount()
                    .add(installment.getPenaltyAmount())
                    .subtract(installment.getPaidAmount());
            if (outstanding.signum() <= 0) {
                continue;
            }

            long dpd = ChronoUnit.DAYS.between(installment.getDueDate(), asOfDate);
            maxDpd = Math.max(maxDpd, dpd);
            overdueAmount = overdueAmount.add(outstanding);
            overdue.add(new OverdueInstallment(
                    installment.getInstallmentNumber(), installment.getDueDate(), dpd, outstanding));
        }

        RiskLevel riskLevel = classify(maxDpd);
        if (applyDefault && loan.getStatus() == LoanStatus.ACTIVE && riskLevel == RiskLevel.DEFAULTED) {
            loan.setStatus(LoanStatus.DEFAULTED);
        }

        return new DefaultPredictionResponse(loan.getId(), loan.getStatus(), asOfDate,
                riskLevel, maxDpd, overdueAmount, overdue.size(), List.copyOf(overdue));
    }

    private static RiskLevel classify(long dpd) {
        if (dpd == 0) {
            return RiskLevel.CURRENT;
        }
        if (dpd <= WATCHLIST_MAX_DPD) {
            return RiskLevel.WATCHLIST;
        }
        if (dpd <= SUBSTANDARD_MAX_DPD) {
            return RiskLevel.SUBSTANDARD;
        }
        return RiskLevel.DEFAULTED;
    }

    private static DefaultPredictionResponse notAssessed(Loan loan, LocalDate asOfDate) {
        return new DefaultPredictionResponse(loan.getId(), loan.getStatus(), asOfDate,
                RiskLevel.NOT_ASSESSED, 0, BigDecimal.ZERO.setScale(2), 0, List.of());
    }

    private static ResponseStatusException loanNotFound(UUID loanId) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan not found: " + loanId);
    }
}
