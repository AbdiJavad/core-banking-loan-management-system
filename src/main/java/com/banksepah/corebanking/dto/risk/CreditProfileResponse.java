package com.banksepah.corebanking.dto.risk;

import com.banksepah.corebanking.domain.CustomerCreditProfile;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record CreditProfileResponse(
        UUID id,
        UUID customerId,
        BigDecimal monthlyIncome,
        Integer creditScore,
        BigDecimal existingDebtObligations,
        Boolean hasActiveDefault,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static CreditProfileResponse fromEntity(CustomerCreditProfile entity) {
        return new CreditProfileResponse(
                entity.getId(),
                entity.getCustomer().getId(),
                entity.getMonthlyIncome(),
                entity.getCreditScore(),
                entity.getExistingDebtObligations(),
                entity.getHasActiveDefault(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
