-- EMS | 19 Nov 2026 | Current Posting / Transfer History location optional
-- and longer Training Institute / Provider field.
-- Run once or rerun safely against ems_db after taking a backup.
BEGIN;

-- Preserve historical location values; allow all future history rows to omit Location.
ALTER TABLE IF EXISTS public.employee_service_history
    ALTER COLUMN location_id DROP NOT NULL;

-- Current model already uses VARCHAR(1000); this supports 100-character entries
-- even when an earlier deployment used a shorter database column.
ALTER TABLE IF EXISTS public.employee_trainings
    ALTER COLUMN training_institute TYPE VARCHAR(1000);

COMMIT;
