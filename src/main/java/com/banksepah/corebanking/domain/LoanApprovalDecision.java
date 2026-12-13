package com.banksepah.corebanking.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "loan_approval_decisions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoanApprovalDecision {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loan_id", nullable = false)
    private Loan loan;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_action", nullable = false, length = 20)
    private DecisionAction decisionAction;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_role", nullable = false, length = 30)
    private DecisionRole decisionRole;

    @Column(name = "decided_by", nullable = false, length = 100)
    private String decidedBy;

    @Column(name = "decision_notes", columnDefinition = "TEXT")
    private String decisionNotes;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public enum DecisionAction {
        APPROVE,
        REJECT
    }

    public enum DecisionRole {
        LOAN_OFFICER,
        RISK_MANAGER,
        CREDIT_COMMITTEE
    }
}
