package com.banksepah.corebanking.dto.risk;

import com.banksepah.corebanking.domain.LoanRiskAssessment;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record RiskAssessmentResponse(
        UUID id,
        UUID loanId,
        Integer calculatedScore,
        BigDecimal debtToIncomeRatio,
        String riskGrade,
        String systemRecommendation,
        String assessmentNotes,
        LocalDateTime createdAt
) {
    public static RiskAssessmentResponse fromEntity(LoanRiskAssessment entity) {
        return new RiskAssessmentResponse(
                entity.getId(),
                entity.getLoan().getId(),
                entity.getCalculatedScore(),
                entity.getDebtToIncomeRatio(),
                entity.getRiskGrade().name(),
                entity.getSystemRecommendation().name(),
                entity.getAssessmentNotes(),
                entity.getCreatedAt()
        );
    }
}
