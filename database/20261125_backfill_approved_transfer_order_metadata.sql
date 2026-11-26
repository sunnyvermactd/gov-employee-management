-- EMS: Repair missing sanction / order copy metadata for ALREADY-APPROVED transfers.
-- BACKUP ems_db and uploads/employee-documents before running.
-- Prerequisites: run 20261123_sanction_service_documents_remarks.sql and
-- 20261125_repeat_transfer_from_dates.sql first if not already applied.
-- This migration changes only absent/blank metadata; existing order values are kept.
-- It does not manufacture missing physical files or infer unknown past dates.
BEGIN;

-- Newer typed attachments may exist while legacy transfer-level order-copy
-- metadata is NULL. Fill only missing legacy fields for compatibility.
UPDATE public.employee_transfer_details t
SET attachment_storage_key = a.storage_key,
    attachment_file_name = a.file_name,
    attachment_content_type = a.content_type,
    attachment_file_size = a.file_size
FROM public.employee_transfer_attachments a
WHERE a.transfer_id = t.id
  AND a.document_type = 'TRANSFER_ORDER'
  AND t.attachment_storage_key IS NULL;

-- Copy recorded request sanction/order number and order copy into the matching
-- service-history posting, without overwriting its existing valid data.
UPDATE public.employee_service_history h
SET order_number = COALESCE(NULLIF(BTRIM(h.order_number), ''), t.sanction_number),
    order_copy_storage_key = COALESCE(h.order_copy_storage_key, a.storage_key, t.attachment_storage_key),
    order_copy_file_name = COALESCE(h.order_copy_file_name, a.file_name, t.attachment_file_name),
    order_copy_content_type = COALESCE(h.order_copy_content_type, a.content_type, t.attachment_content_type),
    order_copy_file_size = COALESCE(h.order_copy_file_size, a.file_size, t.attachment_file_size)
FROM public.employee_transfer_details t
LEFT JOIN public.employee_transfer_attachments a
  ON a.transfer_id = t.id AND a.document_type = 'TRANSFER_ORDER'
WHERE h.source_transfer_id = t.id
  AND t.status = 'APPROVED'
  AND (h.order_number IS NULL OR BTRIM(h.order_number) = '' OR h.order_copy_storage_key IS NULL);

-- Make any previously uploaded typed transfer documents visible through the
-- service-history Documents list; do not duplicate/overwrite existing rows.
INSERT INTO public.employee_service_history_documents
    (service_history_id, document_type, storage_key, file_name, content_type, file_size)
SELECT h.id, a.document_type, a.storage_key, a.file_name, a.content_type, a.file_size
FROM public.employee_service_history h
JOIN public.employee_transfer_details t ON t.id = h.source_transfer_id
JOIN public.employee_transfer_attachments a ON a.transfer_id = t.id
WHERE t.status = 'APPROVED'
ON CONFLICT (service_history_id, document_type) DO NOTHING;

COMMIT;

-- Verify current rows after commit (see diagnostic SQL for a detailed report):
-- SELECT id, source_transfer_id, from_date, order_number, order_copy_file_name
-- FROM public.employee_service_history
-- WHERE source_transfer_id IS NOT NULL ORDER BY id DESC LIMIT 20;
