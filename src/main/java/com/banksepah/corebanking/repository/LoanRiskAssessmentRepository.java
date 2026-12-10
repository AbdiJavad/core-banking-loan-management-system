package com.banksepah.corebanking.repository;

import com.banksepah.corebanking.domain.LoanRiskAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoanRiskAssessmentRepository extends JpaRepository<LoanRiskAssessment, UUID> {
    List<LoanRiskAssessment> findByLoanIdOrderByCreatedAtDesc(UUID loanId);
    Optional<LoanRiskAssessment> findFirstByLoanIdOrderByCreatedAtDesc(UUID loanId);
}
