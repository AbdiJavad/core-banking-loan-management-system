-- 1. Update loans table status check constraint to include APPROVED and REJECTED
ALTER TABLE loans DROP CONSTRAINT IF EXISTS loans_status_check;
ALTER TABLE loans ADD CONSTRAINT loans_status_check
    CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'ACTIVE', 'CLOSED', 'DEFAULTED'));

-- 2. Customer Credit Profile Table
CREATE TABLE customer_credit_profiles (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    customer_id UUID NOT NULL UNIQUE REFERENCES customers(id) ON DELETE CASCADE,
    monthly_income NUMERIC(18, 2) NOT NULL CHECK (monthly_income >= 0),
    credit_score INTEGER NOT NULL CHECK (credit_score BETWEEN 300 AND 850),
    existing_debt_obligations NUMERIC(18, 2) NOT NULL DEFAULT 0.00 CHECK (existing_debt_obligations >= 0),
    has_active_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_credit_profiles_customer_id ON customer_credit_profiles(customer_id);

-- 3. Loan Risk Assessment Table
CREATE TABLE loan_risk_assessments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    loan_id UUID NOT NULL REFERENCES loans(id) ON DELETE CASCADE,
    calculated_score INTEGER NOT NULL CHECK (calculated_score BETWEEN 0 AND 100),
    debt_to_income_ratio NUMERIC(5, 2) NOT NULL,
    risk_grade VARCHAR(20) NOT NULL
        CHECK (risk_grade IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    system_recommendation VARCHAR(20) NOT NULL
        CHECK (system_recommendation IN ('APPROVE', 'REJECT', 'MANUAL_REVIEW')),
    assessment_notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_loan_risk_assessments_loan_id ON loan_risk_assessments(loan_id);
