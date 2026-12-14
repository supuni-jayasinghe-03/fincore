CREATE TABLE reconciliation_runs(
    id BIGSERIAL PRIMARY KEY,
    external_id UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    run_type VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'RUNNING',
    total_wallets INT NOT NULL DEFAULT 0,
    matched_count INT NOT NULL DEFAULT 0,
    mismatched_count INT NOT NULL DEFAULT 0,
    missing_count INT NOT NULL DEFAULT 0,
    unexpected_count INT NOT NULL DEFAULT 0,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP WITH TIME ZONE,

    CONSTRAINT chk_run_type CHECK (run_type IN ('FULL', 'WALLET', 'SCHEDULED')),
    CONSTRAINT chk_run_status CHECK (status IN ('RUNNING', 'COMPLETED', 'FAILED'))
);

CREATE TABLE reconciliation_results (
    id BIGSERIAL PRIMARY KEY,
    run_id BIGINT NOT NULL REFERENCES reconciliation_runs(id),
    wallet_id BIGINT NOT NULL REFERENCES wallets(id),
    wallet_external_id UUID NOT NULL,
    currency VARCHAR(3) NOT NULL,
    wallet_balance NUMERIC(19,4) NOT NULL,
    ledger_balance NUMERIC(19,4) NOT NULL,
    difference NUMERIC(19,4) NOT NULL,
    status VARCHAR (20) NOT NULL,
    details VARCHAR(1000),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_result_status CHECK (status IN ('MATCHED', 'MISMATCHED', 'MISSING_ENTRIES', 'UNEXPECTED_ENTRIES'))
);

CREATE INDEX idx_recon_runs_status ON reconciliation_runs(status);
CREATE INDEX idx_recon_runs_started ON reconciliation_runs(started_at);
CREATE INDEX idx_recon_results_run ON reconciliation_results(run_id);
CREATE INDEX idx_recon_results_status ON reconciliation_results(status);
CREATE INDEX idx_recon_results_wallet ON reconciliation_results(wallet_id);