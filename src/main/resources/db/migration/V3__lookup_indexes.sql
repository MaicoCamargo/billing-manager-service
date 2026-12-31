-- Foreign keys are not indexed by Postgres. The billing status filter looks up the payments of a billing and the
-- latest status of each payment; without these it scans payment_status once per payment (seconds with a few hundred rows).
CREATE INDEX IF NOT EXISTS ix_payment_billing_id ON payment (billing_id);
CREATE INDEX IF NOT EXISTS ix_payment_status_payment_id ON payment_status (payment_id);
CREATE INDEX IF NOT EXISTS ix_billing_service_id ON billing (service_id);
