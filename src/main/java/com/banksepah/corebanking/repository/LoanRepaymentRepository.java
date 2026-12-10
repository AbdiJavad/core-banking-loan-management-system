package com.banksepah.corebanking.repository;

import com.banksepah.corebanking.domain.LoanRepayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LoanRepaymentRepository extends JpaRepository<LoanRepayment, UUID> {
    List<LoanRepayment> findByLoanIdOrderByPaidAtDesc(UUID loanId);
    List<LoanRepayment> findByInstallmentIdOrderByPaidAtDesc(UUID installmentId);
}
