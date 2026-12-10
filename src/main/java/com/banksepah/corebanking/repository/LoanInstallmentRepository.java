package com.banksepah.corebanking.repository;

import com.banksepah.corebanking.domain.LoanInstallment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoanInstallmentRepository extends JpaRepository<LoanInstallment, UUID> {

    List<LoanInstallment> findByLoanIdOrderByInstallmentNumberAsc(UUID loanId);

    Optional<LoanInstallment> findByLoanIdAndInstallmentNumber(UUID loanId, Integer installmentNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT li FROM LoanInstallment li WHERE li.loan.id = :loanId AND li.installmentNumber = :installmentNumber")
    Optional<LoanInstallment> findByLoanIdAndInstallmentNumberForUpdate(
            @Param("loanId") UUID loanId,
            @Param("installmentNumber") Integer installmentNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT li FROM LoanInstallment li WHERE li.id = :id")
    Optional<LoanInstallment> findByIdForUpdate(@Param("id") UUID id);
}
