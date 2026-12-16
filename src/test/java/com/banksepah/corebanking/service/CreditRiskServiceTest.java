package com.banksepah.corebanking.service;

import com.banksepah.corebanking.domain.*;
import com.banksepah.corebanking.dto.risk.CreditProfileResponse;
import com.banksepah.corebanking.dto.risk.CustomerCreditSummaryResponse;
import com.banksepah.corebanking.dto.risk.RiskAssessmentResponse;
import com.banksepah.corebanking.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreditRiskServiceTest {

    @Mock private CustomerCreditProfileRepository creditProfileRepository;
    @Mock private LoanRiskAssessmentRepository riskAssessmentRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private LoanRepository loanRepository;
    @Mock private LoanInstallmentRepository loanInstallmentRepository;

    @InjectMocks
    private CreditRiskService creditRiskService;

    private UUID customerId;
    private Customer customer;
    private CustomerCreditProfile profile;

    @BeforeEach
    void setUp() {
        customerId = UUID.randomUUID();
        customer = Customer.builder()
                .id(customerId)
                .firstName("Javad")
                .lastName("Abdi")
                .nationalCode("0012345678")
                .email("javad@example.com")
                .phoneNumber("+989120000000")
                .status("ACTIVE")
                .build();

        profile = CustomerCreditProfile.builder()
                .id(UUID.randomUUID())
                .customer(customer)
                .monthlyIncome(BigDecimal.valueOf(50_000_000))
                .creditScore(750)
                .existingDebtObligations(BigDecimal.ZERO)
                .hasActiveDefault(false)
                .build();
    }

    @Test
    @DisplayName("Should sync and refresh customer credit profile based on active loans and overdues")
    void syncAndRefreshCreditProfile_ShouldUpdateDebtAndDefaultStatus() {
        // Arrange
        Loan activeLoan = Loan.builder()
                .id(UUID.randomUUID())
                .customer(customer)
                .principalAmount(BigDecimal.valueOf(120_000_000))
                .interestRate(BigDecimal.valueOf(18.00))
                .termMonths(12)
                .status(Loan.LoanStatus.ACTIVE)
                .build();

        when(creditProfileRepository.findByCustomerId(customerId)).thenReturn(Optional.of(profile));
        when(loanRepository.findByCustomerIdAndStatus(customerId, Loan.LoanStatus.ACTIVE))
                .thenReturn(List.of(activeLoan));
        when(loanRepository.existsByCustomerIdAndStatus(customerId, Loan.LoanStatus.DEFAULTED))
                .thenReturn(false);
        when(loanInstallmentRepository.countByCustomerIdAndStatus(customerId, LoanInstallment.InstallmentStatus.OVERDUE))
                .thenReturn(1L);
        when(creditProfileRepository.save(any(CustomerCreditProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        CreditProfileResponse response = creditRiskService.syncAndRefreshCreditProfile(customerId);

        // Assert
        assertNotNull(response);
        assertTrue(response.existingDebtObligations().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(response.hasActiveDefault(), "Customer must have active default flagged due to overdue installment");
        verify(creditProfileRepository, times(1)).save(profile);
    }

    @Test
    @DisplayName("Should calculate Prime / Low Risk summary when customer has high score and low DTI")
    void getCustomerCreditSummary_ShouldCalculatePrimeLowRisk() {
        // Arrange
        Loan activeLoan = Loan.builder()
                .id(UUID.randomUUID())
                .customer(customer)
                .principalAmount(BigDecimal.valueOf(50_000_000))
                .interestRate(BigDecimal.valueOf(12.00))
                .termMonths(24)
                .status(Loan.LoanStatus.ACTIVE)
                .build();

        when(creditProfileRepository.findByCustomerId(customerId)).thenReturn(Optional.of(profile));
        when(loanRepository.findByCustomerIdAndStatus(customerId, Loan.LoanStatus.ACTIVE))
                .thenReturn(List.of(activeLoan));
        when(loanInstallmentRepository.countByCustomerIdAndStatus(customerId, LoanInstallment.InstallmentStatus.OVERDUE))
                .thenReturn(0L);

        // Act
        CustomerCreditSummaryResponse summary = creditRiskService.getCustomerCreditSummary(customerId);

        // Assert
        assertNotNull(summary);
        assertEquals(customerId, summary.customerId());
        assertEquals(1, summary.activeLoansCount());
        assertEquals(0L, summary.overdueInstallmentsCount());
        assertTrue(summary.debtToIncomeRatio().compareTo(BigDecimal.valueOf(35.00)) <= 0);
        assertEquals("PRIME / LOW RISK", summary.creditRiskTier());
    }

    @Test
    @DisplayName("Should evaluate Critical Risk when customer has active default or delinquency")
    void getCustomerCreditSummary_ShouldEvaluateCriticalRisk_WhenDefaultExists() {
        // Arrange
        profile.setHasActiveDefault(true);
        when(creditProfileRepository.findByCustomerId(customerId)).thenReturn(Optional.of(profile));
        when(loanRepository.findByCustomerIdAndStatus(customerId, Loan.LoanStatus.ACTIVE))
                .thenReturn(List.of());
        when(loanInstallmentRepository.countByCustomerIdAndStatus(customerId, LoanInstallment.InstallmentStatus.OVERDUE))
                .thenReturn(2L);

        // Act
        CustomerCreditSummaryResponse summary = creditRiskService.getCustomerCreditSummary(customerId);

        // Assert
        assertNotNull(summary);
        assertEquals("CRITICAL / HIGH RISK", summary.creditRiskTier());
        assertTrue(summary.hasActiveDefault());
        assertEquals(2L, summary.overdueInstallmentsCount());
    }

    @Test
    @DisplayName("Assess loan risk should trigger Knockout rule REJECT when customer has active default")
    void assessLoanRisk_ShouldKnockoutReject_WhenActiveDefault() {
        // Arrange
        UUID loanId = UUID.randomUUID();
        Loan loan = Loan.builder()
                .id(loanId)
                .customer(customer)
                .principalAmount(BigDecimal.valueOf(100_000_000))
                .interestRate(BigDecimal.valueOf(20.00))
                .termMonths(12)
                .status(Loan.LoanStatus.PENDING)
                .build();

        profile.setHasActiveDefault(true);

        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.of(loan));
        when(creditProfileRepository.findByCustomerId(customerId)).thenReturn(Optional.of(profile));
        when(riskAssessmentRepository.save(any(LoanRiskAssessment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        RiskAssessmentResponse assessment = creditRiskService.assessLoanRisk(loanId);

        // Assert
        assertNotNull(assessment);
        assertEquals("CRITICAL", assessment.riskGrade().toString());
        assertEquals("REJECT", assessment.systemRecommendation().toString());
        assertEquals(0, assessment.calculatedScore());
        assertTrue(assessment.assessmentNotes().contains("Knockout: Customer has active defaults"));
    }
}
