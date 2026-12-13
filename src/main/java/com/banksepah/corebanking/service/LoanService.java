package com.banksepah.corebanking.service;

import com.banksepah.corebanking.domain.Account;
import com.banksepah.corebanking.domain.Customer;
import com.banksepah.corebanking.domain.Loan;
import com.banksepah.corebanking.domain.LoanApprovalDecision;
import com.banksepah.corebanking.domain.LoanApprovalDecision.DecisionAction;
import com.banksepah.corebanking.domain.LoanApprovalDecision.DecisionRole;
import com.banksepah.corebanking.domain.LoanInstallment;
import com.banksepah.corebanking.domain.LoanRiskAssessment.SystemRecommendation;
import com.banksepah.corebanking.dto.loan.CreateLoanRequest;
import com.banksepah.corebanking.dto.loan.LoanApprovalDecisionRequest;
import com.banksepah.corebanking.dto.loan.LoanApprovalDecisionResponse;
import com.banksepah.corebanking.dto.loan.LoanInstallmentResponse;
import com.banksepah.corebanking.dto.loan.LoanResponse;
import com.banksepah.corebanking.repository.AccountRepository;
import com.banksepah.corebanking.repository.CustomerRepository;
import com.banksepah.corebanking.repository.LoanApprovalDecisionRepository;
import com.banksepah.corebanking.repository.LoanInstallmentRepository;
import com.banksepah.corebanking.repository.LoanRepository;
import com.banksepah.corebanking.repository.LoanRiskAssessmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LoanService {

    private final LoanRepository loanRepository;
    private final LoanInstallmentRepository installmentRepository;
    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final LoanRiskAssessmentRepository riskAssessmentRepository;
    private final LoanApprovalDecisionRepository approvalDecisionRepository;

    @Transactional
    public LoanResponse applyLoan(CreateLoanRequest request) {
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new IllegalArgumentException("Customer not found with id: " + request.customerId()));

        Account account = accountRepository.findById(request.accountId())
                .orElseThrow(() -> new IllegalArgumentException("Account not found with id: " + request.accountId()));

        if (!account.getCustomer().getId().equals(customer.getId())) {
            throw new IllegalArgumentException("Account does not belong to customer: " + request.customerId());
        }

        if (account.getStatus() != Account.AccountStatus.ACTIVE) {
            throw new IllegalStateException("Loan account must be ACTIVE: " + request.accountId());
        }

        Loan loan = Loan.builder()
                .customer(customer)
                .account(account)
                .principalAmount(request.principalAmount())
                .interestRate(request.interestRate())
                .termMonths(request.termMonths())
                .status(Loan.LoanStatus.PENDING)
                .build();

        Loan saved = loanRepository.save(loan);
        return LoanResponse.fromEntity(saved);
    }

    @Transactional
    public LoanResponse approveLoan(UUID loanId, LoanApprovalDecisionRequest request) {
        Loan loan = getLoanForUpdate(loanId);
        requireStatus(loan, Loan.LoanStatus.PENDING);

        var assessment = riskAssessmentRepository
                .findFirstByLoanIdOrderByCreatedAtDesc(loanId)
                .orElseThrow(() -> new IllegalStateException(
                        "Loan requires a credit risk assessment before approval: " + loanId));

        if (assessment.getSystemRecommendation() == SystemRecommendation.REJECT) {
            throw new IllegalStateException(
                    "Latest risk assessment recommends rejection: " + loanId);
        }

        if (assessment.getSystemRecommendation() == SystemRecommendation.MANUAL_REVIEW
                && request.role() == DecisionRole.LOAN_OFFICER) {
            throw new IllegalStateException(
                    "Manual review loans cannot be approved by LOAN_OFFICER. Requires RISK_MANAGER or higher authority.");
        }

        loan.setStatus(Loan.LoanStatus.APPROVED);
        Loan updated = loanRepository.save(loan);

        LoanApprovalDecision decision = LoanApprovalDecision.builder()
                .loan(updated)
                .decisionAction(DecisionAction.APPROVE)
                .decisionRole(request.role())
                .decidedBy(request.decidedBy())
                .decisionNotes(request.decisionNotes())
                .build();
        approvalDecisionRepository.save(decision);

        return LoanResponse.fromEntity(updated);
    }

    @Transactional
    public LoanResponse rejectLoan(UUID loanId, LoanApprovalDecisionRequest request) {
        Loan loan = getLoanForUpdate(loanId);
        requireStatus(loan, Loan.LoanStatus.PENDING);

        if (request.decisionNotes() == null || request.decisionNotes().trim().isEmpty()) {
            throw new IllegalArgumentException("Decision notes are required when rejecting a loan");
        }

        loan.setStatus(Loan.LoanStatus.REJECTED);
        Loan updated = loanRepository.save(loan);

        LoanApprovalDecision decision = LoanApprovalDecision.builder()
                .loan(updated)
                .decisionAction(DecisionAction.REJECT)
                .decisionRole(request.role())
                .decidedBy(request.decidedBy())
                .decisionNotes(request.decisionNotes())
                .build();
        approvalDecisionRepository.save(decision);

        return LoanResponse.fromEntity(updated);
    }

    @Transactional
    public LoanResponse disburseLoan(UUID loanId) {
        Loan loan = getLoanForUpdate(loanId);
        requireStatus(loan, Loan.LoanStatus.APPROVED);

        UUID accountId = loan.getAccount().getId();
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new IllegalStateException("Loan account not found: " + accountId));

        if (account.getStatus() != Account.AccountStatus.ACTIVE) {
            throw new IllegalStateException("Loan account must be ACTIVE: " + accountId);
        }

        installmentRepository.saveAll(generateInstallmentSchedule(loan));

        account.setBalance(account.getBalance().add(loan.getPrincipalAmount()));
        accountRepository.save(account);

        loan.setStatus(Loan.LoanStatus.ACTIVE);
        Loan updated = loanRepository.save(loan);

        return LoanResponse.fromEntity(updated);
    }

    @Transactional(readOnly = true)
    public List<LoanInstallmentResponse> getInstallments(UUID loanId) {
        return installmentRepository.findByLoanIdOrderByInstallmentNumberAsc(loanId)
                .stream()
                .map(LoanInstallmentResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LoanResponse> getLoansByCustomer(UUID customerId) {
        return loanRepository.findByCustomerId(customerId)
                .stream()
                .map(LoanResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LoanApprovalDecisionResponse> getApprovalDecisions(UUID loanId) {
        return approvalDecisionRepository.findByLoanIdOrderByCreatedAtDesc(loanId)
                .stream()
                .map(LoanApprovalDecisionResponse::fromEntity)
                .toList();
    }

    private Loan getLoanForUpdate(UUID loanId) {
        return loanRepository.findByIdForUpdate(loanId)
                .orElseThrow(() -> new IllegalArgumentException("Loan not found with id: " + loanId));
    }

    private void requireStatus(Loan loan, Loan.LoanStatus expectedStatus) {
        if (loan.getStatus() != expectedStatus) {
            throw new IllegalStateException("Expected loan status " + expectedStatus
                    + " but was " + loan.getStatus() + " for loan: " + loan.getId());
        }
    }

    private List<LoanInstallment> generateInstallmentSchedule(Loan loan) {
        BigDecimal principal = loan.getPrincipalAmount();
        BigDecimal annualRate = loan.getInterestRate();
        int termMonths = loan.getTermMonths();

        BigDecimal monthlyRate = annualRate.divide(BigDecimal.valueOf(1200), 10, RoundingMode.HALF_UP);

        BigDecimal onePlusRPowerN = monthlyRate.add(BigDecimal.ONE).pow(termMonths, MathContext.DECIMAL64);
        BigDecimal numerator = principal.multiply(monthlyRate).multiply(onePlusRPowerN);
        BigDecimal denominator = onePlusRPowerN.subtract(BigDecimal.ONE);
        BigDecimal monthlyInstallment = numerator.divide(denominator, 2, RoundingMode.HALF_UP);

        List<LoanInstallment> installments = new ArrayList<>(termMonths);
        BigDecimal remainingPrincipal = principal;
        LocalDate firstDueDate = LocalDate.now().plusMonths(1);

        for (int i = 1; i <= termMonths; i++) {
            BigDecimal interestPortion = remainingPrincipal.multiply(monthlyRate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal principalPortion;

            if (i == termMonths) {
                principalPortion = remainingPrincipal;
                monthlyInstallment = principalPortion.add(interestPortion);
            } else {
                principalPortion = monthlyInstallment.subtract(interestPortion);
            }

            remainingPrincipal = remainingPrincipal.subtract(principalPortion);

            installments.add(LoanInstallment.builder()
                    .loan(loan)
                    .installmentNumber(i)
                    .dueDate(firstDueDate.plusMonths(i - 1))
                    .principalAmount(principalPortion)
                    .interestAmount(interestPortion)
                    .totalAmount(monthlyInstallment)
                    .penaltyAmount(BigDecimal.ZERO)
                    .build());
        }

        return installments;
    }
}
