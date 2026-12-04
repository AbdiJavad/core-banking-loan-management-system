package com.banksepah.corebanking.repository;

import com.banksepah.corebanking.domain.LoanInstallment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LoanInstallmentRepository extends JpaRepository<LoanInstallment, UUID> {
    List<LoanInstallment> findByLoanIdOrderByInstallmentNumberAsc(UUID loanId);
}
