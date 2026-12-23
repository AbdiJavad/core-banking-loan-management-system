package com.banksepah.corebanking.service;

import com.banksepah.corebanking.domain.Loan;
import com.banksepah.corebanking.domain.Loan.LoanStatus;
import com.banksepah.corebanking.domain.LoanInstallment;
import com.banksepah.corebanking.dto.risk.DefaultPredictionResponse;
import com.banksepah.corebanking.dto.risk.DefaultPredictionResponse.RiskLevel;
import com.banksepah.corebanking.repository.LoanInstallmentRepository;
import com.banksepah.corebanking.repository.LoanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DefaultPredictionServiceTest {

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private LoanInstallmentRepository installmentRepository;

    @InjectMocks
    private DefaultPredictionService predictionService;

    private UUID loanId;
    private Loan activeLoan;

    @BeforeEach
    void setUp() {
        loanId = UUID.randomUUID();
        activeLoan = Loan.builder()
                .id(loanId)
                .principalAmount(new BigDecimal("10000000.00"))
                .interestRate(new BigDecimal("18.00"))
                .termMonths(12)
                .status(LoanStatus.ACTIVE)
                .build();
    }

    private LoanInstallment createInstallment(int number, LocalDate dueDate, BigDecimal total, BigDecimal penalty, BigDecimal paid) {
        return LoanInstallment.builder()
                .id(UUID.randomUUID())
                .loan(activeLoan)
                .installmentNumber(number)
                .dueDate(dueDate)
                .principalAmount(total.multiply(new BigDecimal("0.8")))
                .interestAmount(total.multiply(new BigDecimal("0.2")))
                .totalAmount(total)
                .penaltyAmount(penalty)
                .paidAmount(paid)
                .status(LoanInstallment.InstallmentStatus.PENDING)
                .build();
    }

    @Test
    @DisplayName("getPrediction - throws 404 when loan not found")
    void getPrediction_loanNotFound_throwsException() {
        when(loanRepository.findById(loanId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> predictionService.getPrediction(loanId))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));

        verify(loanRepository).findById(loanId);
        verifyNoInteractions(installmentRepository);
    }

    @Test
    @DisplayName("getPrediction - returns NOT_ASSESSED when loan status is not ACTIVE or DEFAULTED")
    void getPrediction_loanPending_returnsNotAssessed() {
        activeLoan.setStatus(LoanStatus.PENDING);
        when(loanRepository.findById(loanId)).thenReturn(Optional.of(activeLoan));

        DefaultPredictionResponse response = predictionService.getPrediction(loanId);

        assertThat(response.riskLevel()).isEqualTo(RiskLevel.NOT_ASSESSED);
        assertThat(response.maxDaysPastDue()).isZero();
        assertThat(response.overdueAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.overdueInstallmentCount()).isZero();
        verifyNoInteractions(installmentRepository);
    }

    @Test
    @DisplayName("getPrediction - returns NOT_ASSESSED when installment list is empty")
    void getPrediction_noInstallments_returnsNotAssessed() {
        when(loanRepository.findById(loanId)).thenReturn(Optional.of(activeLoan));
        when(installmentRepository.findByLoanIdOrderByInstallmentNumberAsc(loanId)).thenReturn(List.of());

        DefaultPredictionResponse response = predictionService.getPrediction(loanId);

        assertThat(response.riskLevel()).isEqualTo(RiskLevel.NOT_ASSESSED);
        assertThat(response.overdueInstallments()).isEmpty();
    }

    @Test
    @DisplayName("getPrediction - classifies as CURRENT when all past installments are fully paid")
    void getPrediction_allPaid_returnsCurrent() {
        LocalDate today = LocalDate.now();
        LoanInstallment inst1 = createInstallment(1, today.minusMonths(2), new BigDecimal("1000.00"), BigDecimal.ZERO, new BigDecimal("1000.00"));
        LoanInstallment inst2 = createInstallment(2, today.plusMonths(1), new BigDecimal("1000.00"), BigDecimal.ZERO, BigDecimal.ZERO);

        when(loanRepository.findById(loanId)).thenReturn(Optional.of(activeLoan));
        when(installmentRepository.findByLoanIdOrderByInstallmentNumberAsc(loanId)).thenReturn(List.of(inst1, inst2));

        DefaultPredictionResponse response = predictionService.getPrediction(loanId);

        assertThat(response.riskLevel()).isEqualTo(RiskLevel.CURRENT);
        assertThat(response.maxDaysPastDue()).isZero();
        assertThat(response.overdueAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.overdueInstallments()).isEmpty();
    }

    @Test
    @DisplayName("getPrediction - classifies as WATCHLIST when 1 <= max DPD <= 30")
    void getPrediction_dpdUnder30_returnsWatchlist() {
        LocalDate today = LocalDate.now();
        LoanInstallment inst = createInstallment(1, today.minusDays(15), new BigDecimal("1000.00"), new BigDecimal("50.00"), new BigDecimal("200.00"));

        when(loanRepository.findById(loanId)).thenReturn(Optional.of(activeLoan));
        when(installmentRepository.findByLoanIdOrderByInstallmentNumberAsc(loanId)).thenReturn(List.of(inst));

        DefaultPredictionResponse response = predictionService.getPrediction(loanId);

        assertThat(response.riskLevel()).isEqualTo(RiskLevel.WATCHLIST);
        assertThat(response.maxDaysPastDue()).isEqualTo(15);
        assertThat(response.overdueAmount()).isEqualByComparingTo(new BigDecimal("850.00"));
        assertThat(response.overdueInstallmentCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("getPrediction - classifies as SUBSTANDARD when 31 <= max DPD <= 90")
    void getPrediction_dpdUnder90_returnsSubstandard() {
        LocalDate today = LocalDate.now();
        LoanInstallment inst = createInstallment(1, today.minusDays(45), new BigDecimal("1200.00"), BigDecimal.ZERO, BigDecimal.ZERO);

        when(loanRepository.findById(loanId)).thenReturn(Optional.of(activeLoan));
        when(installmentRepository.findByLoanIdOrderByInstallmentNumberAsc(loanId)).thenReturn(List.of(inst));

        DefaultPredictionResponse response = predictionService.getPrediction(loanId);

        assertThat(response.riskLevel()).isEqualTo(RiskLevel.SUBSTANDARD);
        assertThat(response.maxDaysPastDue()).isEqualTo(45);
        assertThat(response.overdueAmount()).isEqualByComparingTo(new BigDecimal("1200.00"));
    }

    @Test
    @DisplayName("getPrediction - classifies as DEFAULTED when DPD > 90 but does NOT change loan status")
    void getPrediction_dpdOver90_returnsDefaultedWithoutStatusChange() {
        LocalDate today = LocalDate.now();
        LoanInstallment inst = createInstallment(1, today.minusDays(95), new BigDecimal("1500.00"), BigDecimal.ZERO, BigDecimal.ZERO);

        when(loanRepository.findById(loanId)).thenReturn(Optional.of(activeLoan));
        when(installmentRepository.findByLoanIdOrderByInstallmentNumberAsc(loanId)).thenReturn(List.of(inst));

        DefaultPredictionResponse response = predictionService.getPrediction(loanId);

        assertThat(response.riskLevel()).isEqualTo(RiskLevel.DEFAULTED);
        assertThat(response.maxDaysPastDue()).isEqualTo(95);
        assertThat(activeLoan.getStatus()).isEqualTo(LoanStatus.ACTIVE);
    }

    @Test
    @DisplayName("applyPrediction - sets loan status to DEFAULTED when DPD > 90 and loan is ACTIVE")
    void applyPrediction_dpdOver90_changesStatusToDefaulted() {
        LocalDate today = LocalDate.now();
        LoanInstallment inst = createInstallment(1, today.minusDays(91), new BigDecimal("2000.00"), BigDecimal.ZERO, BigDecimal.ZERO);

        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.of(activeLoan));
        when(installmentRepository.findByLoanIdOrderByInstallmentNumberAsc(loanId)).thenReturn(List.of(inst));

        DefaultPredictionResponse response = predictionService.applyPrediction(loanId);

        assertThat(response.riskLevel()).isEqualTo(RiskLevel.DEFAULTED);
        assertThat(response.loanStatus()).isEqualTo(LoanStatus.DEFAULTED);
        assertThat(activeLoan.getStatus()).isEqualTo(LoanStatus.DEFAULTED);
        verify(loanRepository).findByIdForUpdate(loanId);
    }

    @Test
    @DisplayName("applyPrediction - throws 404 when loan not found")
    void applyPrediction_loanNotFound_throwsException() {
        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> predictionService.applyPrediction(loanId))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));

        verify(loanRepository).findByIdForUpdate(loanId);
    }
}
