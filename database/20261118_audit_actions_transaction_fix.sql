-- EMS 2026-11-18: Correct audit action CHECK after signup workflow updates.
-- Apply to EMS MAIN DATABASE (ems_db), public schema.
-- Back up the database before applying. Run once; safe to re-run.
-- This preserves every action allowed by the EXISTING check, and permits only
-- the three new registration workflow actions in addition.
-- No users, approvals or audit records are modified or deleted.

BEGIN;

DO $migration$
DECLARE
    old_expression text;
    new_actions text[] := ARRAY[
        'SIGNUP_RESUBMITTED',
        'SIGNUP_DELETED',
        'SIGNUP_APPROVED_WITHOUT_OTP'
    ];
    action_name text;
    new_check_sql text;
BEGIN
    SELECT pg_get_expr(c.conbin, c.conrelid)
    INTO old_expression
    FROM pg_constraint c
    JOIN pg_class t ON t.oid = c.conrelid
    JOIN pg_namespace n ON n.oid = t.relnamespace
    WHERE n.nspname = 'public'
      AND t.relname = 'audit_logs'
      AND c.conname = 'audit_logs_action_check'
      AND c.contype = 'c';

    IF old_expression IS NULL THEN
        RAISE EXCEPTION 'Constraint public.audit_logs.audit_logs_action_check is missing. Inspect the audit_logs schema before running this migration.';
    END IF;

    -- Idempotency: the replacement check already contains the three actions.
    IF old_expression LIKE '%SIGNUP_RESUBMITTED%'
       AND old_expression LIKE '%SIGNUP_DELETED%'
       AND old_expression LIKE '%SIGNUP_APPROVED_WITHOUT_OTP%'
    THEN
        RAISE NOTICE 'Audit action CHECK already includes the new actions.';
        RETURN;
    END IF;

    -- Reuse the old validated CHECK expression; do NOT drop its existing
    -- restrictions. We only expand the approved values by ORing new actions.
    new_check_sql := format(
        'ALTER TABLE public.audit_logs ADD CONSTRAINT audit_logs_action_check CHECK ((%s) OR action IN (%L, %L, %L))',
        old_expression,
        new_actions[1], new_actions[2], new_actions[3]
    );

    ALTER TABLE public.audit_logs DROP CONSTRAINT audit_logs_action_check;
    EXECUTE new_check_sql;

    RAISE NOTICE 'Added registration audit actions: %', array_to_string(new_actions, ', ');
END
$migration$;

COMMIT;

-- Verification: inspect effective PostgreSQL CHECK expression.
SELECT c.conname AS constraint_name, pg_get_constraintdef(c.oid) AS definition
FROM pg_constraint c
JOIN pg_class t ON t.oid = c.conrelid
JOIN pg_namespace n ON n.oid = t.relnamespace
WHERE n.nspname = 'public'
  AND t.relname = 'audit_logs'
  AND c.conname = 'audit_logs_action_check';
