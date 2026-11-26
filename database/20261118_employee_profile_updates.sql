-- PostgreSQL - run against ems_db.  Additive; leaves legacy Aadhaar values untouched.
-- Take a database backup first. Existing column `aadhaar_number` MUST NOT be copied to `gpf_number`.
BEGIN;
ALTER TABLE public.employee_profiles ADD COLUMN IF NOT EXISTS marital_status VARCHAR(20);
ALTER TABLE public.employee_profiles ADD COLUMN IF NOT EXISTS gpf_number VARCHAR(100);
ALTER TABLE public.employee_profiles ADD COLUMN IF NOT EXISTS additional_address_type VARCHAR(20);
ALTER TABLE public.employee_profiles ADD COLUMN IF NOT EXISTS additional_address VARCHAR(255);
ALTER TABLE public.employee_profiles ADD COLUMN IF NOT EXISTS additional_state VARCHAR(100);
ALTER TABLE public.employee_profiles ADD COLUMN IF NOT EXISTS additional_district VARCHAR(100);
ALTER TABLE public.employee_profiles ADD COLUMN IF NOT EXISTS additional_pin_code VARCHAR(10);
CREATE TABLE IF NOT EXISTS public.employee_son_names (
  employee_id BIGINT NOT NULL REFERENCES public.employee_profiles(id) ON DELETE CASCADE,
  name_order INTEGER NOT NULL,
  child_name VARCHAR(100),
  PRIMARY KEY (employee_id, name_order)
);
CREATE TABLE IF NOT EXISTS public.employee_daughter_names (
  employee_id BIGINT NOT NULL REFERENCES public.employee_profiles(id) ON DELETE CASCADE,
  name_order INTEGER NOT NULL,
  child_name VARCHAR(100),
  PRIMARY KEY (employee_id, name_order)
);
ALTER TABLE public.employee_qualifications ALTER COLUMN qualification_name TYPE VARCHAR(1000);
ALTER TABLE public.employee_qualifications ALTER COLUMN qualification_type TYPE VARCHAR(1000);
ALTER TABLE public.employee_qualifications ALTER COLUMN specialization TYPE VARCHAR(1000);
ALTER TABLE public.employee_qualifications ALTER COLUMN board_university TYPE VARCHAR(1000);
ALTER TABLE public.employee_qualifications ALTER COLUMN grade TYPE VARCHAR(1000);
ALTER TABLE public.employee_qualifications ALTER COLUMN roll_number TYPE VARCHAR(1000);
ALTER TABLE public.employee_trainings ALTER COLUMN training_name TYPE VARCHAR(1000);
ALTER TABLE public.employee_trainings ALTER COLUMN training_type TYPE VARCHAR(1000);
ALTER TABLE public.employee_trainings ALTER COLUMN training_institute TYPE VARCHAR(1000);
ALTER TABLE public.employee_trainings ALTER COLUMN certificate_number TYPE VARCHAR(1000);
COMMIT;
