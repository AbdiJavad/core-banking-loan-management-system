package com.banksepah.corebanking.controller;

import com.banksepah.corebanking.dto.risk.CreditProfileRequest;
import com.banksepah.corebanking.dto.risk.CreditProfileResponse;
import com.banksepah.corebanking.dto.risk.CustomerCreditSummaryResponse;
import com.banksepah.corebanking.dto.risk.RiskAssessmentResponse;
import com.banksepah.corebanking.service.CreditRiskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/risk")
@RequiredArgsConstructor
public class CreditRiskController {

    private final CreditRiskService creditRiskService;

    @PostMapping("/profiles")
    public ResponseEntity<CreditProfileResponse> saveCreditProfile(@Valid @RequestBody CreditProfileRequest request) {
        return ResponseEntity.ok(creditRiskService.createOrUpdateProfile(request));
    }

    @GetMapping("/profiles/customer/{customerId}")
    public ResponseEntity<CreditProfileResponse> getCreditProfile(@PathVariable UUID customerId) {
        return ResponseEntity.ok(creditRiskService.getProfileByCustomerId(customerId));
    }

    @PostMapping("/profiles/customer/{customerId}/refresh")
    public ResponseEntity<CreditProfileResponse> refreshCreditProfile(@PathVariable UUID customerId) {
        return ResponseEntity.ok(creditRiskService.syncAndRefreshCreditProfile(customerId));
    }

    @GetMapping("/profiles/customer/{customerId}/summary")
    public ResponseEntity<CustomerCreditSummaryResponse> getCustomerCreditSummary(@PathVariable UUID customerId) {
        return ResponseEntity.ok(creditRiskService.getCustomerCreditSummary(customerId));
    }

    @PostMapping("/assess/loan/{loanId}")
    public ResponseEntity<RiskAssessmentResponse> assessLoan(@PathVariable UUID loanId) {
        return ResponseEntity.ok(creditRiskService.assessLoanRisk(loanId));
    }

    @GetMapping("/assess/loan/{loanId}")
    public ResponseEntity<List<RiskAssessmentResponse>> getLoanAssessments(@PathVariable UUID loanId) {
        return ResponseEntity.ok(creditRiskService.getAssessmentsForLoan(loanId));
    }
}
