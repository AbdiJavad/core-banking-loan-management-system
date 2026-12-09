package com.banksepah.corebanking.dto.ledger;

import java.math.BigDecimal;
import java.util.UUID;

public record LedgerEntryResponse(
    UUID id,
    UUID accountId,
    String accountNumber,
    BigDecimal amount,
    String entryType
) {}
