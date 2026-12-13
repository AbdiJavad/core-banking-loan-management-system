package com.banksepah.corebanking.service;

import com.banksepah.corebanking.domain.Account;
import com.banksepah.corebanking.domain.Account.AccountType;
import com.banksepah.corebanking.domain.Customer;
import com.banksepah.corebanking.domain.Loan;
import com.banksepah.corebanking.domain.LoanApprovalDecision;
import com.banksepah.corebanking.domain.LoanApprovalDecision.DecisionRole;
import com.banksepah.corebanking.domain.LoanRiskAssessment;
import com.banksepah.corebanking.domain.LoanRiskAssessment.SystemRecommendation;
import com.banksepah.corebanking.dto.loan.LoanApprovalDecisionRequest;
import com.banksepah.corebanking.dto.loan.LoanResponse;
import com.banksepah.corebanking.repository.AccountRepository;
import com.banksepah.corebanking.repository.CustomerRepository;
import com.banksepah.corebanking.repository.LoanApprovalDecisionRepository;
import com.banksepah.corebanking.repository.LoanInstallmentRepository;
import com.banksepah.corebanking.repository.LoanRepository;
import com.banksepah.corebanking.repository.LoanRiskAssessmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private LoanInstallmentRepository installmentRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private LoanRiskAssessmentRepository riskAssessmentRepository;

    @Mock
    private LoanApprovalDecisionRepository approvalDecisionRepository;

    @InjectMocks
    private LoanService loanService;

    private UUID loanId;
    private Loan pendingLoan;
    private Customer customer;
    private Account account;

    @BeforeEach
    void setUp() {
        loanId = UUID.randomUUID();
        customer = Customer.builder()
                .id(UUID.randomUUID())
                .nationalCode("0012345678")
                .firstName("Javad")
                .lastName("Abdi")
                .phoneNumber("+989120000000")
                .status("ACTIVE")
                .build();

        account = Account.builder()
                .id(UUID.randomUUID())
                .customer(customer)
                .accountNumber("IR123456789012345678901234")
                .accountType(AccountType.SAVINGS)
                .balance(BigDecimal.valueOf(50_000_000))
                .build();

        pendingLoan = Loan.builder()
                .id(loanId)
                .customer(customer)
                .account(account)
                .principalAmount(BigDecimal.valueOf(100_000_000))
                .interestRate(BigDecimal.valueOf(18.0))
                .termMonths(24)
                .status(Loan.LoanStatus.PENDING)
                .build();
    }

    @Test
    @DisplayName("Should approve loan when risk recommendation is APPROVE and role is LOAN_OFFICER")
    void approveLoan_WhenRecommendationApprove_ShouldSucceed() {
        LoanApprovalDecisionRequest request = new LoanApprovalDecisionRequest(
                "officer1",
                DecisionRole.LOAN_OFFICER,
                "Customer qualifies with excellent risk score"
        );

        LoanRiskAssessment assessment = LoanRiskAssessment.builder()
                .loan(pendingLoan)
                .systemRecommendation(SystemRecommendation.APPROVE)
                .build();

        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.of(pendingLoan));
        when(riskAssessmentRepository.findFirstByLoanIdOrderByCreatedAtDesc(loanId)).thenReturn(Optional.of(assessment));
        when(loanRepository.save(any(Loan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LoanResponse response = loanService.approveLoan(loanId, request);

        assertThat(response.status()).isEqualTo(Loan.LoanStatus.APPROVED.name());
        verify(approvalDecisionRepository, times(1)).save(any(LoanApprovalDecision.class));
    }

    @Test
    @DisplayName("Should throw exception when risk recommendation is MANUAL_REVIEW and role is LOAN_OFFICER")
    void approveLoan_WhenManualReviewAndOfficer_ShouldThrowException() {
        LoanApprovalDecisionRequest request = new LoanApprovalDecisionRequest(
                "officer1",
                DecisionRole.LOAN_OFFICER,
                "Attempting to approve borderline case"
        );

        LoanRiskAssessment assessment = LoanRiskAssessment.builder()
                .loan(pendingLoan)
                .systemRecommendation(SystemRecommendation.MANUAL_REVIEW)
                .build();

        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.of(pendingLoan));
        when(riskAssessmentRepository.findFirstByLoanIdOrderByCreatedAtDesc(loanId)).thenReturn(Optional.of(assessment));

        assertThatThrownBy(() -> loanService.approveLoan(loanId, request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Requires RISK_MANAGER or higher authority");

        verify(loanRepository, never()).save(any(Loan.class));
        verify(approvalDecisionRepository, never()).save(any(LoanApprovalDecision.class));
    }

    @Test
    @DisplayName("Should approve loan when risk recommendation is MANUAL_REVIEW and role is RISK_MANAGER")
    void approveLoan_WhenManualReviewAndRiskManager_ShouldSucceed() {
        LoanApprovalDecisionRequest request = new LoanApprovalDecisionRequest(
                "manager1",
                DecisionRole.RISK_MANAGER,
                "Collateral provided; override allowed"
        );

        LoanRiskAssessment assessment = LoanRiskAssessment.builder()
                .loan(pendingLoan)
                .systemRecommendation(SystemRecommendation.MANUAL_REVIEW)
                .build();

        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.of(pendingLoan));
        when(riskAssessmentRepository.findFirstByLoanIdOrderByCreatedAtDesc(loanId)).thenReturn(Optional.of(assessment));
        when(loanRepository.save(any(Loan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LoanResponse response = loanService.approveLoan(loanId, request);

        assertThat(response.status()).isEqualTo(Loan.LoanStatus.APPROVED.name());
        verify(approvalDecisionRepository, times(1)).save(any(LoanApprovalDecision.class));
    }

    @Test
    @DisplayName("Should throw exception when risk recommendation is REJECT")
    void approveLoan_WhenRiskRecommendationReject_ShouldThrowException() {
        LoanApprovalDecisionRequest request = new LoanApprovalDecisionRequest(
                "manager1",
                DecisionRole.RISK_MANAGER,
                "Trying to approve rejected loan"
        );

        LoanRiskAssessment assessment = LoanRiskAssessment.builder()
                .loan(pendingLoan)
                .systemRecommendation(SystemRecommendation.REJECT)
                .build();

        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.of(pendingLoan));
        when(riskAssessmentRepository.findFirstByLoanIdOrderByCreatedAtDesc(loanId)).thenReturn(Optional.of(assessment));

        assertThatThrownBy(() -> loanService.approveLoan(loanId, request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Latest risk assessment recommends rejection");

        verify(loanRepository, never()).save(any(Loan.class));
    }

    @Test
    @DisplayName("Should reject loan successfully with valid decision notes")
    void rejectLoan_WithValidNotes_ShouldSucceed() {
        LoanApprovalDecisionRequest request = new LoanApprovalDecisionRequest(
                "officer1",
                DecisionRole.LOAN_OFFICER,
                "Debt-to-income ratio too high"
        );

        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.of(pendingLoan));
        when(loanRepository.save(any(Loan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LoanResponse response = loanService.rejectLoan(loanId, request);

        assertThat(response.status()).isEqualTo(Loan.LoanStatus.REJECTED.name());
        verify(approvalDecisionRepository, times(1)).save(any(LoanApprovalDecision.class));
    }
}
