-- Read-only diagnostics after applying the previous EMS transfer migrations.
-- Target: ems_db, schema public. No rows are changed.
-- The latest approved Service History row should contain the sanction/order number
-- and Transfer Order copy from the corresponding transfer request.
SELECT t.id AS transfer_id, t.employee_id, t.status,
       t.created_at AS submitted_at, t.requested_from_date AS creator_from_date,
       t.approved_from_date AS approver_final_from_date,
       t.sanction_number AS request_order_number,
       t.attachment_file_name AS request_order_copy,
       s.id AS history_id, s.from_date AS service_from_date,
       s.order_number AS service_order_number,
       s.order_copy_file_name AS service_order_copy,
       CASE WHEN t.status <> 'APPROVED' THEN 'NOT_APPROVED'
            WHEN s.id IS NULL THEN 'MISSING_HISTORY'
            WHEN s.order_number IS DISTINCT FROM t.sanction_number THEN 'ORDER_NUMBER_MISMATCH'
            WHEN s.order_copy_storage_key IS NULL THEN 'MISSING_SERVICE_ORDER_COPY'
            ELSE 'OK' END AS check_result
FROM public.employee_transfer_details t
LEFT JOIN public.employee_service_history s ON s.source_transfer_id = t.id
ORDER BY t.id DESC LIMIT 100;

SELECT t.id AS transfer_id, t.employee_id, t.sanction_number, a.document_type, a.file_name, a.storage_key
FROM public.employee_transfer_details t
LEFT JOIN public.employee_transfer_attachments a ON a.transfer_id=t.id
WHERE t.status IN ('PENDING','APPROVED')
ORDER BY t.id DESC, a.document_type;
