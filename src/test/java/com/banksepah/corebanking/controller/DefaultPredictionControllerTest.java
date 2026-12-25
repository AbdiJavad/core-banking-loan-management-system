package com.banksepah.corebanking.controller;

import com.banksepah.corebanking.domain.Loan.LoanStatus;
import com.banksepah.corebanking.dto.risk.DefaultPredictionResponse;
import com.banksepah.corebanking.dto.risk.DefaultPredictionResponse.OverdueInstallment;
import com.banksepah.corebanking.dto.risk.DefaultPredictionResponse.RiskLevel;
import com.banksepah.corebanking.service.DefaultPredictionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DefaultPredictionController.class)
class DefaultPredictionControllerTest {

    private static final String PATH = "/api/v1/loans/{loanId}/default-prediction";
    private static final UUID LOAN_ID = UUID.fromString("51b55c24-b6b0-49a4-9929-fe8da99ca8be");
    private static final LocalDate AS_OF_DATE = LocalDate.of(2026, 12, 25);
    private static final LoanStatus SAMPLE_LOAN_STATUS = LoanStatus.values()[0];

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DefaultPredictionService predictionService;

    @Test
    void getPredictionReturnsCurrentPrediction() throws Exception {
        var prediction = new DefaultPredictionResponse(
                LOAN_ID, SAMPLE_LOAN_STATUS, AS_OF_DATE, RiskLevel.CURRENT,
                0, BigDecimal.ZERO, 0, List.of());
        when(predictionService.getPrediction(LOAN_ID)).thenReturn(prediction);

        mockMvc.perform(get(PATH, LOAN_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.loanId").value(LOAN_ID.toString()))
                .andExpect(jsonPath("$.loanStatus").value(SAMPLE_LOAN_STATUS.name()))
                .andExpect(jsonPath("$.asOfDate").value("2026-12-25"))
                .andExpect(jsonPath("$.riskLevel").value("CURRENT"))
                .andExpect(jsonPath("$.maxDaysPastDue").value(0))
                .andExpect(jsonPath("$.overdueAmount").value(0))
                .andExpect(jsonPath("$.overdueInstallmentCount").value(0))
                .andExpect(jsonPath("$.overdueInstallments.length()").value(0));

        verify(predictionService).getPrediction(LOAN_ID);
        verifyNoMoreInteractions(predictionService);
    }

    @Test
    void applyPredictionReturnsOverdueInstallmentDetails() throws Exception {
        var overdueAmount = new BigDecimal("350.75");
        var overdueInstallment = new OverdueInstallment(
                2, AS_OF_DATE.minusDays(91), 91, overdueAmount);
        var prediction = new DefaultPredictionResponse(
                LOAN_ID, SAMPLE_LOAN_STATUS, AS_OF_DATE, RiskLevel.DEFAULTED,
                91, overdueAmount, 1, List.of(overdueInstallment));
        when(predictionService.applyPrediction(LOAN_ID)).thenReturn(prediction);

        mockMvc.perform(post(PATH, LOAN_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.loanId").value(LOAN_ID.toString()))
                .andExpect(jsonPath("$.riskLevel").value("DEFAULTED"))
                .andExpect(jsonPath("$.maxDaysPastDue").value(91))
                .andExpect(jsonPath("$.overdueAmount").value(350.75))
                .andExpect(jsonPath("$.overdueInstallmentCount").value(1))
                .andExpect(jsonPath("$.overdueInstallments.length()").value(1))
                .andExpect(jsonPath("$.overdueInstallments[0].installmentNumber").value(2))
                .andExpect(jsonPath("$.overdueInstallments[0].dueDate").value("2026-09-25"))
                .andExpect(jsonPath("$.overdueInstallments[0].daysPastDue").value(91))
                .andExpect(jsonPath("$.overdueInstallments[0].overdueAmount").value(350.75));

        verify(predictionService).applyPrediction(LOAN_ID);
        verifyNoMoreInteractions(predictionService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "POST"})
    void rejectsInvalidLoanId(String method) throws Exception {
        mockMvc.perform(request(HttpMethod.valueOf(method), PATH, "not-a-uuid"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(predictionService);
    }
}
