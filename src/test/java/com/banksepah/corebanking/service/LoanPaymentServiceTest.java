package com.banksepah.corebanking.service;

import com.banksepah.corebanking.domain.Account;
import com.banksepah.corebanking.domain.Customer;
import com.banksepah.corebanking.domain.Loan;
import com.banksepah.corebanking.domain.LoanInstallment;
import com.banksepah.corebanking.domain.LoanRepayment;
import com.banksepah.corebanking.dto.repayment.RepaymentRequest;
import com.banksepah.corebanking.dto.repayment.RepaymentResponse;
import com.banksepah.corebanking.repository.AccountRepository;
import com.banksepah.corebanking.repository.LoanInstallmentRepository;
import com.banksepah.corebanking.repository.LoanRepository;
import com.banksepah.corebanking.repository.LoanRepaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoanPaymentServiceTest {

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private LoanInstallmentRepository installmentRepository;

    @Mock
    private LoanRepaymentRepository repaymentRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private LedgerService ledgerService;

    @InjectMocks
    private LoanPaymentService loanPaymentService;

    private Customer borrower;
    private Account sourceAccount;
    private Loan loan;
    private LoanInstallment installment1;
    private LoanInstallment installment2;

    @BeforeEach
    void setUp() {
        borrower = Customer.builder()
                .id(UUID.randomUUID())
                .firstName("Javad")
                .lastName("Abdi")
                .nationalCode("0012345678")
                .build();

        sourceAccount = Account.builder()
                .id(UUID.randomUUID())
                .customer(borrower)
                .accountNumber("ACC-1001")
                .accountType(Account.AccountType.CHECKING)
                .balance(new BigDecimal("10000000.00"))
                .status(Account.AccountStatus.ACTIVE)
                .build();

        loan = Loan.builder()
                .id(UUID.randomUUID())
                .customer(borrower)
                .account(sourceAccount)
                .principalAmount(new BigDecimal("2000000.00"))
                .status(Loan.LoanStatus.ACTIVE)
                .build();

        installment1 = LoanInstallment.builder()
                .id(UUID.randomUUID())
                .loan(loan)
                .installmentNumber(1)
                .dueDate(LocalDate.now().minusDays(5))
                .principalAmount(new BigDecimal("1000000.00"))
                .interestAmount(new BigDecimal("100000.00"))
                .penaltyAmount(new BigDecimal("20000.00"))
                .totalAmount(new BigDecimal("1100000.00"))
                .paidAmount(BigDecimal.ZERO)
                .status(LoanInstallment.InstallmentStatus.OVERDUE)
                .build();

        installment2 = LoanInstallment.builder()
                .id(UUID.randomUUID())
                .loan(loan)
                .installmentNumber(2)
                .dueDate(LocalDate.now().plusMonths(1))
                .principalAmount(new BigDecimal("1000000.00"))
                .interestAmount(new BigDecimal("100000.00"))
                .penaltyAmount(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("1100000.00"))
                .paidAmount(BigDecimal.ZERO)
                .status(LoanInstallment.InstallmentStatus.PENDING)
                .build();
    }

    @Test
    @DisplayName("Pay installment partially allocates penalty first, then interest, then principal")
    void testPartialRepaymentAllocation() {
        // Amount: 50,000 -> Should cover 20,000 penalty + 30,000 interest + 0 principal
        RepaymentRequest request = new RepaymentRequest(sourceAccount.getId(), new BigDecimal("50000.00"));

        when(loanRepository.findByIdForUpdate(loan.getId())).thenReturn(Optional.of(loan));
        when(installmentRepository.findByLoanIdAndInstallmentNumberForUpdate(loan.getId(), 1))
                .thenReturn(Optional.of(installment1));
        when(accountRepository.findByIdForUpdate(sourceAccount.getId())).thenReturn(Optional.of(sourceAccount));
        when(repaymentRepository.findByInstallmentIdOrderByPaidAtDesc(installment1.getId())).thenReturn(Collections.emptyList());

        when(repaymentRepository.save(any(LoanRepayment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(installmentRepository.findByLoanIdOrderByInstallmentNumberAsc(loan.getId()))
                .thenReturn(List.of(installment1, installment2));

        RepaymentResponse response = loanPaymentService.payInstallment(loan.getId(), 1, request);

        assertThat(response).isNotNull();
        assertThat(response.amount()).isEqualByComparingTo("50000.00");
        assertThat(response.penaltyPaid()).isEqualByComparingTo("20000.00");
        assertThat(response.interestPaid()).isEqualByComparingTo("30000.00");
        assertThat(response.principalPaid()).isEqualByComparingTo("0.00");
        assertThat(installment1.getStatus()).isEqualTo(LoanInstallment.InstallmentStatus.PARTIALLY_PAID);
        assertThat(installment1.getPaidAmount()).isEqualByComparingTo("50000.00");

        verify(ledgerService, times(1)).postTransaction(anyString(), anyString(), anyList());
        verify(installmentRepository, times(1)).save(installment1);
    }

    @Test
    @DisplayName("Pay installment in full marks installment as PAID")
    void testFullInstallmentRepayment() {
        // Total required: totalAmount (1,100,000) + penalty (20,000) = 1,120,000
        BigDecimal fullAmount = new BigDecimal("1120000.00");
        RepaymentRequest request = new RepaymentRequest(sourceAccount.getId(), fullAmount);

        when(loanRepository.findByIdForUpdate(loan.getId())).thenReturn(Optional.of(loan));
        when(installmentRepository.findByLoanIdAndInstallmentNumberForUpdate(loan.getId(), 1))
                .thenReturn(Optional.of(installment1));
        when(accountRepository.findByIdForUpdate(sourceAccount.getId())).thenReturn(Optional.of(sourceAccount));
        when(repaymentRepository.findByInstallmentIdOrderByPaidAtDesc(installment1.getId())).thenReturn(Collections.emptyList());

        when(repaymentRepository.save(any(LoanRepayment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(installmentRepository.findByLoanIdOrderByInstallmentNumberAsc(loan.getId()))
                .thenReturn(List.of(installment1, installment2));

        RepaymentResponse response = loanPaymentService.payInstallment(loan.getId(), 1, request);

        assertThat(response).isNotNull();
        assertThat(response.penaltyPaid()).isEqualByComparingTo("20000.00");
        assertThat(response.interestPaid()).isEqualByComparingTo("100000.00");
        assertThat(response.principalPaid()).isEqualByComparingTo("1000000.00");
        assertThat(installment1.getStatus()).isEqualTo(LoanInstallment.InstallmentStatus.PAID);
        assertThat(installment1.getPaidAt()).isNotNull();
        assertThat(loan.getStatus()).isEqualTo(Loan.LoanStatus.ACTIVE); // Installment 2 is still pending
    }

    @Test
    @DisplayName("Paying final installment closes the loan")
    void testFinalInstallmentClosesLoan() {
        installment1.setStatus(LoanInstallment.InstallmentStatus.PAID);
        BigDecimal fullAmountInst2 = new BigDecimal("1100000.00");
        RepaymentRequest request = new RepaymentRequest(sourceAccount.getId(), fullAmountInst2);

        when(loanRepository.findByIdForUpdate(loan.getId())).thenReturn(Optional.of(loan));
        when(installmentRepository.findByLoanIdAndInstallmentNumberForUpdate(loan.getId(), 2))
                .thenReturn(Optional.of(installment2));
        when(accountRepository.findByIdForUpdate(sourceAccount.getId())).thenReturn(Optional.of(sourceAccount));
        when(repaymentRepository.findByInstallmentIdOrderByPaidAtDesc(installment2.getId())).thenReturn(Collections.emptyList());

        when(repaymentRepository.save(any(LoanRepayment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(installmentRepository.findByLoanIdOrderByInstallmentNumberAsc(loan.getId()))
                .thenReturn(List.of(installment1, installment2));

        loanPaymentService.payInstallment(loan.getId(), 2, request);

        assertThat(installment2.getStatus()).isEqualTo(LoanInstallment.InstallmentStatus.PAID);
        assertThat(loan.getStatus()).isEqualTo(Loan.LoanStatus.CLOSED);
        verify(loanRepository, times(1)).save(loan);
    }

    @Test
    @DisplayName("Should throw exception if source account has insufficient funds")
    void testInsufficientFundsThrowsException() {
        sourceAccount.setBalance(new BigDecimal("500.00"));
        RepaymentRequest request = new RepaymentRequest(sourceAccount.getId(), new BigDecimal("10000.00"));

        when(loanRepository.findByIdForUpdate(loan.getId())).thenReturn(Optional.of(loan));
        when(installmentRepository.findByLoanIdAndInstallmentNumberForUpdate(loan.getId(), 1))
                .thenReturn(Optional.of(installment1));
        when(accountRepository.findByIdForUpdate(sourceAccount.getId())).thenReturn(Optional.of(sourceAccount));

        assertThatThrownBy(() -> loanPaymentService.payInstallment(loan.getId(), 1, request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insufficient funds");
    }

    @Test
    @DisplayName("Should throw exception if repayment amount exceeds remaining balance")
    void testPaymentAmountExceedsRemainingDuesThrowsException() {
        BigDecimal overAmount = new BigDecimal("1500000.00"); // Dues are 1,120,000
        RepaymentRequest request = new RepaymentRequest(sourceAccount.getId(), overAmount);

        when(loanRepository.findByIdForUpdate(loan.getId())).thenReturn(Optional.of(loan));
        when(installmentRepository.findByLoanIdAndInstallmentNumberForUpdate(loan.getId(), 1))
                .thenReturn(Optional.of(installment1));
        when(accountRepository.findByIdForUpdate(sourceAccount.getId())).thenReturn(Optional.of(sourceAccount));
        when(repaymentRepository.findByInstallmentIdOrderByPaidAtDesc(installment1.getId())).thenReturn(Collections.emptyList());

        assertThatThrownBy(() -> loanPaymentService.payInstallment(loan.getId(), 1, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exceeds total remaining dues");
    }

    @Test
    @DisplayName("Tracking: getInstallmentRepayments returns repayment history for installment")
    void testGetInstallmentRepayments() {
        LoanRepayment history = LoanRepayment.builder()
                .id(UUID.randomUUID())
                .loan(loan)
                .installment(installment1)
                .sourceAccount(sourceAccount)
                .amount(new BigDecimal("20000.00"))
                .principalPaid(BigDecimal.ZERO)
                .interestPaid(BigDecimal.ZERO)
                .penaltyPaid(new BigDecimal("20000.00"))
                .paymentReference("REF-12345")
                .paidAt(LocalDateTime.now())
                .build();

        when(installmentRepository.findByLoanIdAndInstallmentNumber(loan.getId(), 1))
                .thenReturn(Optional.of(installment1));
        when(repaymentRepository.findByInstallmentIdOrderByPaidAtDesc(installment1.getId()))
                .thenReturn(List.of(history));

        List<RepaymentResponse> responses = loanPaymentService.getInstallmentRepayments(loan.getId(), 1);

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).paymentReference()).isEqualTo("REF-12345");
        assertThat(responses.get(0).amount()).isEqualByComparingTo("20000.00");
    }
}
