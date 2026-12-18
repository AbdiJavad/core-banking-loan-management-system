package com.banksepah.corebanking.service;

import com.banksepah.corebanking.domain.Account;
import com.banksepah.corebanking.domain.Loan;
import com.banksepah.corebanking.domain.LoanInstallment;
import com.banksepah.corebanking.domain.LoanRepayment;
import com.banksepah.corebanking.dto.repayment.RepaymentRequest;
import com.banksepah.corebanking.dto.repayment.RepaymentResponse;
import com.banksepah.corebanking.repository.AccountRepository;
import com.banksepah.corebanking.repository.LoanInstallmentRepository;
import com.banksepah.corebanking.repository.LoanRepository;
import com.banksepah.corebanking.repository.LoanRepaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LoanPaymentService {

    private final LoanRepository loanRepository;
    private final LoanInstallmentRepository installmentRepository;
    private final LoanRepaymentRepository repaymentRepository;
    private final AccountRepository accountRepository;
    private final LedgerService ledgerService;

    @Transactional
    public RepaymentResponse payInstallment(UUID loanId, Integer installmentNumber, RepaymentRequest request) {
        Loan loan = loanRepository.findByIdForUpdate(loanId)
                .orElseThrow(() -> new IllegalArgumentException("Loan not found with id: " + loanId));

        if (loan.getStatus() != Loan.LoanStatus.ACTIVE && loan.getStatus() != Loan.LoanStatus.DEFAULTED) {
            throw new IllegalStateException("Loan is not ACTIVE for repayment. Current status: " + loan.getStatus());
        }

        LoanInstallment installment = installmentRepository.findByLoanIdAndInstallmentNumberForUpdate(loanId, installmentNumber)
                .orElseThrow(() -> new IllegalArgumentException("Installment #" + installmentNumber + " not found for loan: " + loanId));

        if (installment.getStatus() == LoanInstallment.InstallmentStatus.PAID) {
            throw new IllegalStateException("Installment #" + installmentNumber + " is already fully PAID.");
        }

        Account sourceAccount = accountRepository.findByIdForUpdate(request.sourceAccountId())
                .orElseThrow(() -> new IllegalArgumentException("Account not found with id: " + request.sourceAccountId()));

        if (!sourceAccount.getCustomer().getId().equals(loan.getCustomer().getId())) {
            throw new IllegalArgumentException("Source account does not belong to the loan borrower.");
        }

        if (sourceAccount.getStatus() != Account.AccountStatus.ACTIVE) {
            throw new IllegalStateException("Source account is not ACTIVE.");
        }

        BigDecimal paymentAmount = request.amount().setScale(2, RoundingMode.HALF_EVEN);
        if (sourceAccount.getBalance().compareTo(paymentAmount) < 0) {
            throw new IllegalStateException("Insufficient funds in account: " + sourceAccount.getId());
        }

        List<LoanRepayment> existingRepayments = repaymentRepository.findByInstallmentIdOrderByPaidAtDesc(installment.getId());
        BigDecimal prevPenaltyPaid = existingRepayments.stream().map(LoanRepayment::getPenaltyPaid).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal prevInterestPaid = existingRepayments.stream().map(LoanRepayment::getInterestPaid).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal prevPrincipalPaid = existingRepayments.stream().map(LoanRepayment::getPrincipalPaid).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal remainingPenalty = installment.getPenaltyAmount().subtract(prevPenaltyPaid).max(BigDecimal.ZERO);
        BigDecimal remainingInterest = installment.getInterestAmount().subtract(prevInterestPaid).max(BigDecimal.ZERO);
        BigDecimal remainingPrincipal = installment.getPrincipalAmount().subtract(prevPrincipalPaid).max(BigDecimal.ZERO);

        BigDecimal totalRemaining = remainingPenalty.add(remainingInterest).add(remainingPrincipal);
        if (paymentAmount.compareTo(totalRemaining) > 0) {
            throw new IllegalArgumentException(String.format("Payment amount [%s] exceeds total remaining dues [%s]", paymentAmount, totalRemaining));
        }

        BigDecimal remainingToAllocate = paymentAmount;

        BigDecimal penaltyPaid = remainingToAllocate.min(remainingPenalty);
        remainingToAllocate = remainingToAllocate.subtract(penaltyPaid);

        BigDecimal interestPaid = remainingToAllocate.min(remainingInterest);
        remainingToAllocate = remainingToAllocate.subtract(interestPaid);

        BigDecimal principalPaid = remainingToAllocate.min(remainingPrincipal);

        BigDecimal newPaidAmount = installment.getPaidAmount().add(paymentAmount);
        installment.setPaidAmount(newPaidAmount);

        BigDecimal totalRequired = installment.getTotalAmount().add(installment.getPenaltyAmount());
        if (newPaidAmount.compareTo(totalRequired) >= 0) {
            installment.setStatus(LoanInstallment.InstallmentStatus.PAID);
            installment.setPaidAt(LocalDateTime.now());
        } else {
            installment.setStatus(LoanInstallment.InstallmentStatus.PARTIALLY_PAID);
        }
        installmentRepository.save(installment);

        String reference = "PAY-LN-" + loan.getId().toString().substring(0, 6).toUpperCase() + "-" + System.currentTimeMillis();

        UUID creditAccountId = loan.getAccount() != null ? loan.getAccount().getId() : sourceAccount.getId();
        List<LedgerService.LedgerEntryRequest> entries = List.of(
                new LedgerService.LedgerEntryRequest(sourceAccount.getId(), paymentAmount, "DEBIT"),
                new LedgerService.LedgerEntryRequest(creditAccountId, paymentAmount, "CREDIT")
        );
        ledgerService.postTransaction(reference, "Loan installment repayment for loan " + loan.getId(), entries);

        LoanRepayment repayment = LoanRepayment.builder()
                .loan(loan)
                .installment(installment)
                .sourceAccount(sourceAccount)
                .amount(paymentAmount)
                .principalPaid(principalPaid)
                .interestPaid(interestPaid)
                .penaltyPaid(penaltyPaid)
                .paymentReference(reference)
                .paidAt(LocalDateTime.now())
                .build();

        LoanRepayment savedRepayment = repaymentRepository.save(repayment);

        List<LoanInstallment> allInstallments = installmentRepository.findByLoanIdOrderByInstallmentNumberAsc(loanId);
        boolean allPaid = allInstallments.stream().allMatch(inst -> inst.getStatus() == LoanInstallment.InstallmentStatus.PAID);
        if (allPaid) {
            loan.setStatus(Loan.LoanStatus.CLOSED);
            loanRepository.save(loan);
        }

        return RepaymentResponse.fromEntity(savedRepayment);
    }

    @Transactional(readOnly = true)
    public List<RepaymentResponse> getLoanRepayments(UUID loanId) {
        return repaymentRepository.findByLoanIdOrderByPaidAtDesc(loanId).stream()
                .map(RepaymentResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RepaymentResponse> getInstallmentRepayments(UUID loanId, Integer installmentNumber) {
        LoanInstallment installment = installmentRepository.findByLoanIdAndInstallmentNumber(loanId, installmentNumber)
                .orElseThrow(() -> new IllegalArgumentException("Installment #" + installmentNumber + " not found for loan: " + loanId));

        return repaymentRepository.findByInstallmentIdOrderByPaidAtDesc(installment.getId()).stream()
                .map(RepaymentResponse::fromEntity)
                .toList();
    }
}
