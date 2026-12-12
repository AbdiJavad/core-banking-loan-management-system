package com.banksepah.corebanking.dto.loan;

import com.banksepah.corebanking.domain.LoanApprovalDecision;
import com.banksepah.corebanking.domain.LoanApprovalDecision.DecisionAction;
import com.banksepah.corebanking.domain.LoanApprovalDecision.DecisionRole;

import java.time.LocalDateTime;
import java.util.UUID;

public record LoanApprovalDecisionResponse(
        UUID id,
        UUID loanId,
        DecisionAction action,
        DecisionRole role,
        String decidedBy,
        String decisionNotes,
        LocalDateTime decidedAt
) {
    public static LoanApprovalDecisionResponse fromEntity(LoanApprovalDecision decision) {
        return new LoanApprovalDecisionResponse(
                decision.getId(),
                decision.getLoan().getId(),
                decision.getDecisionAction(),
                decision.getDecisionRole(),
                decision.getDecidedBy(),
                decision.getDecisionNotes(),
                decision.getCreatedAt()
        );
    }
}
