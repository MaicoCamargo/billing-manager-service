-- Payment gets a public code (P + 7 chars); clients use it instead of the database id.
-- Run once on EACH tenant database BEFORE deploying this version (ddl-auto is none in production).
BEGIN;

ALTER TABLE payment ADD COLUMN IF NOT EXISTS code varchar(8);

-- Backfill old rows. The loop re-rolls any code that is taken, so the unique index below cannot fail.
DO $$
DECLARE
    r record;
    candidate text;
    alphabet constant text := 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';
BEGIN
    FOR r IN SELECT id FROM payment WHERE code IS NULL LOOP
        LOOP
            candidate := 'P';
            FOR i IN 1..7 LOOP
                candidate := candidate || substr(alphabet, 1 + floor(random() * length(alphabet))::int, 1);
            END LOOP;
            EXIT WHEN NOT EXISTS (SELECT 1 FROM payment WHERE code = candidate);
        END LOOP;
        UPDATE payment SET code = candidate WHERE id = r.id;
    END LOOP;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS ux_payment_code ON payment (code);

-- Billing code was only unique when Hibernate created the table with ddl-auto=update; make sure it is.
CREATE UNIQUE INDEX IF NOT EXISTS ux_billing_code ON billing (code);

COMMIT;
