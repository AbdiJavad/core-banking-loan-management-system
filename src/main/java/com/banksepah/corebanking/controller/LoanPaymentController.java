package com.banksepah.corebanking.controller;

import com.banksepah.corebanking.dto.repayment.RepaymentRequest;
import com.banksepah.corebanking.dto.repayment.RepaymentResponse;
import com.banksepah.corebanking.service.LoanPaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/loans")
@RequiredArgsConstructor
public class LoanPaymentController {

    private final LoanPaymentService loanPaymentService;

    @PostMapping("/{loanId}/installments/{installmentNumber}/repay")
    public ResponseEntity<RepaymentResponse> payInstallment(
            @PathVariable UUID loanId,
            @PathVariable Integer installmentNumber,
            @Valid @RequestBody RepaymentRequest request) {
        RepaymentResponse response = loanPaymentService.payInstallment(loanId, installmentNumber, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{loanId}/repayments")
    public ResponseEntity<List<RepaymentResponse>> getLoanRepayments(@PathVariable UUID loanId) {
        List<RepaymentResponse> responses = loanPaymentService.getLoanRepayments(loanId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{loanId}/installments/{installmentNumber}/repayments")
    public ResponseEntity<List<RepaymentResponse>> getInstallmentRepayments(
            @PathVariable UUID loanId,
            @PathVariable Integer installmentNumber) {
        List<RepaymentResponse> responses = loanPaymentService.getInstallmentRepayments(loanId, installmentNumber);
        return ResponseEntity.ok(responses);
    }
}
