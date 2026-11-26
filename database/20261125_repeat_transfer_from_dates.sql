-- Employee Transfer: allow subsequent transfers after an APPROVED request and
-- record the dates proposed by the Creator and finalized by the Approver.
-- Run against ems_db after a backup and before deploying the new JAR.
-- No prior employee transfer or Service History rows are deleted or modified.

BEGIN;

ALTER TABLE public.employee_transfer_details
    ADD COLUMN IF NOT EXISTS requested_from_date DATE;

ALTER TABLE public.employee_transfer_details
    ADD COLUMN IF NOT EXISTS approved_from_date DATE;

COMMIT;

-- Optional verification:
-- SELECT id, employee_id, status, created_at, requested_from_date,
--        approved_from_date
-- FROM public.employee_transfer_details
-- ORDER BY id DESC LIMIT 20;
-- Historical rows retain NULL in these new fields because the original chosen
-- dates are unknown. The application falls back to created_at::date for older
-- pending requests with no recorded requested_from_date.
