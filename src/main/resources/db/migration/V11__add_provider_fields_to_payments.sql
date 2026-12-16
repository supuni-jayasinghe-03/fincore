ALTER TABLE payments ADD COLUMN IF NOT EXISTS provider_reference VARCHAR(255);

CREATE INDEX idx_payments_provider_ref ON payments(provider_reference);