-- EMS / ems_db (PostgreSQL). Back up your database before running this script.
-- Additive and safe to re-run: preserves current child names and name_order.
-- Existing children will initially have a NULL child_dob until updated.
BEGIN;
CREATE TABLE IF NOT EXISTS public.employee_son_names (
  employee_id BIGINT NOT NULL REFERENCES public.employee_profiles(id) ON DELETE CASCADE,
  name_order INTEGER NOT NULL,
  child_name VARCHAR(100),
  child_dob DATE,
  PRIMARY KEY (employee_id, name_order)
);
CREATE TABLE IF NOT EXISTS public.employee_daughter_names (
  employee_id BIGINT NOT NULL REFERENCES public.employee_profiles(id) ON DELETE CASCADE,
  name_order INTEGER NOT NULL,
  child_name VARCHAR(100),
  child_dob DATE,
  PRIMARY KEY (employee_id, name_order)
);
ALTER TABLE public.employee_son_names ADD COLUMN IF NOT EXISTS child_dob DATE;
ALTER TABLE public.employee_daughter_names ADD COLUMN IF NOT EXISTS child_dob DATE;
COMMIT;

-- Verify:
-- SELECT employee_id, name_order, child_name, child_dob FROM public.employee_son_names ORDER BY employee_id, name_order;
-- SELECT employee_id, name_order, child_name, child_dob FROM public.employee_daughter_names ORDER BY employee_id, name_order;
