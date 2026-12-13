-- Add RETRY, PROCESSED, and DEAD statuses
ALTER TABLE outbox_events DROP CONSTRAINT IF EXISTS chk_outbox_status;

ALTER TABLE outbox_events
    ADD CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING', 'PROCESSING', 'PROCESSED', 'RETRY', 'DEAD'));
