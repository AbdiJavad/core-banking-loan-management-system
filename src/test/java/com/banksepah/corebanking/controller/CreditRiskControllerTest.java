package com.banksepah.corebanking.controller;

import com.banksepah.corebanking.dto.risk.CreditProfileRequest;
import com.banksepah.corebanking.dto.risk.CreditProfileResponse;
import com.banksepah.corebanking.dto.risk.CustomerCreditSummaryResponse;
import com.banksepah.corebanking.dto.risk.RiskAssessmentResponse;
import com.banksepah.corebanking.service.CreditRiskService;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CreditRiskController.class)
class CreditRiskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private CreditRiskService creditRiskService;

    @Test
    @DisplayName("POST /api/v1/risk/profiles - Success should return 200 and profile response")
    void saveCreditProfile_Success() throws Exception {
        UUID customerId = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();

        CreditProfileRequest request = new CreditProfileRequest(
                customerId,
                BigDecimal.valueOf(50000000),
                720,
                BigDecimal.valueOf(5000000),
                false
        );

        CreditProfileResponse response = new CreditProfileResponse(
                profileId,
                customerId,
                BigDecimal.valueOf(50000000),
                720,
                BigDecimal.valueOf(5000000),
                false,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(creditRiskService.createOrUpdateProfile(any(CreditProfileRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/risk/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(profileId.toString()))
                .andExpect(jsonPath("$.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.creditScore").value(720))
                .andExpect(jsonPath("$.hasActiveDefault").value(false));
    }

    @Test
    @DisplayName("POST /api/v1/risk/profiles - Validation Failure with invalid credit score and negative income")
    void saveCreditProfile_ValidationFailure() throws Exception {
        CreditProfileRequest invalidRequest = new CreditProfileRequest(
                null, // Missing customerId
                BigDecimal.valueOf(-1000), // Negative income
                250, // Below min 300
                BigDecimal.valueOf(-500), // Negative existing debts
                false
        );

        mockMvc.perform(post("/api/v1/risk/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/risk/profiles/customer/{customerId} - Should return profile")
    void getCreditProfile_Success() throws Exception {
        UUID customerId = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();

        CreditProfileResponse response = new CreditProfileResponse(
                profileId,
                customerId,
                BigDecimal.valueOf(45000000),
                680,
                BigDecimal.ZERO,
                false,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(creditRiskService.getProfileByCustomerId(customerId)).thenReturn(response);

        mockMvc.perform(get("/api/v1/risk/profiles/customer/{customerId}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(profileId.toString()))
                .andExpect(jsonPath("$.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.creditScore").value(680));
    }

    @Test
    @DisplayName("POST /api/v1/risk/profiles/customer/{customerId}/refresh - Should sync and refresh profile")
    void refreshCreditProfile_Success() throws Exception {
        UUID customerId = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();

        CreditProfileResponse response = new CreditProfileResponse(
                profileId,
                customerId,
                BigDecimal.valueOf(60000000),
                750,
                BigDecimal.valueOf(2000000),
                false,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(creditRiskService.syncAndRefreshCreditProfile(customerId)).thenReturn(response);

        mockMvc.perform(post("/api/v1/risk/profiles/customer/{customerId}/refresh", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(profileId.toString()))
                .andExpect(jsonPath("$.creditScore").value(750));
    }

    @Test
    @DisplayName("GET /api/v1/risk/profiles/customer/{customerId}/summary - Should return credit summary")
    void getCustomerCreditSummary_Success() throws Exception {
        UUID customerId = UUID.randomUUID();

        CustomerCreditSummaryResponse summary = new CustomerCreditSummaryResponse(
                customerId,
                710,
                BigDecimal.valueOf(50000000),
                BigDecimal.valueOf(5000000),
                BigDecimal.valueOf(0.10),
                false,
                2,
                BigDecimal.valueOf(100000000),
                BigDecimal.valueOf(8000000),
                0,
                "LOW_RISK",
                LocalDateTime.now()
        );

        when(creditRiskService.getCustomerCreditSummary(customerId)).thenReturn(summary);

        mockMvc.perform(get("/api/v1/risk/profiles/customer/{customerId}/summary", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.creditScore").value(710))
                .andExpect(jsonPath("$.activeLoansCount").value(2))
                .andExpect(jsonPath("$.creditRiskTier").value("LOW_RISK"));
    }

    @Test
    @DisplayName("POST /api/v1/risk/assess/loan/{loanId} - Should perform risk assessment and return response")
    void assessLoan_Success() throws Exception {
        UUID loanId = UUID.randomUUID();
        UUID assessmentId = UUID.randomUUID();

        RiskAssessmentResponse response = new RiskAssessmentResponse(
                assessmentId,
                loanId,
                730,
                BigDecimal.valueOf(0.25),
                "LOW",
                "AUTOMATIC_APPROVAL",
                "Low risk borrower with stable income",
                LocalDateTime.now()
        );

        when(creditRiskService.assessLoanRisk(loanId)).thenReturn(response);

        mockMvc.perform(post("/api/v1/risk/assess/loan/{loanId}", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(assessmentId.toString()))
                .andExpect(jsonPath("$.loanId").value(loanId.toString()))
                .andExpect(jsonPath("$.calculatedScore").value(730))
                .andExpect(jsonPath("$.riskGrade").value("LOW"))
                .andExpect(jsonPath("$.systemRecommendation").value("AUTOMATIC_APPROVAL"));
    }

    @Test
    @DisplayName("GET /api/v1/risk/assess/loan/{loanId} - Should return list of assessments")
    void getLoanAssessments_Success() throws Exception {
        UUID loanId = UUID.randomUUID();
        UUID assessmentId = UUID.randomUUID();

        RiskAssessmentResponse response = new RiskAssessmentResponse(
                assessmentId,
                loanId,
                650,
                BigDecimal.valueOf(0.35),
                "MEDIUM",
                "MANUAL_REVIEW",
                "Requires senior officer review",
                LocalDateTime.now()
        );

        when(creditRiskService.getAssessmentsForLoan(loanId)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/risk/assess/loan/{loanId}", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(assessmentId.toString()))
                .andExpect(jsonPath("$[0].riskGrade").value("MEDIUM"))
                .andExpect(jsonPath("$[0].systemRecommendation").value("MANUAL_REVIEW"));
    }
}
