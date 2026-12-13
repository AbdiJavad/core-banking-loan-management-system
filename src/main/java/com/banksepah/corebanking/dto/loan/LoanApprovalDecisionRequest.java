package com.banksepah.corebanking.dto.loan;

import com.banksepah.corebanking.domain.LoanApprovalDecision.DecisionRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LoanApprovalDecisionRequest(
        @NotBlank(message = "DecidedBy is required")
        @Size(max = 100, message = "DecidedBy must not exceed 100 characters")
        String decidedBy,

        @NotNull(message = "DecisionRole is required")
        DecisionRole role,

        @Size(max = 2000, message = "Decision notes must not exceed 2000 characters")
        String decisionNotes
) {
}
