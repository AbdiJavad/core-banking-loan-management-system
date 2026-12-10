package com.banksepah.corebanking.dto.repayment;

import com.banksepah.corebanking.domain.LoanRepayment;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record RepaymentResponse(
        UUID id,
        UUID loanId,
        UUID installmentId,
        UUID sourceAccountId,
        BigDecimal amount,
        BigDecimal principalPaid,
        BigDecimal interestPaid,
        BigDecimal penaltyPaid,
        String paymentReference,
        LocalDateTime paidAt,
        String installmentStatus,
        String loanStatus
) {
    public static RepaymentResponse fromEntity(LoanRepayment repayment) {
        return new RepaymentResponse(
                repayment.getId(),
                repayment.getLoan().getId(),
                repayment.getInstallment().getId(),
                repayment.getSourceAccount().getId(),
                repayment.getAmount(),
                repayment.getPrincipalPaid(),
                repayment.getInterestPaid(),
                repayment.getPenaltyPaid(),
                repayment.getPaymentReference(),
                repayment.getPaidAt(),
                repayment.getInstallment().getStatus().name(),
                repayment.getLoan().getStatus().name()
        );
    }
}
