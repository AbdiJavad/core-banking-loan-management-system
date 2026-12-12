package com.banksepah.corebanking.repository;

import com.banksepah.corebanking.domain.LoanApprovalDecision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LoanApprovalDecisionRepository extends JpaRepository<LoanApprovalDecision, UUID> {
    List<LoanApprovalDecision> findByLoanIdOrderByCreatedAtDesc(UUID loanId);
}
