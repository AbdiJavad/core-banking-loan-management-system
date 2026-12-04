package com.banksepah.corebanking.dto.account;

import java.math.BigDecimal;
import java.util.UUID;

public record AccountResponse(
    UUID id,
    String accountNumber,
    String accountType,
    BigDecimal balance,
    UUID customerId,
    String status
) {}
