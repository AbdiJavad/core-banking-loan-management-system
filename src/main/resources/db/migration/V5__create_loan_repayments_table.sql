-- 1. Alter loan_installments to add penalty_amount and support PARTIALLY_PAID
ALTER TABLE loan_installments
    ADD COLUMN penalty_amount NUMERIC(18, 2) NOT NULL DEFAULT 0.00;

ALTER TABLE loan_installments
    DROP CONSTRAINT IF EXISTS loan_installments_status_check;

ALTER TABLE loan_installments
    ADD CONSTRAINT loan_installments_status_check
    CHECK (status IN ('PENDING', 'PARTIALLY_PAID', 'PAID', 'OVERDUE'));

-- 2. Create loan_repayments table for tracking each payment event
CREATE TABLE loan_repayments (
    id UUID PRIMARY KEY,
    loan_id UUID NOT NULL,
    installment_id UUID NOT NULL,
    source_account_id UUID NOT NULL,
    amount NUMERIC(18, 2) NOT NULL,
    principal_paid NUMERIC(18, 2) NOT NULL,
    interest_paid NUMERIC(18, 2) NOT NULL,
    penalty_paid NUMERIC(18, 2) NOT NULL DEFAULT 0.00,
    payment_reference VARCHAR(64) NOT NULL UNIQUE,
    paid_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_loan_repayments_loan FOREIGN KEY (loan_id) REFERENCES loans(id),
    CONSTRAINT fk_loan_repayments_installment FOREIGN KEY (installment_id) REFERENCES loan_installments(id),
    CONSTRAINT fk_loan_repayments_account FOREIGN KEY (source_account_id) REFERENCES accounts(id)
);

CREATE INDEX idx_loan_repayments_loan_id ON loan_repayments(loan_id);
CREATE INDEX idx_loan_repayments_installment_id ON loan_repayments(installment_id);
