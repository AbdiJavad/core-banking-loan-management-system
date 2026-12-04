package com.banksepah.corebanking.dto;

import com.banksepah.corebanking.service.LedgerService;
import lombok.Getter;
import lombok.Setter;
import java.util.List;

@Getter
@Setter
public class TransactionRequest {
    private String referenceNumber;
    private String description;
    private List<LedgerService.LedgerEntryRequest> entries;
}
