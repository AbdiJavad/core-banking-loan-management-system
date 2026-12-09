package com.banksepah.corebanking.service;

import com.banksepah.corebanking.domain.Account;
import com.banksepah.corebanking.domain.LedgerEntry;
import com.banksepah.corebanking.domain.LedgerTransaction;
import com.banksepah.corebanking.dto.ledger.LedgerEntryResponse;
import com.banksepah.corebanking.dto.ledger.LedgerTransactionResponse;
import com.banksepah.corebanking.repository.AccountRepository;
import com.banksepah.corebanking.repository.LedgerTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LedgerService {

    private final LedgerTransactionRepository transactionRepository;
    private final AccountRepository accountRepository;

    @Transactional
    public LedgerTransactionResponse postTransaction(String referenceNumber, String description, List<LedgerEntryRequest> entryRequests) {
        if (entryRequests == null || entryRequests.isEmpty()) {
            throw new IllegalArgumentException("Transaction must contain at least one ledger entry.");
        }

        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;

        for (LedgerEntryRequest req : entryRequests) {
            if (req.amount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Entry amount must be greater than zero.");
            }
            if ("DEBIT".equalsIgnoreCase(req.entryType())) {
                totalDebit = totalDebit.add(req.amount());
            } else if ("CREDIT".equalsIgnoreCase(req.entryType())) {
                totalCredit = totalCredit.add(req.amount());
            } else {
                throw new IllegalArgumentException("Invalid entry type. Must be DEBIT or CREDIT.");
            }
        }

        if (totalDebit.compareTo(totalCredit) != 0) {
            throw new IllegalStateException(
                String.format("Unbalanced ledger transaction! Total Debit [%s] does not match Total Credit [%s]", totalDebit, totalCredit)
            );
        }

        LedgerTransaction transaction = LedgerTransaction.builder()
                .referenceNumber(referenceNumber)
                .description(description)
                .status("POSTED")
                .transactionDate(LocalDateTime.now())
                .entries(new java.util.ArrayList<>())
                .build();

        for (LedgerEntryRequest req : entryRequests) {
            Account account = accountRepository.findById(req.accountId())
                    .orElseThrow(() -> new IllegalArgumentException("Account not found with ID: " + req.accountId()));

            if ("DEBIT".equalsIgnoreCase(req.entryType())) {
                account.setBalance(account.getBalance().subtract(req.amount()));
            } else {
                account.setBalance(account.getBalance().add(req.amount()));
            }
            accountRepository.save(account);

            LedgerEntry entry = LedgerEntry.builder()
                    .ledgerTransaction(transaction)
                    .account(account)
                    .amount(req.amount())
                    .type(req.entryType().toUpperCase())
                    .build();

            transaction.getEntries().add(entry);
        }

        LedgerTransaction savedTransaction = transactionRepository.save(transaction);
        return mapToResponse(savedTransaction);
    }

    private LedgerTransactionResponse mapToResponse(LedgerTransaction tx) {
        List<LedgerEntryResponse> entryResponses = tx.getEntries().stream()
                .map(entry -> new LedgerEntryResponse(
                        entry.getId(),
                        entry.getAccount().getId(),
                        entry.getAccount().getAccountNumber(),
                        entry.getAmount(),
                        entry.getType()
                ))
                .collect(Collectors.toList());

        return new LedgerTransactionResponse(
                tx.getId(),
                tx.getReferenceNumber(),
                tx.getDescription(),
                tx.getStatus(),
                tx.getTransactionDate(),
                entryResponses
        );
    }

    public record LedgerEntryRequest(
            UUID accountId,
            BigDecimal amount,
            String entryType
    ) {}
}
