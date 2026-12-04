package com.banksepah.corebanking.dto.loan;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public record CreateLoanRequest(
        @NotNull(message = "Customer ID is required")
        UUID customerId,

        @NotNull(message = "Account ID is required")
        UUID accountId,

        @NotNull(message = "Principal amount is required")
        @DecimalMin(value = "0.01", message = "Principal amount must be greater than zero")
        BigDecimal principalAmount,

        @NotNull(message = "Interest rate is required")
        @DecimalMin(value = "0.00", message = "Interest rate cannot be negative")
        BigDecimal interestRate,

        @NotNull(message = "Term in months is required")
        @Min(value = 1, message = "Term must be at least 1 month")
        Integer termMonths
) {}
