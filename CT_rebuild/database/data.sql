-- Optional local seed for the database-driven CT workbench.
-- It maps one workbench medical record to the existing CQ500 filesystem dataset.

INSERT INTO medical_record (
    record_id, appointment_id, patient_id, patient_name, doctor_id, doctor_name,
    chief_complaint, present_illness, past_history, diagnosis, ai_suggestion, status
) VALUES (
    100001, 200001, 300001, '测试患者A', 2069294998218199045, '赵医生',
    '头痛待查', '患者诉头痛，需结合影像进一步评估。', '既往史待补充',
    '待影像科复核', '{"note":"初始化样例，AI建议待生成"}'::jsonb, 'DRAFT'
) ON CONFLICT (record_id) DO NOTHING;

INSERT INTO exam_order (
    exam_order_id, record_id, exam_item_id, item_name, exam_notes, status, result_summary
) VALUES (
    500001, 100001, 1, '头部 CT 平扫', 'CT 工作台数据库驱动样例', 'COMPLETED', '已完成影像检查，待出具报告'
) ON CONFLICT (exam_order_id) DO NOTHING;

INSERT INTO imaging_study (
    study_id, exam_order_id, patient_id, study_date, body_part, modality, status, study_description, study_path
) VALUES (
    600001, 500001, 300001, CURRENT_TIMESTAMP, '头部', 'CT', 'COMPLETED', 'CQ500CT0 头颅 CT',
    '/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data/CQ500/CQ500_orig/CQ500CT0 CQ500CT0/Unknown Study/CT Plain'
) ON CONFLICT (study_id) DO NOTHING;

INSERT INTO dicom_file (
    study_id, patient_id, original_path, file_size, sop_instance_uid, series_uid, series_description, instance_no
) VALUES (
    600001, 300001,
    '/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data/CQ500/CQ500_orig/CQ500CT0 CQ500CT0/Unknown Study/CT Plain',
    NULL, 'LOCAL-CQ500-CT0-CT-PLAIN', 'LOCAL-CQ500-CT0-SERIES-1', 'CT Plain', 1
) ON CONFLICT DO NOTHING;

INSERT INTO ai_report (study_id, findings, impression, mask_summary, report_url)
VALUES (
    600001,
    '初始化样例报告：请医生结合原始 CT 图像复核。',
    '待医生确认诊断意见。',
    '暂无伪影掩码统计。',
    NULL
) ON CONFLICT (study_id) DO NOTHING;
