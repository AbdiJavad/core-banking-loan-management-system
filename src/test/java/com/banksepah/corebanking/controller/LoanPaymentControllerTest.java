package com.banksepah.corebanking.controller;

import com.banksepah.corebanking.dto.repayment.RepaymentRequest;
import com.banksepah.corebanking.dto.repayment.RepaymentResponse;
import com.banksepah.corebanking.service.LoanPaymentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LoanPaymentController.class)
class LoanPaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private LoanPaymentService loanPaymentService;

    @Test
    @DisplayName("POST /api/v1/loans/{loanId}/installments/{installmentNumber}/repay - Should process repayment successfully")
    void shouldProcessRepaymentSuccessfully() throws Exception {
        UUID loanId = UUID.randomUUID();
        Integer installmentNumber = 1;
        UUID sourceAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("500.00");

        RepaymentRequest request = new RepaymentRequest(sourceAccountId, amount);

        RepaymentResponse response = new RepaymentResponse(
                UUID.randomUUID(),
                loanId,
                UUID.randomUUID(),
                sourceAccountId,
                amount,
                new BigDecimal("400.00"),
                new BigDecimal("100.00"),
                BigDecimal.ZERO,
                "PAY-REF-123456",
                LocalDateTime.now(),
                "PAID",
                "ACTIVE"
        );

        when(loanPaymentService.payInstallment(eq(loanId), eq(installmentNumber), any(RepaymentRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/loans/{loanId}/installments/{installmentNumber}/repay", loanId, installmentNumber)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(response.id().toString()))
                .andExpect(jsonPath("$.loanId").value(loanId.toString()))
                .andExpect(jsonPath("$.amount").value(500.00))
                .andExpect(jsonPath("$.paymentReference").value("PAY-REF-123456"))
                .andExpect(jsonPath("$.installmentStatus").value("PAID"))
                .andExpect(jsonPath("$.loanStatus").value("ACTIVE"));

        verify(loanPaymentService).payInstallment(eq(loanId), eq(installmentNumber), any(RepaymentRequest.class));
    }

    @Test
    @DisplayName("POST /api/v1/loans/{loanId}/installments/{installmentNumber}/repay - Should return 400 when validation fails")
    void shouldReturnBadRequestWhenRepaymentRequestIsInvalid() throws Exception {
        UUID loanId = UUID.randomUUID();
        Integer installmentNumber = 1;

        // amount is strictly below 0.01 and sourceAccountId is null
        RepaymentRequest invalidRequest = new RepaymentRequest(null, new BigDecimal("0.00"));

        mockMvc.perform(post("/api/v1/loans/{loanId}/installments/{installmentNumber}/repay", loanId, installmentNumber)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/loans/{loanId}/repayments - Should return all repayments for a loan")
    void shouldReturnLoanRepayments() throws Exception {
        UUID loanId = UUID.randomUUID();
        UUID sourceAccountId = UUID.randomUUID();

        RepaymentResponse response = new RepaymentResponse(
                UUID.randomUUID(),
                loanId,
                UUID.randomUUID(),
                sourceAccountId,
                new BigDecimal("350.00"),
                new BigDecimal("300.00"),
                new BigDecimal("50.00"),
                BigDecimal.ZERO,
                "PAY-REF-9999",
                LocalDateTime.now(),
                "PAID",
                "ACTIVE"
        );

        when(loanPaymentService.getLoanRepayments(loanId)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/loans/{loanId}/repayments", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].loanId").value(loanId.toString()))
                .andExpect(jsonPath("$[0].amount").value(350.00))
                .andExpect(jsonPath("$[0].paymentReference").value("PAY-REF-9999"));

        verify(loanPaymentService).getLoanRepayments(loanId);
    }

    @Test
    @DisplayName("GET /api/v1/loans/{loanId}/installments/{installmentNumber}/repayments - Should return installment repayments")
    void shouldReturnInstallmentRepayments() throws Exception {
        UUID loanId = UUID.randomUUID();
        Integer installmentNumber = 2;
        UUID sourceAccountId = UUID.randomUUID();

        RepaymentResponse response = new RepaymentResponse(
                UUID.randomUUID(),
                loanId,
                UUID.randomUUID(),
                sourceAccountId,
                new BigDecimal("250.00"),
                new BigDecimal("200.00"),
                new BigDecimal("50.00"),
                BigDecimal.ZERO,
                "PAY-REF-PARTIAL-1",
                LocalDateTime.now(),
                "PARTIALLY_PAID",
                "ACTIVE"
        );

        when(loanPaymentService.getInstallmentRepayments(loanId, installmentNumber)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/loans/{loanId}/installments/{installmentNumber}/repayments", loanId, installmentNumber))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].loanId").value(loanId.toString()))
                .andExpect(jsonPath("$[0].installmentStatus").value("PARTIALLY_PAID"));

        verify(loanPaymentService).getInstallmentRepayments(loanId, installmentNumber);
    }
}
