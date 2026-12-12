-- CT Workbench PostgreSQL schema for hospital integration.
-- Naming follows the hospital main project style while using ct_* prefixes to avoid collisions.

CREATE TABLE IF NOT EXISTS ct_patient (
    patient_id BIGSERIAL PRIMARY KEY,
    hospital_patient_id BIGINT,
    hospital_user_id BIGINT,
    patient_name VARCHAR(50) NOT NULL,
    gender VARCHAR(10) CHECK (gender IN ('MALE', 'FEMALE', 'UNKNOWN')),
    birthday DATE,
    phone VARCHAR(20),
    id_card_no VARCHAR(18),
    case_number VARCHAR(64),
    source_type VARCHAR(20) DEFAULT 'LOCAL' CHECK (source_type IN ('LOCAL', 'HOSPITAL', 'PACS')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ct_patient IS 'CT患者索引表，预留云医院患者关联';
COMMENT ON COLUMN ct_patient.hospital_patient_id IS '云医院 patient_info.patient_id 逻辑关联';
COMMENT ON COLUMN ct_patient.hospital_user_id IS '云医院 users.user_id 逻辑关联';

CREATE TABLE IF NOT EXISTS ct_study (
    study_id BIGSERIAL PRIMARY KEY,
    study_uid VARCHAR(128),
    case_id VARCHAR(64),
    patient_id BIGINT REFERENCES ct_patient(patient_id),
    hospital_patient_id BIGINT,
    hospital_doctor_id BIGINT,
    hospital_visit_id BIGINT,
    hospital_order_id BIGINT,
    hospital_record_id BIGINT,
    accession_no VARCHAR(64),
    study_no VARCHAR(64),
    modality VARCHAR(16) DEFAULT 'CT',
    body_part VARCHAR(64),
    study_description VARCHAR(255),
    study_status VARCHAR(20) DEFAULT 'REGISTERED' CHECK (study_status IN ('REGISTERED', 'IMAGING', 'REPORTED', 'FINALIZED', 'CANCELLED')),
    data_source VARCHAR(20) DEFAULT 'FILESYSTEM' CHECK (data_source IN ('FILESYSTEM', 'PACS', 'DICOMWEB', 'HOSPITAL')),
    study_path TEXT,
    study_time TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ct_study IS 'CT检查主表';
COMMENT ON COLUMN ct_study.hospital_order_id IS '云医院 clinical-service.exam_order.exam_order_id 逻辑关联';

CREATE TABLE IF NOT EXISTS ct_series (
    series_id BIGSERIAL PRIMARY KEY,
    study_id BIGINT NOT NULL REFERENCES ct_study(study_id) ON DELETE CASCADE,
    series_uid VARCHAR(128),
    series_no INTEGER,
    series_name VARCHAR(255),
    series_description VARCHAR(255),
    sequence_name VARCHAR(255),
    series_path TEXT,
    slice_count INTEGER DEFAULT 0,
    sort_order INTEGER NOT NULL DEFAULT 99,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ct_image (
    image_id BIGSERIAL PRIMARY KEY,
    series_id BIGINT NOT NULL REFERENCES ct_series(series_id) ON DELETE CASCADE,
    sop_instance_uid VARCHAR(128),
    instance_no INTEGER,
    image_path TEXT,
    rows INTEGER,
    columns INTEGER,
    window_width NUMERIC(10,2),
    window_level NUMERIC(10,2),
    pixel_spacing VARCHAR(64),
    slice_thickness NUMERIC(10,4),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ct_ai_analysis (
    analysis_id BIGSERIAL PRIMARY KEY,
    study_id BIGINT REFERENCES ct_study(study_id) ON DELETE SET NULL,
    series_id BIGINT REFERENCES ct_series(series_id) ON DELETE SET NULL,
    patient_id BIGINT REFERENCES ct_patient(patient_id) ON DELETE SET NULL,
    hospital_patient_id BIGINT,
    hospital_doctor_id BIGINT,
    doctor_id BIGINT,
    provider VARCHAR(64),
    model VARCHAR(128),
    purpose VARCHAR(64) DEFAULT 'IMAGING_ANALYSIS',
    risk_level VARCHAR(32),
    has_abnormality BOOLEAN,
    summary TEXT,
    findings JSONB NOT NULL DEFAULT '[]'::jsonb,
    suggestions JSONB NOT NULL DEFAULT '[]'::jsonb,
    raw_response JSONB,
    disclaimer TEXT NOT NULL DEFAULT 'AI 分析仅供医生参考，不能作为最终诊断依据。',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ct_ai_message (
    message_id BIGSERIAL PRIMARY KEY,
    study_id BIGINT REFERENCES ct_study(study_id) ON DELETE SET NULL,
    analysis_id BIGINT REFERENCES ct_ai_analysis(analysis_id) ON DELETE SET NULL,
    hospital_patient_id BIGINT,
    hospital_doctor_id BIGINT,
    doctor_id BIGINT,
    role VARCHAR(32) NOT NULL CHECK (role IN ('system', 'user', 'assistant', 'tool')),
    content TEXT NOT NULL,
    context JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ct_medical_record (
    record_id BIGSERIAL PRIMARY KEY,
    study_id BIGINT REFERENCES ct_study(study_id) ON DELETE SET NULL,
    patient_id BIGINT REFERENCES ct_patient(patient_id) ON DELETE SET NULL,
    hospital_patient_id BIGINT,
    hospital_doctor_id BIGINT,
    hospital_visit_id BIGINT,
    hospital_record_id BIGINT,
    chief_complaint TEXT,
    present_illness TEXT,
    past_history TEXT,
    imaging_findings TEXT,
    imaging_impression TEXT,
    recommendation TEXT,
    note TEXT,
    ai_generated BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'SUBMITTED', 'REVIEWED', 'FINALIZED', 'REJECTED')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ct_report (
    report_id BIGSERIAL PRIMARY KEY,
    study_id BIGINT REFERENCES ct_study(study_id) ON DELETE SET NULL,
    patient_id BIGINT REFERENCES ct_patient(patient_id) ON DELETE SET NULL,
    hospital_patient_id BIGINT,
    hospital_doctor_id BIGINT,
    hospital_report_id BIGINT,
    report_no VARCHAR(64),
    report_title VARCHAR(128),
    exam_method TEXT,
    imaging_findings TEXT,
    imaging_diagnosis TEXT,
    recommendation TEXT,
    ai_generated BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'SUBMITTED', 'REVIEWED', 'FINALIZED', 'REJECTED')),
    created_by BIGINT,
    reviewed_by BIGINT,
    finalized_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ct_measurement (
    measurement_id BIGSERIAL PRIMARY KEY,
    study_id BIGINT REFERENCES ct_study(study_id) ON DELETE CASCADE,
    series_id BIGINT REFERENCES ct_series(series_id) ON DELETE SET NULL,
    image_id BIGINT REFERENCES ct_image(image_id) ON DELETE SET NULL,
    measurement_type VARCHAR(64) NOT NULL,
    label VARCHAR(128),
    value NUMERIC(12,4),
    unit VARCHAR(32),
    points JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_by BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ct_annotation (
    annotation_id BIGSERIAL PRIMARY KEY,
    study_id BIGINT REFERENCES ct_study(study_id) ON DELETE CASCADE,
    series_id BIGINT REFERENCES ct_series(series_id) ON DELETE SET NULL,
    image_id BIGINT REFERENCES ct_image(image_id) ON DELETE SET NULL,
    annotation_type VARCHAR(64) NOT NULL,
    label VARCHAR(128),
    geometry JSONB NOT NULL DEFAULT '{}'::jsonb,
    style JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_by BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ct_processing_result (
    result_id BIGSERIAL PRIMARY KEY,
    study_id BIGINT REFERENCES ct_study(study_id) ON DELETE SET NULL,
    series_id BIGINT REFERENCES ct_series(series_id) ON DELETE SET NULL,
    input_path TEXT NOT NULL,
    output_type VARCHAR(64) NOT NULL,
    output_path TEXT NOT NULL,
    parameters JSONB NOT NULL DEFAULT '{}'::jsonb,
    result_summary JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_by BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ct_ai_provider_config (
    config_id BIGSERIAL PRIMARY KEY,
    provider VARCHAR(64) NOT NULL,
    base_url VARCHAR(255),
    model VARCHAR(128),
    api_key_cipher TEXT,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    purpose VARCHAR(64) DEFAULT 'GENERAL',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ct_record_template (
    template_id BIGSERIAL PRIMARY KEY,
    template_name VARCHAR(128) NOT NULL,
    template_type VARCHAR(64) NOT NULL,
    content TEXT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INTEGER NOT NULL DEFAULT 99,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ct_patient_hospital_patient ON ct_patient(hospital_patient_id);
CREATE INDEX IF NOT EXISTS idx_ct_study_patient ON ct_study(patient_id);
CREATE INDEX IF NOT EXISTS idx_ct_study_hospital_order ON ct_study(hospital_order_id);
CREATE INDEX IF NOT EXISTS idx_ct_study_case ON ct_study(case_id);
CREATE INDEX IF NOT EXISTS idx_ct_series_study ON ct_series(study_id);
CREATE INDEX IF NOT EXISTS idx_ct_image_series ON ct_image(series_id);
CREATE INDEX IF NOT EXISTS idx_ct_ai_analysis_study ON ct_ai_analysis(study_id);
CREATE INDEX IF NOT EXISTS idx_ct_ai_message_study ON ct_ai_message(study_id);
CREATE INDEX IF NOT EXISTS idx_ct_medical_record_study ON ct_medical_record(study_id);
CREATE INDEX IF NOT EXISTS idx_ct_report_study ON ct_report(study_id);
CREATE INDEX IF NOT EXISTS idx_ct_report_status ON ct_report(status);
CREATE INDEX IF NOT EXISTS idx_ct_processing_result_study ON ct_processing_result(study_id);

-- Workbench single-database compatibility schema.
-- These table names intentionally mirror the hospital clinical/imaging workflow.

CREATE TABLE IF NOT EXISTS medical_record (
    record_id BIGINT PRIMARY KEY,
    appointment_id BIGINT UNIQUE,
    patient_id BIGINT NOT NULL,
    patient_name VARCHAR(50) NOT NULL,
    doctor_id BIGINT NOT NULL,
    doctor_name VARCHAR(50) NOT NULL,
    chief_complaint TEXT,
    present_illness TEXT,
    past_history TEXT,
    diagnosis TEXT,
    ai_suggestion JSONB,
    status VARCHAR(20) DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'COMPLETED', 'SUBMITTED', 'REVIEWED', 'FINALIZED', 'REJECTED')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE medical_record IS 'CT工作台单体兼容电子病历表';

CREATE TABLE IF NOT EXISTS exam_order (
    exam_order_id BIGINT PRIMARY KEY,
    record_id BIGINT NOT NULL REFERENCES medical_record(record_id) ON DELETE CASCADE,
    exam_item_id BIGINT,
    item_name VARCHAR(100) NOT NULL,
    exam_notes TEXT,
    status VARCHAR(20) DEFAULT 'ORDERED' CHECK (status IN ('ORDERED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    ordered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    result_summary TEXT
);

COMMENT ON TABLE exam_order IS 'CT工作台检查申请单表';

CREATE TABLE IF NOT EXISTS imaging_study (
    study_id BIGINT PRIMARY KEY,
    exam_order_id BIGINT NOT NULL REFERENCES exam_order(exam_order_id) ON DELETE CASCADE,
    patient_id BIGINT NOT NULL,
    study_date TIMESTAMP,
    body_part VARCHAR(64),
    modality VARCHAR(16) DEFAULT 'CT',
    status VARCHAR(20) DEFAULT 'COMPLETED' CHECK (status IN ('REGISTERED', 'IMAGING', 'COMPLETED', 'REPORTED', 'FINALIZED', 'CANCELLED')),
    study_description VARCHAR(255),
    study_path TEXT,
    source_type VARCHAR(32) DEFAULT 'dicom',
    file_path TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE imaging_study IS 'CT工作台影像检查实例表';

CREATE TABLE IF NOT EXISTS dicom_file (
    file_id BIGSERIAL PRIMARY KEY,
    study_id BIGINT NOT NULL REFERENCES imaging_study(study_id) ON DELETE CASCADE,
    patient_id BIGINT NOT NULL,
    original_path TEXT NOT NULL,
    file_size BIGINT,
    sop_instance_uid VARCHAR(128),
    series_uid VARCHAR(128),
    series_description VARCHAR(255),
    source_type VARCHAR(32) DEFAULT 'dicom',
    instance_no INTEGER,
    uploaded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE dicom_file IS 'CT工作台DICOM文件元数据表';

CREATE TABLE IF NOT EXISTS ai_report (
    report_id BIGSERIAL PRIMARY KEY,
    study_id BIGINT NOT NULL REFERENCES imaging_study(study_id) ON DELETE CASCADE,
    findings TEXT,
    impression TEXT,
    mask_summary TEXT,
    report_url TEXT,
    generated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (study_id)
);

COMMENT ON TABLE ai_report IS '智能影像报告表';

CREATE TABLE IF NOT EXISTS ai_session (
    session_id BIGSERIAL PRIMARY KEY,
    record_id BIGINT REFERENCES medical_record(record_id) ON DELETE CASCADE,
    study_id BIGINT REFERENCES imaging_study(study_id) ON DELETE CASCADE,
    title VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ai_message (
    message_id BIGSERIAL PRIMARY KEY,
    session_id BIGINT NOT NULL REFERENCES ai_session(session_id) ON DELETE CASCADE,
    record_id BIGINT REFERENCES medical_record(record_id) ON DELETE CASCADE,
    study_id BIGINT REFERENCES imaging_study(study_id) ON DELETE CASCADE,
    role VARCHAR(32) NOT NULL CHECK (role IN ('system', 'user', 'assistant', 'tool')),
    content TEXT NOT NULL,
    context JSONB NOT NULL DEFAULT '{}'::jsonb,
    model VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_workbench_record_patient ON medical_record(patient_id, patient_name);
CREATE INDEX IF NOT EXISTS idx_workbench_record_doctor ON medical_record(doctor_id);
CREATE INDEX IF NOT EXISTS idx_workbench_exam_order_record ON exam_order(record_id);
CREATE INDEX IF NOT EXISTS idx_workbench_study_order ON imaging_study(exam_order_id);
CREATE INDEX IF NOT EXISTS idx_workbench_study_patient ON imaging_study(patient_id);
CREATE INDEX IF NOT EXISTS idx_workbench_study_source ON imaging_study(source_type);
CREATE INDEX IF NOT EXISTS idx_workbench_dicom_study ON dicom_file(study_id);
CREATE INDEX IF NOT EXISTS idx_workbench_ai_session_record ON ai_session(record_id, study_id);
CREATE INDEX IF NOT EXISTS idx_workbench_ai_message_session ON ai_message(session_id);
