-- RUN ON THE MAIN EMS DATABASE (ems_db), NOT THE SEPARATE ems_auth_db.
-- Back up ems_db and ems_auth_db before deploying.
-- Safe to run multiple times. Existing approval history is preserved.
BEGIN;

ALTER TABLE public.user_approvals
    ADD COLUMN IF NOT EXISTS otp_bypassed BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE public.user_approvals
    ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP WITHOUT TIME ZONE;

UPDATE public.user_approvals
SET submitted_at = COALESCE(submitted_at, created_at, CURRENT_TIMESTAMP)
WHERE submitted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_user_approvals_submitted_at
    ON public.user_approvals (submitted_at DESC);

-- Some Hibernate-created schemas have a CHECK constraint listing exactly
-- PENDING, APPROVED and REJECTED. Replace those status constraints so that
-- DELETED is valid. Leave unrelated constraints untouched.
DO $$
DECLARE constraint_row RECORD;
BEGIN
    FOR constraint_row IN
        SELECT con.conname
        FROM pg_constraint con
        JOIN pg_class rel ON rel.oid = con.conrelid
        JOIN pg_namespace ns ON ns.oid = rel.relnamespace
        WHERE ns.nspname = 'public'
          AND rel.relname = 'user_approvals'
          AND con.contype = 'c'
          AND pg_get_constraintdef(con.oid) ILIKE '%status%'
          AND pg_get_constraintdef(con.oid) ILIKE '%PENDING%'
          AND pg_get_constraintdef(con.oid) ILIKE '%APPROVED%'
          AND pg_get_constraintdef(con.oid) ILIKE '%REJECTED%'
          AND pg_get_constraintdef(con.oid) NOT ILIKE '%DELETED%'
    LOOP
        EXECUTE format('ALTER TABLE public.user_approvals DROP CONSTRAINT %I', constraint_row.conname);
    END LOOP;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint con
        JOIN pg_class rel ON rel.oid = con.conrelid
        JOIN pg_namespace ns ON ns.oid = rel.relnamespace
        WHERE ns.nspname = 'public'
          AND rel.relname = 'user_approvals'
          AND con.conname = 'chk_user_approvals_status_extended'
    ) THEN
        ALTER TABLE public.user_approvals
            ADD CONSTRAINT chk_user_approvals_status_extended
            CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'DELETED'));
    END IF;
END $$;

COMMIT;

-- DELETED is stored as a VARCHAR status; the check constraint above is updated
-- for Hibernate-generated VARCHAR enum columns. Native PostgreSQL enum types
-- are not used by the supplied UserApproval entity.
-- Legacy hard-deleted approvals need no SQL data repair: the signup service
-- recognizes disabled orphaned users and recreates their PENDING approval.
