CREATE TABLE loan_approval_decisions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    loan_id UUID NOT NULL REFERENCES loans(id),
    decision_action VARCHAR(20) NOT NULL,
    decision_role VARCHAR(30) NOT NULL,
    decided_by VARCHAR(100) NOT NULL,
    decision_notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_loan_approval_decisions_loan_id ON loan_approval_decisions(loan_id);
