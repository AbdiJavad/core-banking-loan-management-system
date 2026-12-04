package com.banksepah.corebanking.dto.ledger;

import java.math.BigDecimal;
import java.util.UUID;

public record LedgerEntryRequest(
    UUID accountId,
    BigDecimal amount,
    String entryType
) {}
