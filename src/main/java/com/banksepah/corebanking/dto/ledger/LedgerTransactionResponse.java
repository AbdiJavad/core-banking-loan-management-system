package com.banksepah.corebanking.dto.ledger;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record LedgerTransactionResponse(
    UUID id,
    String referenceNumber,
    String description,
    String status,
    LocalDateTime transactionDate,
    List<LedgerEntryResponse> entries
) {}
