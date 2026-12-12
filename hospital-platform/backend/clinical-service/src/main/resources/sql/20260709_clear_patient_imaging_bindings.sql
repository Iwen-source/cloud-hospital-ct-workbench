-- Clear CT workbench bindings between hospital patients/medical records and image studies.
-- This script is idempotent and only removes database indexes/relations.
-- It never deletes or moves local files under ct_data, and does not delete patients, appointments, doctors or medical records.

CREATE TEMP TABLE IF NOT EXISTS tmp_clear_patient_imaging_studies AS
SELECT study_id, exam_order_id, patient_id
FROM imaging_study;

CREATE TEMP TABLE IF NOT EXISTS tmp_clear_patient_imaging_orders AS
SELECT DISTINCT exam_order_id
FROM tmp_clear_patient_imaging_studies
WHERE exam_order_id IS NOT NULL;

-- Remove CT workbench AI/report data that is directly tied to hospital imaging studies.
DELETE FROM ai_message
WHERE study_id IN (SELECT study_id FROM tmp_clear_patient_imaging_studies)
   OR session_id IN (
       SELECT session_id
       FROM ai_session
       WHERE study_id IN (SELECT study_id FROM tmp_clear_patient_imaging_studies)
   );

DELETE FROM ai_session
WHERE study_id IN (SELECT study_id FROM tmp_clear_patient_imaging_studies);

DELETE FROM ai_report
WHERE study_id IN (SELECT study_id FROM tmp_clear_patient_imaging_studies);

-- Remove per-file metadata and study indexes. Local DICOM/NIfTI files remain untouched.
DELETE FROM dicom_file
WHERE study_id IN (SELECT study_id FROM tmp_clear_patient_imaging_studies);

DELETE FROM imaging_study
WHERE study_id IN (SELECT study_id FROM tmp_clear_patient_imaging_studies);

-- Keep exam_order rows, but make them no longer look like completed image bindings.
UPDATE exam_order
SET status = CASE WHEN status = 'COMPLETED' THEN 'ORDERED' ELSE status END,
    result_summary = NULL,
    result_employee_id = NULL,
    result_time = NULL,
    remark = NULL
WHERE exam_order_id IN (SELECT exam_order_id FROM tmp_clear_patient_imaging_orders);

-- Clear hospital-linked CT workbench mirror tables if they exist.
DO $$
BEGIN
    IF to_regclass('public.ct_ai_message') IS NOT NULL THEN
        DELETE FROM ct_ai_message
        WHERE study_id IN (
            SELECT study_id FROM ct_study WHERE hospital_record_id IS NOT NULL OR hospital_order_id IS NOT NULL OR hospital_patient_id IS NOT NULL
        )
        OR analysis_id IN (
            SELECT analysis_id
            FROM ct_ai_analysis
            WHERE study_id IN (
                SELECT study_id FROM ct_study WHERE hospital_record_id IS NOT NULL OR hospital_order_id IS NOT NULL OR hospital_patient_id IS NOT NULL
            )
        );
    END IF;

    IF to_regclass('public.ct_ai_analysis') IS NOT NULL THEN
        DELETE FROM ct_ai_analysis
        WHERE study_id IN (
            SELECT study_id FROM ct_study WHERE hospital_record_id IS NOT NULL OR hospital_order_id IS NOT NULL OR hospital_patient_id IS NOT NULL
        )
           OR hospital_patient_id IS NOT NULL
           OR hospital_doctor_id IS NOT NULL;
    END IF;

    IF to_regclass('public.ct_medical_record') IS NOT NULL THEN
        DELETE FROM ct_medical_record
        WHERE study_id IN (
            SELECT study_id FROM ct_study WHERE hospital_record_id IS NOT NULL OR hospital_order_id IS NOT NULL OR hospital_patient_id IS NOT NULL
        )
           OR hospital_record_id IS NOT NULL
           OR hospital_patient_id IS NOT NULL
           OR hospital_visit_id IS NOT NULL;
    END IF;

    IF to_regclass('public.ct_report') IS NOT NULL THEN
        DELETE FROM ct_report
        WHERE study_id IN (
            SELECT study_id FROM ct_study WHERE hospital_record_id IS NOT NULL OR hospital_order_id IS NOT NULL OR hospital_patient_id IS NOT NULL
        )
           OR hospital_patient_id IS NOT NULL
           OR hospital_doctor_id IS NOT NULL
           OR hospital_report_id IS NOT NULL;
    END IF;

    IF to_regclass('public.ct_image') IS NOT NULL THEN
        DELETE FROM ct_image
        WHERE series_id IN (
            SELECT series_id
            FROM ct_series
            WHERE study_id IN (
                SELECT study_id FROM ct_study WHERE hospital_record_id IS NOT NULL OR hospital_order_id IS NOT NULL OR hospital_patient_id IS NOT NULL
            )
        );
    END IF;

    IF to_regclass('public.ct_series') IS NOT NULL THEN
        DELETE FROM ct_series
        WHERE study_id IN (
            SELECT study_id FROM ct_study WHERE hospital_record_id IS NOT NULL OR hospital_order_id IS NOT NULL OR hospital_patient_id IS NOT NULL
        );
    END IF;

    IF to_regclass('public.ct_study') IS NOT NULL THEN
        DELETE FROM ct_study
        WHERE hospital_record_id IS NOT NULL
           OR hospital_order_id IS NOT NULL
           OR hospital_patient_id IS NOT NULL
           OR hospital_visit_id IS NOT NULL;
    END IF;
END $$;

DROP TABLE IF EXISTS tmp_clear_patient_imaging_orders;
DROP TABLE IF EXISTS tmp_clear_patient_imaging_studies;
