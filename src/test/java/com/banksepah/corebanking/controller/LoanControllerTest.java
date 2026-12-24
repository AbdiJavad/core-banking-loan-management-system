package com.banksepah.corebanking.controller;

import com.banksepah.corebanking.domain.LoanApprovalDecision.DecisionAction;
import com.banksepah.corebanking.domain.LoanApprovalDecision.DecisionRole;
import com.banksepah.corebanking.dto.loan.*;
import com.banksepah.corebanking.service.LoanService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(LoanController.class)
class LoanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private LoanService loanService;

    @Test
    @DisplayName("POST /api/v1/loans - Success should return 200 OK with LoanResponse")
    void applyLoan_success() throws Exception {
        UUID customerId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        UUID loanId = UUID.randomUUID();

        CreateLoanRequest request = new CreateLoanRequest(
                customerId,
                accountId,
                new BigDecimal("50000000.00"),
                new BigDecimal("18.00"),
                12
        );

        LoanResponse expectedResponse = new LoanResponse(
                loanId,
                customerId,
                accountId,
                new BigDecimal("50000000.00"),
                new BigDecimal("18.00"),
                12,
                "SUBMITTED",
                LocalDateTime.now()
        );

        when(loanService.applyLoan(any(CreateLoanRequest.class))).thenReturn(expectedResponse);

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId.toString()))
                .andExpect(jsonPath("$.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.principalAmount").value(50000000.00))
                .andExpect(jsonPath("$.interestRate").value(18.00))
                .andExpect(jsonPath("$.termMonths").value(12))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        verify(loanService).applyLoan(any(CreateLoanRequest.class));
    }

    @Test
    @DisplayName("POST /api/v1/loans - Validation failure (null and negative values) should return 400 Bad Request")
    void applyLoan_validationFailure() throws Exception {
        CreateLoanRequest invalidRequest = new CreateLoanRequest(
                null,
                null,
                new BigDecimal("-1000.00"),
                new BigDecimal("-5.00"),
                0
        );

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PATCH /api/v1/loans/{loanId}/approve - Success should return 200 OK")
    void approveLoan_success() throws Exception {
        UUID loanId = UUID.randomUUID();
        LoanApprovalDecisionRequest request = new LoanApprovalDecisionRequest(
                "officer_javad",
                DecisionRole.LOAN_OFFICER,
                "Approved after credit score check"
        );

        LoanResponse expectedResponse = new LoanResponse(
                loanId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("50000000.00"),
                new BigDecimal("18.00"),
                12,
                "APPROVED",
                LocalDateTime.now()
        );

        when(loanService.approveLoan(eq(loanId), any(LoanApprovalDecisionRequest.class)))
                .thenReturn(expectedResponse);

        mockMvc.perform(patch("/api/v1/loans/{loanId}/approve", loanId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId.toString()))
                .andExpect(jsonPath("$.status").value("APPROVED"));

        verify(loanService).approveLoan(eq(loanId), any(LoanApprovalDecisionRequest.class));
    }

    @Test
    @DisplayName("PATCH /api/v1/loans/{loanId}/approve - Validation failure (blank decidedBy and null role) should return 400")
    void approveLoan_validationFailure() throws Exception {
        UUID loanId = UUID.randomUUID();
        LoanApprovalDecisionRequest invalidRequest = new LoanApprovalDecisionRequest("", null, "Some notes");

        mockMvc.perform(patch("/api/v1/loans/{loanId}/approve", loanId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PATCH /api/v1/loans/{loanId}/reject - Success should return 200 OK")
    void rejectLoan_success() throws Exception {
        UUID loanId = UUID.randomUUID();
        LoanApprovalDecisionRequest request = new LoanApprovalDecisionRequest(
                "risk_analyst",
                DecisionRole.CREDIT_COMMITTEE,
                "Rejected due to high DSR"
        );

        LoanResponse expectedResponse = new LoanResponse(
                loanId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("50000000.00"),
                new BigDecimal("18.00"),
                12,
                "REJECTED",
                LocalDateTime.now()
        );

        when(loanService.rejectLoan(eq(loanId), any(LoanApprovalDecisionRequest.class)))
                .thenReturn(expectedResponse);

        mockMvc.perform(patch("/api/v1/loans/{loanId}/reject", loanId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId.toString()))
                .andExpect(jsonPath("$.status").value("REJECTED"));

        verify(loanService).rejectLoan(eq(loanId), any(LoanApprovalDecisionRequest.class));
    }

    @Test
    @DisplayName("GET /api/v1/loans/{loanId}/decisions - Success should return decision list")
    void getApprovalDecisions_success() throws Exception {
        UUID loanId = UUID.randomUUID();
        LoanApprovalDecisionResponse decision1 = new LoanApprovalDecisionResponse(
                UUID.randomUUID(),
                loanId,
                DecisionAction.APPROVE,
                DecisionRole.LOAN_OFFICER,
                "officer_1",
                "Stage 1 approved",
                LocalDateTime.now()
        );

        when(loanService.getApprovalDecisions(loanId)).thenReturn(List.of(decision1));

        mockMvc.perform(get("/api/v1/loans/{loanId}/decisions", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].loanId").value(loanId.toString()))
                .andExpect(jsonPath("$[0].action").value("APPROVE"))
                .andExpect(jsonPath("$[0].role").value("LOAN_OFFICER"))
                .andExpect(jsonPath("$[0].decidedBy").value("officer_1"));

        verify(loanService).getApprovalDecisions(loanId);
    }

    @Test
    @DisplayName("POST /api/v1/loans/{loanId}/disburse - Success should return 200 OK with ACTIVE status")
    void disburseLoan_success() throws Exception {
        UUID loanId = UUID.randomUUID();
        LoanResponse expectedResponse = new LoanResponse(
                loanId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("50000000.00"),
                new BigDecimal("18.00"),
                12,
                "ACTIVE",
                LocalDateTime.now()
        );

        when(loanService.disburseLoan(loanId)).thenReturn(expectedResponse);

        mockMvc.perform(post("/api/v1/loans/{loanId}/disburse", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        verify(loanService).disburseLoan(loanId);
    }

    @Test
    @DisplayName("GET /api/v1/loans/customer/{customerId} - Success should return customer loans")
    void getCustomerLoans_success() throws Exception {
        UUID customerId = UUID.randomUUID();
        LoanResponse loan1 = new LoanResponse(
                UUID.randomUUID(),
                customerId,
                UUID.randomUUID(),
                new BigDecimal("20000000.00"),
                new BigDecimal("15.00"),
                6,
                "ACTIVE",
                LocalDateTime.now()
        );

        when(loanService.getLoansByCustomer(customerId)).thenReturn(List.of(loan1));

        mockMvc.perform(get("/api/v1/loans/customer/{customerId}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].customerId").value(customerId.toString()))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));

        verify(loanService).getLoansByCustomer(customerId);
    }

    @Test
    @DisplayName("GET /api/v1/loans/{loanId}/installments - Success should return installments list")
    void getLoanInstallments_success() throws Exception {
        UUID loanId = UUID.randomUUID();
        LoanInstallmentResponse inst1 = new LoanInstallmentResponse(
                UUID.randomUUID(),
                1,
                LocalDate.of(2026, 1, 15),
                new BigDecimal("4000000.00"),
                new BigDecimal("500000.00"),
                new BigDecimal("4500000.00"),
                BigDecimal.ZERO,
                "PENDING",
                null
        );

        when(loanService.getInstallments(loanId)).thenReturn(List.of(inst1));

        mockMvc.perform(get("/api/v1/loans/{loanId}/installments", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].installmentNumber").value(1))
                .andExpect(jsonPath("$[0].totalAmount").value(4500000.00))
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        verify(loanService).getInstallments(loanId);
    }
}
