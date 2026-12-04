package com.banksepah.corebanking.dto.loan;

import com.banksepah.corebanking.domain.Loan;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record LoanResponse(
        UUID id,
        UUID customerId,
        UUID accountId,
        BigDecimal principalAmount,
        BigDecimal interestRate,
        Integer termMonths,
        String status,
        LocalDateTime createdAt
) {
    public static LoanResponse fromEntity(Loan entity) {
        return new LoanResponse(
                entity.getId(),
                entity.getCustomer().getId(),
                entity.getAccount().getId(),
                entity.getPrincipalAmount(),
                entity.getInterestRate(),
                entity.getTermMonths(),
                entity.getStatus().name(),
                entity.getCreatedAt()
        );
    }
}
