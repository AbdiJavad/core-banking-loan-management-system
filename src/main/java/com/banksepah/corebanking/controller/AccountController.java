package com.banksepah.corebanking.controller;

import com.banksepah.corebanking.domain.Account;
import com.banksepah.corebanking.domain.Customer;
import com.banksepah.corebanking.dto.account.AccountResponse;
import com.banksepah.corebanking.repository.AccountRepository;
import com.banksepah.corebanking.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(@RequestParam UUID customerId,
                                                         @RequestParam String accountNumber,
                                                         @RequestParam String accountType,
                                                         @RequestParam String currency) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found"));

        Account account = Account.builder()
                .customer(customer)
                .accountNumber(accountNumber)
                .accountType(Account.AccountType.valueOf(accountType))
                .currency(currency)
                .balance(BigDecimal.ZERO)
                .status(Account.AccountStatus.ACTIVE)
                .build();

        Account savedAccount = accountRepository.save(account);
        return ResponseEntity.ok(toResponse(savedAccount));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<AccountResponse>> getAccountsByCustomer(@PathVariable UUID customerId) {
        List<AccountResponse> responses = accountRepository.findByCustomerId(customerId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    private AccountResponse toResponse(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getAccountNumber(),
                account.getAccountType() != null ? account.getAccountType().name() : null,
                account.getBalance(),
                account.getCustomer() != null ? account.getCustomer().getId() : null,
                account.getStatus() != null ? account.getStatus().name() : null
        );
    }
}
