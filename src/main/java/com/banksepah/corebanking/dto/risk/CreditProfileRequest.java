package com.banksepah.corebanking.dto.risk;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public record CreditProfileRequest(
        @NotNull(message = "Customer ID is required")
        UUID customerId,

        @NotNull(message = "Monthly income is required")
        @DecimalMin(value = "0.00", message = "Monthly income cannot be negative")
        BigDecimal monthlyIncome,

        @NotNull(message = "Credit score is required")
        @Min(value = 300, message = "Credit score must be at least 300")
        @Max(value = 850, message = "Credit score cannot exceed 850")
        Integer creditScore,

        @DecimalMin(value = "0.00", message = "Existing debt obligations cannot be negative")
        BigDecimal existingDebtObligations,

        Boolean hasActiveDefault
) {}
