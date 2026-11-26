-- EMS Employee Transfer Modify/Revert migration.
-- Back up ems_db before applying. Run against ems_db, not ems_auth_db.
-- Adds a separate reviewer modification message; preserves original creator remarks.
BEGIN;

ALTER TABLE public.employee_transfer_details
    ADD COLUMN IF NOT EXISTS revert_message varchar(1000);

-- Existing deployments may have a status CHECK created by a manual DDL script.
-- Extend only checks on the transfer-status column, preserving their original rules.
DO $$
DECLARE
    check_row RECORD;
BEGIN
    FOR check_row IN
        SELECT c.conname, pg_get_expr(c.conbin, c.conrelid) AS expression
        FROM pg_constraint c
        WHERE c.conrelid = 'public.employee_transfer_details'::regclass
          AND c.contype = 'c'
          AND cardinality(c.conkey) = 1 -- Only status-specific checks; do not weaken other rules
          AND EXISTS (
             SELECT 1 FROM pg_attribute a
             WHERE a.attrelid = c.conrelid
               AND a.attname = 'status'
               AND a.attnum = ANY(c.conkey)
          )
    LOOP
        IF check_row.expression NOT ILIKE '%REVERTED%' THEN
            EXECUTE format('ALTER TABLE public.employee_transfer_details DROP CONSTRAINT %I', check_row.conname);
            EXECUTE format(
              'ALTER TABLE public.employee_transfer_details ADD CONSTRAINT %I CHECK ((%s) OR status = %L)',
              check_row.conname, check_row.expression, 'REVERTED'
            );
            RAISE NOTICE 'Extended status check constraint % to accept REVERTED', check_row.conname;
        END IF;
    END LOOP;
END $$;

COMMIT;

-- Verification (run after COMMIT):
-- SELECT column_name, data_type FROM information_schema.columns
-- WHERE table_schema='public' AND table_name='employee_transfer_details'
--   AND column_name='revert_message';
-- SELECT conname, pg_get_constraintdef(oid) FROM pg_constraint
-- WHERE conrelid='public.employee_transfer_details'::regclass AND contype='c';
