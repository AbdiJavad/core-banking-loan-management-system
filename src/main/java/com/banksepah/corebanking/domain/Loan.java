package com.banksepah.corebanking.domain;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "loans")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account; // Disbursed to this account

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal principalAmount; // مبلغ اصلی وام

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal interestRate; // نرخ سود سالانه (مثلاً 18.00)

    @Column(nullable = false)
    private Integer termMonths; // مدت بازپرداخت به ماه

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LoanStatus status; // PENDING, ACTIVE, CLOSED, DEFAULTED

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = LoanStatus.PENDING;
        }
    }

    public enum LoanStatus {
        PENDING,
        ACTIVE,
        CLOSED,
        DEFAULTED
    }
}
