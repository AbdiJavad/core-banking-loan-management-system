package com.banksepah.corebanking.service;

import com.banksepah.corebanking.domain.Customer;
import com.banksepah.corebanking.domain.CustomerCreditProfile;
import com.banksepah.corebanking.domain.Loan;
import com.banksepah.corebanking.domain.LoanInstallment;
import com.banksepah.corebanking.domain.LoanRiskAssessment;
import com.banksepah.corebanking.dto.risk.CreditProfileRequest;
import com.banksepah.corebanking.dto.risk.CreditProfileResponse;
import com.banksepah.corebanking.dto.risk.CustomerCreditSummaryResponse;
import com.banksepah.corebanking.dto.risk.RiskAssessmentResponse;
import com.banksepah.corebanking.repository.CustomerCreditProfileRepository;
import com.banksepah.corebanking.repository.CustomerRepository;
import com.banksepah.corebanking.repository.LoanInstallmentRepository;
import com.banksepah.corebanking.repository.LoanRepository;
import com.banksepah.corebanking.repository.LoanRiskAssessmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CreditRiskService {

    private final CustomerCreditProfileRepository creditProfileRepository;
    private final LoanRiskAssessmentRepository riskAssessmentRepository;
    private final CustomerRepository customerRepository;
    private final LoanRepository loanRepository;
    private final LoanInstallmentRepository loanInstallmentRepository;

    @Transactional
    public CreditProfileResponse createOrUpdateProfile(CreditProfileRequest request) {
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new IllegalArgumentException("Customer not found: " + request.customerId()));

        CustomerCreditProfile profile = creditProfileRepository.findByCustomerId(customer.getId())
                .orElseGet(() -> CustomerCreditProfile.builder().customer(customer).build());

        profile.setMonthlyIncome(request.monthlyIncome());
        profile.setCreditScore(request.creditScore());
        profile.setExistingDebtObligations(
                request.existingDebtObligations() != null ? request.existingDebtObligations() : BigDecimal.ZERO
        );
        profile.setHasActiveDefault(
                request.hasActiveDefault() != null ? request.hasActiveDefault() : false
        );

        CustomerCreditProfile saved = creditProfileRepository.save(profile);
        return CreditProfileResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public CreditProfileResponse getProfileByCustomerId(UUID customerId) {
        CustomerCreditProfile profile = creditProfileRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Credit profile not found for customer: " + customerId));
        return CreditProfileResponse.fromEntity(profile);
    }

    @Transactional
    public CreditProfileResponse syncAndRefreshCreditProfile(UUID customerId) {
        CustomerCreditProfile profile = creditProfileRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Credit profile not found for customer: " + customerId));

        List<Loan> activeLoans = loanRepository.findByCustomerIdAndStatus(customerId, Loan.LoanStatus.ACTIVE);
        BigDecimal totalActiveMonthlyInstallments = activeLoans.stream()
                .map(loan -> calculateEmi(loan.getPrincipalAmount(), loan.getInterestRate(), loan.getTermMonths()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        boolean hasDefaultedLoan = loanRepository.existsByCustomerIdAndStatus(customerId, Loan.LoanStatus.DEFAULTED);
        long overdueCount = loanInstallmentRepository.countByCustomerIdAndStatus(customerId, LoanInstallment.InstallmentStatus.OVERDUE);

        profile.setExistingDebtObligations(totalActiveMonthlyInstallments);
        profile.setHasActiveDefault(hasDefaultedLoan || overdueCount > 0);

        CustomerCreditProfile updated = creditProfileRepository.save(profile);
        return CreditProfileResponse.fromEntity(updated);
    }

    @Transactional(readOnly = true)
    public CustomerCreditSummaryResponse getCustomerCreditSummary(UUID customerId) {
        CustomerCreditProfile profile = creditProfileRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Credit profile not found for customer: " + customerId));

        List<Loan> activeLoans = loanRepository.findByCustomerIdAndStatus(customerId, Loan.LoanStatus.ACTIVE);
        BigDecimal totalOutstanding = activeLoans.stream()
                .map(Loan::getPrincipalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalMonthlyObligations = activeLoans.stream()
                .map(loan -> calculateEmi(loan.getPrincipalAmount(), loan.getInterestRate(), loan.getTermMonths()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long overdueCount = loanInstallmentRepository.countByCustomerIdAndStatus(customerId, LoanInstallment.InstallmentStatus.OVERDUE);

        BigDecimal dti;
        if (profile.getMonthlyIncome().compareTo(BigDecimal.ZERO) == 0) {
            dti = BigDecimal.valueOf(100.00);
        } else {
            dti = totalMonthlyObligations.multiply(BigDecimal.valueOf(100))
                    .divide(profile.getMonthlyIncome(), 2, RoundingMode.HALF_EVEN);
        }

        String riskTier;
        if (Boolean.TRUE.equals(profile.getHasActiveDefault()) || overdueCount > 0 || dti.compareTo(BigDecimal.valueOf(50.00)) > 0) {
            riskTier = "CRITICAL / HIGH RISK";
        } else if (profile.getCreditScore() >= 720 && dti.compareTo(BigDecimal.valueOf(35.00)) <= 0) {
            riskTier = "PRIME / LOW RISK";
        } else if (profile.getCreditScore() >= 620 && dti.compareTo(BigDecimal.valueOf(45.00)) <= 0) {
            riskTier = "NEAR PRIME / MEDIUM RISK";
        } else {
            riskTier = "SUBPRIME / HIGH RISK";
        }

        return new CustomerCreditSummaryResponse(
                customerId,
                profile.getCreditScore(),
                profile.getMonthlyIncome(),
                profile.getExistingDebtObligations(),
                dti,
                profile.getHasActiveDefault(),
                activeLoans.size(),
                totalOutstanding,
                totalMonthlyObligations,
                overdueCount,
                riskTier,
                LocalDateTime.now()
        );
    }

    @Transactional
    public RiskAssessmentResponse assessLoanRisk(UUID loanId) {
        Loan loan = loanRepository.findByIdForUpdate(loanId)
                .orElseThrow(() -> new IllegalArgumentException("Loan not found: " + loanId));

        CustomerCreditProfile profile = creditProfileRepository.findByCustomerId(loan.getCustomer().getId())
                .orElseThrow(() -> new IllegalStateException("Customer has no credit profile. Create profile first: " + loan.getCustomer().getId()));

        BigDecimal monthlyEmi = calculateEmi(loan.getPrincipalAmount(), loan.getInterestRate(), loan.getTermMonths());
        BigDecimal totalMonthlyDebt = profile.getExistingDebtObligations().add(monthlyEmi);

        // Calculate DTI
        BigDecimal dti;
        if (profile.getMonthlyIncome().compareTo(BigDecimal.ZERO) == 0) {
            dti = BigDecimal.valueOf(100.00);
        } else {
            dti = totalMonthlyDebt.multiply(BigDecimal.valueOf(100))
                    .divide(profile.getMonthlyIncome(), 2, RoundingMode.HALF_EVEN);
        }

        // Evaluate Knockout Rules
        if (Boolean.TRUE.equals(profile.getHasActiveDefault())) {
            LoanRiskAssessment rejectedAssessment = LoanRiskAssessment.builder()
                    .loan(loan)
                    .calculatedScore(0)
                    .debtToIncomeRatio(dti)
                    .riskGrade(LoanRiskAssessment.RiskGrade.CRITICAL)
                    .systemRecommendation(LoanRiskAssessment.SystemRecommendation.REJECT)
                    .assessmentNotes("Knockout: Customer has active defaults or delinquencies on record.")
                    .build();
            return RiskAssessmentResponse.fromEntity(riskAssessmentRepository.save(rejectedAssessment));
        }

        if (dti.compareTo(BigDecimal.valueOf(50.00)) > 0) {
            LoanRiskAssessment rejectedAssessment = LoanRiskAssessment.builder()
                    .loan(loan)
                    .calculatedScore(20)
                    .debtToIncomeRatio(dti)
                    .riskGrade(LoanRiskAssessment.RiskGrade.HIGH)
                    .systemRecommendation(LoanRiskAssessment.SystemRecommendation.REJECT)
                    .assessmentNotes(String.format("Knockout: DTI exceeds 50.00%% threshold (Calculated: %s%%).", dti))
                    .build();
            return RiskAssessmentResponse.fromEntity(riskAssessmentRepository.save(rejectedAssessment));
        }

        // Scoring Algorithm (0 - 100)
        // 1. Credit Score Component (0 - 60)
        double scoreFraction = (double) (profile.getCreditScore() - 300) / 550.0;
        int scorePoints = (int) Math.round(scoreFraction * 60.0);

        // 2. DTI Component (0 - 40)
        int dtiPoints;
        if (dti.compareTo(BigDecimal.valueOf(20.00)) <= 0) {
            dtiPoints = 40;
        } else if (dti.compareTo(BigDecimal.valueOf(35.00)) <= 0) {
            dtiPoints = 30;
        } else if (dti.compareTo(BigDecimal.valueOf(45.00)) <= 0) {
            dtiPoints = 15;
        } else {
            dtiPoints = 5;
        }

        int finalScore = Math.min(100, Math.max(0, scorePoints + dtiPoints));

        // Determine Grade & Recommendation
        LoanRiskAssessment.RiskGrade grade;
        LoanRiskAssessment.SystemRecommendation recommendation;
        StringBuilder notes = new StringBuilder();
        notes.append(String.format("Calculated DTI: %s%%. Score Component: %d/60, DTI Component: %d/40. ", dti, scorePoints, dtiPoints));

        if (finalScore >= 75) {
            grade = LoanRiskAssessment.RiskGrade.LOW;
            recommendation = LoanRiskAssessment.SystemRecommendation.APPROVE;
            notes.append("Low risk: credit profile and debt service coverage are solid.");
        } else if (finalScore >= 50) {
            grade = LoanRiskAssessment.RiskGrade.MEDIUM;
            recommendation = LoanRiskAssessment.SystemRecommendation.MANUAL_REVIEW;
            notes.append("Moderate risk: requires manual underwriter review.");
        } else if (finalScore >= 35) {
            grade = LoanRiskAssessment.RiskGrade.HIGH;
            recommendation = LoanRiskAssessment.SystemRecommendation.REJECT;
            notes.append("High risk: score below standard approval criteria.");
        } else {
            grade = LoanRiskAssessment.RiskGrade.CRITICAL;
            recommendation = LoanRiskAssessment.SystemRecommendation.REJECT;
            notes.append("Critical risk: insufficient credit quality.");
        }

        LoanRiskAssessment assessment = LoanRiskAssessment.builder()
                .loan(loan)
                .calculatedScore(finalScore)
                .debtToIncomeRatio(dti)
                .riskGrade(grade)
                .systemRecommendation(recommendation)
                .assessmentNotes(notes.toString())
                .build();

        return RiskAssessmentResponse.fromEntity(riskAssessmentRepository.save(assessment));
    }

    @Transactional(readOnly = true)
    public List<RiskAssessmentResponse> getAssessmentsForLoan(UUID loanId) {
        return riskAssessmentRepository.findByLoanIdOrderByCreatedAtDesc(loanId)
                .stream()
                .map(RiskAssessmentResponse::fromEntity)
                .toList();
    }

    private BigDecimal calculateEmi(BigDecimal principal, BigDecimal annualRate, int termMonths) {
        MathContext mc = MathContext.DECIMAL128;
        BigDecimal monthlyRate = annualRate
                .divide(BigDecimal.valueOf(100), mc)
                .divide(BigDecimal.valueOf(12), mc);

        if (monthlyRate.compareTo(BigDecimal.ZERO) == 0) {
            return principal.divide(BigDecimal.valueOf(termMonths), 2, RoundingMode.HALF_EVEN);
        }

        BigDecimal onePlusRToN = monthlyRate.add(BigDecimal.ONE).pow(termMonths, mc);
        BigDecimal numerator = principal.multiply(monthlyRate, mc).multiply(onePlusRToN, mc);
        BigDecimal denominator = onePlusRToN.subtract(BigDecimal.ONE, mc);
        return numerator.divide(denominator, 2, RoundingMode.HALF_EVEN);
    }
}
