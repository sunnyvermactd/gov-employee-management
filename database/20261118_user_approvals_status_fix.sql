-- EMS registration deletion / reapplication fix (PostgreSQL)
-- Apply to the MAIN EMS database (ems_db), schema public.
-- Error addressed: SQLSTATE 23514 / user_approvals_status_check rejects DELETED.
-- This changes only the status CHECK; it does not delete or update user records.
-- Repeatable, and preserves all states already allowed by the current check.

BEGIN;

DO $migration$
DECLARE
    previous_check text;
    has_extended_check boolean;
BEGIN
    SELECT pg_get_expr(c.conbin, c.conrelid)
      INTO previous_check
      FROM pg_constraint c
     WHERE c.conrelid = 'public.user_approvals'::regclass
       AND c.conname = 'user_approvals_status_check'
       AND c.contype = 'c';

    SELECT EXISTS (
        SELECT 1
          FROM pg_constraint c
         WHERE c.conrelid = 'public.user_approvals'::regclass
           AND c.conname = 'chk_user_approvals_status_extended'
           AND c.contype = 'c'
    ) INTO has_extended_check;

    IF previous_check IS NOT NULL AND position('DELETED' in previous_check) > 0 THEN
        RAISE NOTICE 'user_approvals_status_check already mentions DELETED; no change made';
    ELSIF previous_check IS NOT NULL THEN
        -- Keep every previous allowed status and additionally accept DELETED.
        EXECUTE 'ALTER TABLE public.user_approvals DROP CONSTRAINT user_approvals_status_check';
        EXECUTE format(
            'ALTER TABLE public.user_approvals ADD CONSTRAINT user_approvals_status_check CHECK ((%s) OR status = %L)',
            previous_check, 'DELETED'
        );
        RAISE NOTICE 'Extended user_approvals_status_check to accept DELETED';
    ELSIF has_extended_check THEN
        RAISE NOTICE 'Existing extended status CHECK detected; no additional constraint needed';
    ELSE
        -- Default status values defined in ApprovalStatus.java in this project.
        ALTER TABLE public.user_approvals
            ADD CONSTRAINT user_approvals_status_check
            CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'DELETED'));
        RAISE NOTICE 'Created user_approvals_status_check with the four application statuses';
    END IF;
END
$migration$;

COMMIT;

-- Confirm the CHECK includes DELETED and inspect any other checks on the table.
SELECT c.conname AS constraint_name,
       pg_get_constraintdef(c.oid) AS definition
FROM pg_constraint c
WHERE c.conrelid = 'public.user_approvals'::regclass
  AND c.contype = 'c'
ORDER BY c.conname;

-- The application must still be tested by using Admin > Approvals > Delete.
-- A failed deletion is rolled back; retry Delete after applying this migration.
