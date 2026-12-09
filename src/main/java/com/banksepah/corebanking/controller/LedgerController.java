package com.banksepah.corebanking.controller;

import com.banksepah.corebanking.dto.TransactionRequest;
import com.banksepah.corebanking.dto.ledger.LedgerTransactionResponse;
import com.banksepah.corebanking.service.LedgerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ledger")
@RequiredArgsConstructor
public class LedgerController {

    private final LedgerService ledgerService;

    @PostMapping("/transactions")
    public ResponseEntity<LedgerTransactionResponse> postTransaction(@RequestBody TransactionRequest request) {
        LedgerTransactionResponse response = ledgerService.postTransaction(
                request.getReferenceNumber(),
                request.getDescription(),
                request.getEntries()
        );
        return ResponseEntity.ok(response);
    }
}
