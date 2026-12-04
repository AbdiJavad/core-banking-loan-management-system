package com.banksepah.corebanking.dto.ledger;

import java.util.List;

public record LedgerTransactionRequest(
    String referenceNumber,
    String description,
    List<LedgerEntryRequest> entries
) {}
