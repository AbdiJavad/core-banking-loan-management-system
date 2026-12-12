package com.banksepah.corebanking.controller;

import com.banksepah.corebanking.dto.loan.CreateLoanRequest;
import com.banksepah.corebanking.dto.loan.LoanApprovalDecisionRequest;
import com.banksepah.corebanking.dto.loan.LoanApprovalDecisionResponse;
import com.banksepah.corebanking.dto.loan.LoanInstallmentResponse;
import com.banksepah.corebanking.dto.loan.LoanResponse;
import com.banksepah.corebanking.service.LoanService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/loans")
@RequiredArgsConstructor
public class LoanController {

    private final LoanService loanService;

    @PostMapping
    public ResponseEntity<LoanResponse> applyLoan(@Valid @RequestBody CreateLoanRequest request) {
        return ResponseEntity.ok(loanService.applyLoan(request));
    }

    @PatchMapping("/{loanId}/approve")
    public ResponseEntity<LoanResponse> approveLoan(
            @PathVariable UUID loanId,
            @Valid @RequestBody LoanApprovalDecisionRequest request) {
        return ResponseEntity.ok(loanService.approveLoan(loanId, request));
    }

    @PatchMapping("/{loanId}/reject")
    public ResponseEntity<LoanResponse> rejectLoan(
            @PathVariable UUID loanId,
            @Valid @RequestBody LoanApprovalDecisionRequest request) {
        return ResponseEntity.ok(loanService.rejectLoan(loanId, request));
    }

    @GetMapping("/{loanId}/decisions")
    public ResponseEntity<List<LoanApprovalDecisionResponse>> getApprovalDecisions(@PathVariable UUID loanId) {
        return ResponseEntity.ok(loanService.getApprovalDecisions(loanId));
    }

    @PostMapping("/{loanId}/disburse")
    public ResponseEntity<LoanResponse> disburseLoan(@PathVariable UUID loanId) {
        return ResponseEntity.ok(loanService.disburseLoan(loanId));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<LoanResponse>> getCustomerLoans(@PathVariable UUID customerId) {
        return ResponseEntity.ok(loanService.getLoansByCustomer(customerId));
    }

    @GetMapping("/{loanId}/installments")
    public ResponseEntity<List<LoanInstallmentResponse>> getLoanInstallments(@PathVariable UUID loanId) {
        return ResponseEntity.ok(loanService.getInstallments(loanId));
    }
}
