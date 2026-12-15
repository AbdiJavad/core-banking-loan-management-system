package com.banksepah.corebanking.repository;

import com.banksepah.corebanking.domain.Loan;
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
public interface LoanRepository extends JpaRepository<Loan, UUID> {
    List<Loan> findByCustomerId(UUID customerId);

    List<Loan> findByCustomerIdAndStatus(UUID customerId, Loan.LoanStatus status);

    boolean existsByCustomerIdAndStatus(UUID customerId, Loan.LoanStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM Loan l WHERE l.id = :loanId")
    Optional<Loan> findByIdForUpdate(@Param("loanId") UUID loanId);
}
