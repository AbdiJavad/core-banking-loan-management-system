package com.banksepah.corebanking.service;

import com.banksepah.corebanking.domain.Account;
import com.banksepah.corebanking.domain.Customer;
import com.banksepah.corebanking.domain.Loan;
import com.banksepah.corebanking.domain.LoanInstallment;
import com.banksepah.corebanking.dto.loan.CreateLoanRequest;
import com.banksepah.corebanking.dto.loan.LoanInstallmentResponse;
import com.banksepah.corebanking.dto.loan.LoanResponse;
import com.banksepah.corebanking.repository.AccountRepository;
import com.banksepah.corebanking.repository.CustomerRepository;
import com.banksepah.corebanking.repository.LoanInstallmentRepository;
import com.banksepah.corebanking.repository.LoanRepository;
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
    public LoanResponse disburseLoan(UUID loanId) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new IllegalArgumentException("Loan not found with id: " + loanId));

        if (loan.getStatus() != Loan.LoanStatus.PENDING) {
            throw new IllegalStateException("Loan cannot be disbursed in status: " + loan.getStatus());
        }

        // 1. Calculate & Generate Amortization Schedule
        List<LoanInstallment> installments = generateInstallmentSchedule(loan);
        installmentRepository.saveAll(installments);

        // 2. Deposit principal into customer's account
        Account account = loan.getAccount();
        account.setBalance(account.getBalance().add(loan.getPrincipalAmount()));
        accountRepository.save(account);

        // 3. Mark Loan as ACTIVE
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

    private List<LoanInstallment> generateInstallmentSchedule(Loan loan) {
        BigDecimal principal = loan.getPrincipalAmount();
        BigDecimal annualRate = loan.getInterestRate();
        int termMonths = loan.getTermMonths();

        // Monthly interest rate = (annualRate / 100) / 12
        MathContext mc = MathContext.DECIMAL128;
        BigDecimal monthlyRate = annualRate
                .divide(BigDecimal.valueOf(100), mc)
                .divide(BigDecimal.valueOf(12), mc);

        // EMI = P * [r * (1 + r)^n] / [(1 + r)^n - 1]
        BigDecimal emi;
        if (monthlyRate.compareTo(BigDecimal.ZERO) == 0) {
            emi = principal.divide(BigDecimal.valueOf(termMonths), 2, RoundingMode.HALF_EVEN);
        } else {
            BigDecimal onePlusRToN = monthlyRate.add(BigDecimal.ONE).pow(termMonths, mc);
            BigDecimal numerator = principal.multiply(monthlyRate, mc).multiply(onePlusRToN, mc);
            BigDecimal denominator = onePlusRToN.subtract(BigDecimal.ONE, mc);
            emi = numerator.divide(denominator, 2, RoundingMode.HALF_EVEN);
        }

        List<LoanInstallment> installments = new ArrayList<>();
        BigDecimal remainingPrincipal = principal;
        LocalDate startDate = LocalDate.now();

        for (int i = 1; i <= termMonths; i++) {
            BigDecimal interestPortion = remainingPrincipal.multiply(monthlyRate).setScale(2, RoundingMode.HALF_EVEN);
            BigDecimal principalPortion;

            if (i == termMonths) {
                // Last installment: assign exact remaining balance to prevent rounding residuals
                principalPortion = remainingPrincipal;
            } else {
                principalPortion = emi.subtract(interestPortion).setScale(2, RoundingMode.HALF_EVEN);
            }

            BigDecimal totalAmount = principalPortion.add(interestPortion);
            remainingPrincipal = remainingPrincipal.subtract(principalPortion);

            LoanInstallment installment = LoanInstallment.builder()
                    .loan(loan)
                    .installmentNumber(i)
                    .dueDate(startDate.plusMonths(i))
                    .principalAmount(principalPortion)
                    .interestAmount(interestPortion)
                    .totalAmount(totalAmount)
                    .paidAmount(BigDecimal.ZERO)
                    .status(LoanInstallment.InstallmentStatus.PENDING)
                    .build();

            installments.add(installment);
        }

        return installments;
    }
}
