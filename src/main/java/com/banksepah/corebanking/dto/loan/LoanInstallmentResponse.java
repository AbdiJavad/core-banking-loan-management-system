package com.banksepah.corebanking.dto.loan;

import com.banksepah.corebanking.domain.LoanInstallment;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record LoanInstallmentResponse(
        UUID id,
        Integer installmentNumber,
        LocalDate dueDate,
        BigDecimal principalAmount,
        BigDecimal interestAmount,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        String status,
        LocalDateTime paidAt
) {
    public static LoanInstallmentResponse fromEntity(LoanInstallment entity) {
        return new LoanInstallmentResponse(
                entity.getId(),
                entity.getInstallmentNumber(),
                entity.getDueDate(),
                entity.getPrincipalAmount(),
                entity.getInterestAmount(),
                entity.getTotalAmount(),
                entity.getPaidAmount(),
                entity.getStatus().name(),
                entity.getPaidAt()
        );
    }
}
