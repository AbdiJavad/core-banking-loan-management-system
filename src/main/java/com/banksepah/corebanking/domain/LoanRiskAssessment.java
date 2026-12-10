package com.banksepah.corebanking.domain;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "loan_risk_assessments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoanRiskAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loan_id", nullable = false)
    private Loan loan;

    @Column(name = "calculated_score", nullable = false)
    private Integer calculatedScore;

    @Column(name = "debt_to_income_ratio", nullable = false, precision = 5, scale = 2)
    private BigDecimal debtToIncomeRatio;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_grade", nullable = false, length = 20)
    private RiskGrade riskGrade;

    @Enumerated(EnumType.STRING)
    @Column(name = "system_recommendation", nullable = false, length = 20)
    private SystemRecommendation systemRecommendation;

    @Column(name = "assessment_notes", columnDefinition = "TEXT")
    private String assessmentNotes;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public enum RiskGrade {
        LOW,
        MEDIUM,
        HIGH,
        CRITICAL
    }

    public enum SystemRecommendation {
        APPROVE,
        REJECT,
        MANUAL_REVIEW
    }
}
