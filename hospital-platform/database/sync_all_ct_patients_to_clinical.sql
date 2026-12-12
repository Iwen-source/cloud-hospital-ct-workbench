-- Sync CT workbench clinical imaging rows into traceable CT index tables.
-- Target database: clinical_db
-- Idempotent: repeated execution does not duplicate ct_patient/ct_study/ct_series/ct_image rows.

BEGIN;

CREATE TABLE IF NOT EXISTS ct_sync_exception (
    exception_id BIGSERIAL PRIMARY KEY,
    study_id BIGINT,
    exam_order_id BIGINT,
    patient_id BIGINT,
    patient_name VARCHAR(50),
    failure_reason TEXT NOT NULL,
    missing_fields TEXT,
    suggested_action TEXT,
    source VARCHAR(64) NOT NULL DEFAULT 'CT_WORKBENCH_SYNC',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ct_clinical_sync_audit (
    audit_id BIGSERIAL PRIMARY KEY,
    source VARCHAR(64) NOT NULL DEFAULT 'CT_WORKBENCH_SYNC',
    sync_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    valid_patient_count BIGINT NOT NULL,
    valid_study_count BIGINT NOT NULL,
    inserted_ct_patient_count BIGINT NOT NULL,
    inserted_ct_study_count BIGINT NOT NULL,
    inserted_ct_series_count BIGINT NOT NULL,
    inserted_ct_image_count BIGINT NOT NULL,
    exception_count BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS ct_sync_path_backup (
    study_id BIGINT PRIMARY KEY,
    old_file_path TEXT,
    old_study_path TEXT,
    old_ct_study_path TEXT,
    old_series_path TEXT,
    old_image_path TEXT,
    new_file_path TEXT,
    source VARCHAR(64) NOT NULL DEFAULT 'CT_WORKBENCH_SYNC',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ct_sync_record_backup (
    record_id BIGINT PRIMARY KEY,
    old_chief_complaint TEXT,
    old_present_illness TEXT,
    old_diagnosis TEXT,
    old_proposal TEXT,
    old_ai_suggestion JSONB,
    source VARCHAR(64) NOT NULL DEFAULT 'CT_WORKBENCH_SYNC',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_ct_patient_hospital_patient_id
    ON ct_patient(hospital_patient_id)
    WHERE hospital_patient_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS ux_ct_study_hospital_order_id
    ON ct_study(hospital_order_id)
    WHERE hospital_order_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS ux_ct_series_study_series_path
    ON ct_series(study_id, COALESCE(series_path, ''), COALESCE(series_description, ''));

CREATE UNIQUE INDEX IF NOT EXISTS ux_ct_image_series_image_path
    ON ct_image(series_id, COALESCE(image_path, ''), COALESCE(sop_instance_uid, ''));

CREATE TEMP TABLE tmp_ct_valid_study ON COMMIT DROP AS
SELECT
    s.study_id,
    s.exam_order_id,
    s.patient_id,
    mr.patient_name,
    mr.record_id,
    mr.appointment_id,
    mr.doctor_id,
    s.study_date,
    s.body_part,
    COALESCE(s.modality, 'CT') AS modality,
    COALESCE(s.status, 'COMPLETED') AS status,
    s.study_description,
    s.study_path,
    COALESCE(s.source_type, df.source_type, 'dicom') AS source_type,
    CASE
        WHEN lower(COALESCE(s.file_path, df.original_path, s.study_path)) ~ '(_seg|-seg|_msk|mask|label|prediction|vert_msk)'
        THEN regexp_replace(
            regexp_replace(
                replace(COALESCE(s.file_path, df.original_path, s.study_path), '/derivatives/', '/rawdata/'),
                '_seg[^/]*$',
                '_ct.nii.gz'
            ),
            '(_msk|_mask|_label)[^/]*$',
            '_ct.nii.gz'
        )
        ELSE COALESCE(s.file_path, df.original_path, s.study_path)
    END AS file_path,
    df.file_id,
    df.series_uid,
    df.series_description,
    df.sop_instance_uid,
    df.instance_no,
    df.file_size
FROM imaging_study s
JOIN exam_order eo ON eo.exam_order_id = s.exam_order_id
JOIN medical_record mr ON mr.record_id = eo.record_id
LEFT JOIN LATERAL (
    SELECT file_id, original_path, source_type, series_uid, series_description, sop_instance_uid, instance_no, file_size
    FROM dicom_file
    WHERE study_id = s.study_id
    ORDER BY file_id
    LIMIT 1
) df ON TRUE
WHERE COALESCE(s.modality, 'CT') = 'CT'
  AND COALESCE(s.status, 'COMPLETED') IN ('COMPLETED', 'REPORTED', 'FINALIZED')
  AND COALESCE(s.file_path, df.original_path, s.study_path) IS NOT NULL
  AND COALESCE(s.file_path, df.original_path, s.study_path) <> '';

INSERT INTO ct_sync_path_backup (
    study_id,
    old_file_path,
    old_study_path,
    old_ct_study_path,
    old_series_path,
    old_image_path,
    new_file_path
)
SELECT
    v.study_id,
    s.file_path,
    s.study_path,
    cs.study_path,
    ser.series_path,
    img.image_path,
    v.file_path
FROM tmp_ct_valid_study v
JOIN imaging_study s ON s.study_id = v.study_id
LEFT JOIN ct_study cs ON cs.hospital_order_id = v.exam_order_id
LEFT JOIN ct_series ser ON ser.study_id = cs.study_id
LEFT JOIN ct_image img ON img.series_id = ser.series_id
WHERE lower(COALESCE(s.file_path, s.study_path, '')) ~ '(_seg|-seg|_msk|mask|label|prediction|vert_msk)'
  AND COALESCE(s.file_path, s.study_path, '') <> v.file_path
ON CONFLICT (study_id) DO NOTHING;

UPDATE imaging_study s
SET file_path = v.file_path,
    study_path = v.file_path,
    updated_at = CURRENT_TIMESTAMP
FROM tmp_ct_valid_study v
WHERE s.study_id = v.study_id
  AND lower(COALESCE(s.file_path, s.study_path, '')) ~ '(_seg|-seg|_msk|mask|label|prediction|vert_msk)'
  AND COALESCE(s.file_path, s.study_path, '') <> v.file_path;

INSERT INTO ct_sync_record_backup (
    record_id,
    old_chief_complaint,
    old_present_illness,
    old_diagnosis,
    old_proposal,
    old_ai_suggestion
)
SELECT DISTINCT
    mr.record_id,
    mr.chief_complaint,
    mr.present_illness,
    mr.diagnosis,
    mr.proposal,
    mr.ai_suggestion
FROM medical_record mr
JOIN tmp_ct_valid_study v ON v.record_id = mr.record_id
WHERE (
      COALESCE(NULLIF(mr.chief_complaint, ''), '') = ''
      OR COALESCE(NULLIF(mr.present_illness, ''), '') = ''
      OR COALESCE(NULLIF(mr.diagnosis, ''), '') = ''
      OR COALESCE(NULLIF(mr.proposal, ''), '') = ''
      OR mr.ai_suggestion IS NULL
)
ON CONFLICT (record_id) DO NOTHING;

UPDATE medical_record mr
SET chief_complaint = CASE
        WHEN COALESCE(NULLIF(mr.chief_complaint, ''), '') = ''
        THEN CONCAT('已完成', COALESCE(v.body_part, 'CT'), ' CT影像检查，影像资料已上传至CT工作台。')
        ELSE mr.chief_complaint
    END,
    present_illness = CASE
        WHEN COALESCE(NULLIF(mr.present_illness, ''), '') = ''
        THEN '当前记录由CT影像同步任务根据已有检查元数据补全，正式临床结论待医生结合影像、症状和体征审核。'
        ELSE mr.present_illness
    END,
    diagnosis = CASE
        WHEN COALESCE(NULLIF(mr.diagnosis, ''), '') = ''
        THEN 'CT影像待医生审核'
        ELSE mr.diagnosis
    END,
    proposal = CASE
        WHEN COALESCE(NULLIF(mr.proposal, ''), '') = ''
        THEN '建议医生查看对应CT影像和检查结果后完善正式诊断。'
        ELSE mr.proposal
    END,
    ai_suggestion = COALESCE(
        mr.ai_suggestion,
        jsonb_build_object(
            'source', 'CT_WORKBENCH_SYNC',
            'reviewStatus', 'PENDING_DOCTOR_REVIEW',
            'message', '仅基于CT检查元数据生成，不作为正式诊断。'
        )
    ),
    updated_at = CURRENT_TIMESTAMP
FROM (
    SELECT DISTINCT ON (record_id) record_id, body_part
    FROM tmp_ct_valid_study
    ORDER BY record_id, study_date DESC NULLS LAST, study_id DESC
) v
WHERE mr.record_id = v.record_id
  AND (
      COALESCE(NULLIF(mr.chief_complaint, ''), '') = ''
      OR COALESCE(NULLIF(mr.present_illness, ''), '') = ''
      OR COALESCE(NULLIF(mr.diagnosis, ''), '') = ''
      OR COALESCE(NULLIF(mr.proposal, ''), '') = ''
      OR mr.ai_suggestion IS NULL
  );

CREATE TEMP TABLE tmp_ct_invalid_study ON COMMIT DROP AS
SELECT
    s.study_id,
    s.exam_order_id,
    s.patient_id,
    mr.patient_name,
    CONCAT_WS(
        '; ',
        CASE WHEN s.patient_id IS NULL THEN '缺少 patient_id' END,
        CASE WHEN s.exam_order_id IS NULL THEN '缺少 exam_order_id' END,
        CASE WHEN COALESCE(s.file_path, df.original_path, s.study_path) IS NULL OR COALESCE(s.file_path, df.original_path, s.study_path) = '' THEN '缺少影像路径' END,
        CASE WHEN COALESCE(s.modality, 'CT') <> 'CT' THEN '非 CT 影像' END
    ) AS failure_reason,
    CONCAT_WS(',', CASE WHEN s.patient_id IS NULL THEN 'patient_id' END, CASE WHEN COALESCE(s.file_path, df.original_path, s.study_path) IS NULL OR COALESCE(s.file_path, df.original_path, s.study_path) = '' THEN 'file_path' END) AS missing_fields
FROM imaging_study s
JOIN exam_order eo ON eo.exam_order_id = s.exam_order_id
JOIN medical_record mr ON mr.record_id = eo.record_id
LEFT JOIN LATERAL (
    SELECT original_path
    FROM dicom_file
    WHERE study_id = s.study_id
    ORDER BY file_id
    LIMIT 1
) df ON TRUE
WHERE NOT (
    COALESCE(s.modality, 'CT') = 'CT'
    AND COALESCE(s.status, 'COMPLETED') IN ('COMPLETED', 'REPORTED', 'FINALIZED')
    AND COALESCE(s.file_path, df.original_path, s.study_path) IS NOT NULL
    AND COALESCE(s.file_path, df.original_path, s.study_path) <> ''
);

CREATE TEMP TABLE tmp_ct_sync_counts (
    inserted_ct_patient_count BIGINT DEFAULT 0,
    inserted_ct_study_count BIGINT DEFAULT 0,
    inserted_ct_series_count BIGINT DEFAULT 0,
    inserted_ct_image_count BIGINT DEFAULT 0,
    exception_count BIGINT DEFAULT 0
) ON COMMIT DROP;
INSERT INTO tmp_ct_sync_counts DEFAULT VALUES;

WITH inserted AS (
    INSERT INTO ct_sync_exception (study_id, exam_order_id, patient_id, patient_name, failure_reason, missing_fields, suggested_action, source)
    SELECT study_id, exam_order_id, patient_id, patient_name, COALESCE(NULLIF(failure_reason, ''), '不满足有效 CT 影像同步条件'), missing_fields, '请核对患者标识、检查申请和影像文件路径后重新执行同步。', 'CT_WORKBENCH_SYNC'
    FROM tmp_ct_invalid_study i
    WHERE NOT EXISTS (
        SELECT 1 FROM ct_sync_exception e
        WHERE e.source = 'CT_WORKBENCH_SYNC'
          AND e.study_id IS NOT DISTINCT FROM i.study_id
          AND e.failure_reason = COALESCE(NULLIF(i.failure_reason, ''), '不满足有效 CT 影像同步条件')
    )
    RETURNING 1
)
UPDATE tmp_ct_sync_counts SET exception_count = (SELECT COUNT(*) FROM inserted);

WITH inserted AS (
    INSERT INTO ct_patient (hospital_patient_id, patient_name, gender, source_type, case_number, created_at, updated_at)
    SELECT DISTINCT v.patient_id, v.patient_name, 'UNKNOWN', 'HOSPITAL', CONCAT('CTP-', v.patient_id), CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
    FROM tmp_ct_valid_study v
    WHERE NOT EXISTS (SELECT 1 FROM ct_patient p WHERE p.hospital_patient_id = v.patient_id)
    RETURNING 1
)
UPDATE tmp_ct_sync_counts SET inserted_ct_patient_count = (SELECT COUNT(*) FROM inserted);

UPDATE ct_patient p
SET patient_name = COALESCE(NULLIF(p.patient_name, ''), v.patient_name),
    updated_at = CURRENT_TIMESTAMP
FROM (SELECT DISTINCT patient_id, patient_name FROM tmp_ct_valid_study) v
WHERE p.hospital_patient_id = v.patient_id;

WITH inserted AS (
    INSERT INTO ct_study (
        study_uid, case_id, patient_id, hospital_patient_id, hospital_doctor_id,
        hospital_visit_id, hospital_order_id, hospital_record_id, accession_no,
        study_no, modality, body_part, study_description, study_status, data_source,
        study_path, study_time, created_at, updated_at
    )
    SELECT
        CONCAT('HOSPITAL-STUDY-', v.study_id),
        CONCAT('CT-', v.study_id),
        p.patient_id,
        v.patient_id,
        v.doctor_id,
        v.appointment_id,
        v.exam_order_id,
        v.record_id,
        CONCAT('EXAM-', v.exam_order_id),
        CONCAT('STUDY-', v.study_id),
        v.modality,
        v.body_part,
        v.study_description,
        CASE WHEN v.status IN ('REPORTED', 'FINALIZED') THEN v.status ELSE 'REPORTED' END,
        'HOSPITAL',
        COALESCE(v.study_path, v.file_path),
        v.study_date,
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    FROM tmp_ct_valid_study v
    JOIN ct_patient p ON p.hospital_patient_id = v.patient_id
    WHERE NOT EXISTS (SELECT 1 FROM ct_study cs WHERE cs.hospital_order_id = v.exam_order_id)
    RETURNING 1
)
UPDATE tmp_ct_sync_counts SET inserted_ct_study_count = (SELECT COUNT(*) FROM inserted);

UPDATE ct_study cs
SET hospital_patient_id = v.patient_id,
    hospital_doctor_id = v.doctor_id,
    hospital_visit_id = v.appointment_id,
    hospital_record_id = v.record_id,
    body_part = COALESCE(cs.body_part, v.body_part),
    study_description = COALESCE(cs.study_description, v.study_description),
    study_path = v.file_path,
    updated_at = CURRENT_TIMESTAMP
FROM tmp_ct_valid_study v
WHERE cs.hospital_order_id = v.exam_order_id;

UPDATE ct_series ser
SET series_path = v.file_path,
    updated_at = CURRENT_TIMESTAMP
FROM tmp_ct_valid_study v
JOIN ct_study cs ON cs.hospital_order_id = v.exam_order_id
WHERE ser.study_id = cs.study_id
  AND lower(COALESCE(ser.series_path, '')) ~ '(_seg|-seg|_msk|mask|label|prediction|vert_msk)'
  AND COALESCE(ser.series_path, '') <> v.file_path;

UPDATE ct_image img
SET image_path = v.file_path
FROM tmp_ct_valid_study v
JOIN ct_study cs ON cs.hospital_order_id = v.exam_order_id
JOIN ct_series ser ON ser.study_id = cs.study_id
WHERE img.series_id = ser.series_id
  AND lower(COALESCE(img.image_path, '')) ~ '(_seg|-seg|_msk|mask|label|prediction|vert_msk)'
  AND COALESCE(img.image_path, '') <> v.file_path;

WITH inserted AS (
    INSERT INTO ct_series (study_id, series_uid, series_no, series_name, series_description, sequence_name, series_path, slice_count, sort_order, created_at, updated_at)
    SELECT
        cs.study_id,
        COALESCE(v.series_uid, CONCAT('SERIES-', v.study_id)),
        1,
        COALESCE(v.series_description, CASE WHEN v.source_type = 'nifti' THEN 'NIfTI Volume' ELSE 'DICOM序列' END),
        COALESCE(v.series_description, CASE WHEN v.source_type = 'nifti' THEN 'NIfTI Volume' ELSE 'DICOM序列' END),
        COALESCE(v.series_description, CASE WHEN v.source_type = 'nifti' THEN 'NIfTI Volume' ELSE 'DICOM序列' END),
        v.file_path,
        CASE WHEN v.source_type = 'nifti' THEN 1 ELSE COALESCE(v.instance_no, 1) END,
        1,
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    FROM tmp_ct_valid_study v
    JOIN ct_study cs ON cs.hospital_order_id = v.exam_order_id
    WHERE NOT EXISTS (
        SELECT 1 FROM ct_series ser
        WHERE ser.study_id = cs.study_id
          AND COALESCE(ser.series_path, '') = COALESCE(v.file_path, '')
    )
    RETURNING 1
)
UPDATE tmp_ct_sync_counts SET inserted_ct_series_count = (SELECT COUNT(*) FROM inserted);

WITH inserted AS (
    INSERT INTO ct_image (series_id, sop_instance_uid, instance_no, image_path, rows, columns, created_at)
    SELECT
        ser.series_id,
        COALESCE(v.sop_instance_uid, CONCAT('LOCAL-', v.study_id, '-', COALESCE(v.file_id, 1))),
        COALESCE(v.instance_no, 1),
        v.file_path,
        NULL,
        NULL,
        CURRENT_TIMESTAMP
    FROM tmp_ct_valid_study v
    JOIN ct_study cs ON cs.hospital_order_id = v.exam_order_id
    JOIN ct_series ser ON ser.study_id = cs.study_id AND COALESCE(ser.series_path, '') = COALESCE(v.file_path, '')
    WHERE NOT EXISTS (
        SELECT 1 FROM ct_image img
        WHERE img.series_id = ser.series_id
          AND COALESCE(img.image_path, '') = COALESCE(v.file_path, '')
    )
    RETURNING 1
)
UPDATE tmp_ct_sync_counts SET inserted_ct_image_count = (SELECT COUNT(*) FROM inserted);

INSERT INTO ct_clinical_sync_audit (
    valid_patient_count,
    valid_study_count,
    inserted_ct_patient_count,
    inserted_ct_study_count,
    inserted_ct_series_count,
    inserted_ct_image_count,
    exception_count
)
SELECT
    (SELECT COUNT(DISTINCT patient_id) FROM tmp_ct_valid_study),
    (SELECT COUNT(*) FROM tmp_ct_valid_study),
    inserted_ct_patient_count,
    inserted_ct_study_count,
    inserted_ct_series_count,
    inserted_ct_image_count,
    exception_count
FROM tmp_ct_sync_counts;

SELECT * FROM ct_clinical_sync_audit ORDER BY audit_id DESC LIMIT 1;

COMMIT;
