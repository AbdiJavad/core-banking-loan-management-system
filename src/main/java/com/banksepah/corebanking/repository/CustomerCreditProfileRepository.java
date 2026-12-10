package com.banksepah.corebanking.repository;

import com.banksepah.corebanking.domain.CustomerCreditProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CustomerCreditProfileRepository extends JpaRepository<CustomerCreditProfile, UUID> {
    Optional<CustomerCreditProfile> findByCustomerId(UUID customerId);
}
