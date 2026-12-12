BEGIN;

-- Bind a public/de-identified VerSe spine CT sample to the current demo patient account.
-- Target account: auth_db.users.user_id = 2074143037917564930, real_name = '叶宸绮'.
-- Execute against clinical_db. The matching patient_info row lives in auth_db.

DO $$
DECLARE
    v_record_id BIGINT := 2075830841189801985;
    v_appointment_id BIGINT := 2075829651500339202;
    v_patient_id BIGINT := 2074143037917564930;
    v_patient_name VARCHAR(20) := '叶宸绮';
    v_doctor_id BIGINT := 3001;
    v_doctor_name VARCHAR(20) := '赵医生';
    v_exam_order_id BIGINT := 880005396325;
    v_study_id BIGINT := 880105396325;
    v_raw_path TEXT := '/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data/dataset-verse20training/dataset-01training/rawdata/sub-gl003/sub-gl003_dir-ax_ct.nii.gz';
    v_mask_path TEXT := '/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data/dataset-verse20training/dataset-01training/derivatives/sub-gl003/sub-gl003_dir-ax_seg-vert_msk.nii.gz';
    v_file_size BIGINT := 577081;
BEGIN
    INSERT INTO medical_record (
        record_id, appointment_id, patient_id, patient_name, doctor_id, doctor_name,
        chief_complaint, present_illness, past_history, diagnosis, ai_suggestion,
        status, created_at, updated_at
    )
    VALUES (
        v_record_id, v_appointment_id, v_patient_id, v_patient_name, v_doctor_id, v_doctor_name,
        '左侧腰骶部疼痛伴左下肢放射痛、间歇性跛行，直腿抬高试验阳性。',
        '演示病例：已绑定公开脱敏 VerSe 腰椎/脊柱 CT 样本。当前 CT 可用于腰椎阅片、椎体分割叠加、三向 MPR 和报告流程演示；椎间盘突出相关结论需医生结合影像复核。',
        '无明确慢性病、重大外伤史和手术史记录。',
        '腰椎间盘突出待评估；最终诊断以医生审核及正式影像报告为准。',
        '{"source":"LOCAL_DEMO_LUMBAR_CT_BINDING","reviewStatus":"PENDING_DOCTOR_REVIEW","message":"演示标签，不代表已确诊。"}'::jsonb,
        'DRAFT', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
    )
    ON CONFLICT (record_id) DO UPDATE SET
        patient_id = EXCLUDED.patient_id,
        patient_name = EXCLUDED.patient_name,
        doctor_id = COALESCE(medical_record.doctor_id, EXCLUDED.doctor_id),
        doctor_name = COALESCE(NULLIF(medical_record.doctor_name, ''), EXCLUDED.doctor_name),
        chief_complaint = COALESCE(NULLIF(medical_record.chief_complaint, ''), EXCLUDED.chief_complaint),
        present_illness = CASE
            WHEN medical_record.present_illness IS NULL OR medical_record.present_illness = ''
            THEN EXCLUDED.present_illness
            ELSE medical_record.present_illness
        END,
        diagnosis = CASE
            WHEN medical_record.diagnosis IS NULL OR medical_record.diagnosis = ''
            THEN EXCLUDED.diagnosis
            ELSE medical_record.diagnosis
        END,
        ai_suggestion = COALESCE(medical_record.ai_suggestion, EXCLUDED.ai_suggestion),
        updated_at = CURRENT_TIMESTAMP;

    INSERT INTO exam_order (
        exam_order_id, record_id, appointment_id, exam_item_id, item_name, exam_position,
        exam_notes, request_employee_id, result_employee_id, status, ordered_at,
        result_time, result_summary, remark
    )
    VALUES (
        v_exam_order_id, v_record_id, v_appointment_id, 101, '腰椎CT平扫', 'lumbar',
        '绑定本地公开脱敏 VerSe 腰椎/脊柱 CT 样本 sub-gl003，原始 CT 用于底图，椎体 mask 仅作 overlay。',
        v_doctor_id, v_doctor_id, 'COMPLETED', CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP, '腰椎 CT 已完成；椎间盘突出相关表现待医生阅片确认。',
        'LOCAL_DEMO_LUMBAR_CT_BINDING'
    )
    ON CONFLICT (exam_order_id) DO UPDATE SET
        record_id = EXCLUDED.record_id,
        appointment_id = EXCLUDED.appointment_id,
        item_name = EXCLUDED.item_name,
        exam_position = EXCLUDED.exam_position,
        exam_notes = EXCLUDED.exam_notes,
        status = 'COMPLETED',
        result_time = CURRENT_TIMESTAMP,
        result_summary = EXCLUDED.result_summary,
        remark = EXCLUDED.remark;

    INSERT INTO imaging_study (
        study_id, exam_order_id, patient_id, study_date, body_part, modality,
        status, study_description, study_path, source_type, file_path,
        created_at, updated_at
    )
    VALUES (
        v_study_id, v_exam_order_id, v_patient_id, CURRENT_TIMESTAMP, 'lumbar', 'CT',
        'COMPLETED', '腰椎 CT 平扫 - VerSe sub-gl003（椎间盘突出待评估）',
        v_raw_path, 'nifti', v_raw_path,
        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
    )
    ON CONFLICT (study_id) DO UPDATE SET
        exam_order_id = EXCLUDED.exam_order_id,
        patient_id = EXCLUDED.patient_id,
        body_part = 'lumbar',
        modality = 'CT',
        status = 'COMPLETED',
        study_description = EXCLUDED.study_description,
        study_path = EXCLUDED.study_path,
        source_type = 'nifti',
        file_path = EXCLUDED.file_path,
        updated_at = CURRENT_TIMESTAMP;

    INSERT INTO dicom_file (
        study_id, patient_id, original_path, file_size, sop_instance_uid,
        series_uid, series_description, instance_no, source_type, uploaded_at
    )
    SELECT
        v_study_id, v_patient_id, v_mask_path, v_file_size,
        'nifti.sub-gl003.seg-vert-msk',
        'nifti.series.sub-gl003.lumbar',
        'NIfTI 腰椎椎体分割 Overlay',
        1, 'nifti', CURRENT_TIMESTAMP
    WHERE NOT EXISTS (
        SELECT 1 FROM dicom_file
        WHERE study_id = v_study_id AND original_path = v_mask_path
    );

    UPDATE dicom_file
    SET patient_id = v_patient_id,
        file_size = v_file_size,
        source_type = 'nifti',
        series_description = 'NIfTI 腰椎椎体分割 Overlay'
    WHERE study_id = v_study_id AND original_path = v_mask_path;

    INSERT INTO ai_report (
        study_id, findings, impression, mask_summary, report_url, generated_at, updated_at
    )
    VALUES (
        v_study_id,
        '演示影像学提示：本地 VerSe sub-gl003 样本为腰椎/脊柱 CT，已识别原始 CT、椎体分割 mask 和椎体中心点，可用于三向 MPR、椎体导航和腰椎阅片演示。当前数据未附带正式椎间盘突出诊断标签，椎间盘突出节段、突出方向及硬膜囊受压情况需医生阅片确认。',
        '腰椎 CT 演示病例：椎间盘突出待评估。该结论为演示标签/AI 辅助提示，不作为正式诊断。',
        '存在椎体分割 mask 与中心点 JSON；mask 仅用于 overlay，不作为原始 CT 底图。',
        NULL,
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    )
    ON CONFLICT (study_id) DO UPDATE SET
        findings = EXCLUDED.findings,
        impression = EXCLUDED.impression,
        mask_summary = EXCLUDED.mask_summary,
        updated_at = CURRENT_TIMESTAMP;
END $$;

COMMIT;

-- Rollback for this demo binding only:
-- BEGIN;
-- DELETE FROM ai_report WHERE study_id = 880105396325;
-- DELETE FROM dicom_file WHERE study_id = 880105396325 AND original_path LIKE '%sub-gl003_dir-ax_seg-vert_msk.nii.gz';
-- DELETE FROM imaging_study WHERE study_id = 880105396325;
-- DELETE FROM exam_order WHERE exam_order_id = 880005396325;
-- DELETE FROM medical_record WHERE record_id = 2075830841189801985 AND ai_suggestion->>'source' = 'LOCAL_DEMO_LUMBAR_CT_BINDING';
-- COMMIT;
