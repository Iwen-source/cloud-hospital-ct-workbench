-- Rollback CT_WORKBENCH_SYNC index rows created by sync_all_ct_patients_to_clinical.sql.
-- Target database: clinical_db
-- This does not delete hospital medical_record/exam_order/imaging_study/dicom_file rows.

BEGIN;

UPDATE medical_record mr
SET chief_complaint = b.old_chief_complaint,
    present_illness = b.old_present_illness,
    diagnosis = b.old_diagnosis,
    proposal = b.old_proposal,
    ai_suggestion = b.old_ai_suggestion,
    updated_at = CURRENT_TIMESTAMP
FROM ct_sync_record_backup b
WHERE mr.record_id = b.record_id
  AND b.source = 'CT_WORKBENCH_SYNC';

UPDATE imaging_study s
SET file_path = b.old_file_path,
    study_path = b.old_study_path,
    updated_at = CURRENT_TIMESTAMP
FROM ct_sync_path_backup b
WHERE s.study_id = b.study_id
  AND b.source = 'CT_WORKBENCH_SYNC';

UPDATE ct_study st
SET study_path = b.old_ct_study_path,
    updated_at = CURRENT_TIMESTAMP
FROM ct_sync_path_backup b
WHERE st.hospital_order_id = (
    SELECT exam_order_id FROM imaging_study WHERE study_id = b.study_id
)
  AND b.source = 'CT_WORKBENCH_SYNC'
  AND b.old_ct_study_path IS NOT NULL;

UPDATE ct_series ser
SET series_path = b.old_series_path,
    updated_at = CURRENT_TIMESTAMP
FROM ct_sync_path_backup b
JOIN ct_study st ON st.hospital_order_id = (
    SELECT exam_order_id FROM imaging_study WHERE study_id = b.study_id
)
WHERE ser.study_id = st.study_id
  AND b.source = 'CT_WORKBENCH_SYNC'
  AND b.old_series_path IS NOT NULL;

UPDATE ct_image img
SET image_path = b.old_image_path
FROM ct_sync_path_backup b
JOIN ct_study st ON st.hospital_order_id = (
    SELECT exam_order_id FROM imaging_study WHERE study_id = b.study_id
)
JOIN ct_series ser ON ser.study_id = st.study_id
WHERE img.series_id = ser.series_id
  AND b.source = 'CT_WORKBENCH_SYNC'
  AND b.old_image_path IS NOT NULL;

DELETE FROM ct_image img
USING ct_series ser, ct_study st
WHERE img.series_id = ser.series_id
  AND ser.study_id = st.study_id
  AND st.data_source = 'HOSPITAL'
  AND st.study_uid LIKE 'HOSPITAL-STUDY-%';

DELETE FROM ct_series ser
USING ct_study st
WHERE ser.study_id = st.study_id
  AND st.data_source = 'HOSPITAL'
  AND st.study_uid LIKE 'HOSPITAL-STUDY-%';

DELETE FROM ct_study
WHERE data_source = 'HOSPITAL'
  AND study_uid LIKE 'HOSPITAL-STUDY-%';

DELETE FROM ct_patient p
WHERE p.source_type = 'HOSPITAL'
  AND p.case_number LIKE 'CTP-%'
  AND NOT EXISTS (SELECT 1 FROM ct_study st WHERE st.patient_id = p.patient_id)
  AND NOT EXISTS (SELECT 1 FROM ct_ai_analysis aa WHERE aa.patient_id = p.patient_id)
  AND NOT EXISTS (SELECT 1 FROM ct_medical_record mr WHERE mr.patient_id = p.patient_id)
  AND NOT EXISTS (SELECT 1 FROM ct_report r WHERE r.patient_id = p.patient_id);

DELETE FROM ct_sync_exception
WHERE source = 'CT_WORKBENCH_SYNC';

DELETE FROM ct_clinical_sync_audit
WHERE source = 'CT_WORKBENCH_SYNC';

DELETE FROM ct_sync_path_backup
WHERE source = 'CT_WORKBENCH_SYNC';

DELETE FROM ct_sync_record_backup
WHERE source = 'CT_WORKBENCH_SYNC';

COMMIT;
