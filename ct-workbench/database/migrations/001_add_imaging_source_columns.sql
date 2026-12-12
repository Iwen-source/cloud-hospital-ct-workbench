-- 影像来源字段（NIfTI / DICOM）补齐
-- 后端 WorkbenchService 查询 imaging_study.source_type / file_path 与 dicom_file.source_type，
-- 早期 schema.sql 未包含这些列，全新部署会因缺列导致工作台接口 503。
ALTER TABLE imaging_study
  ADD COLUMN IF NOT EXISTS source_type VARCHAR(32) DEFAULT 'dicom',
  ADD COLUMN IF NOT EXISTS file_path TEXT;

ALTER TABLE dicom_file
  ADD COLUMN IF NOT EXISTS source_type VARCHAR(32) DEFAULT 'dicom';

CREATE INDEX IF NOT EXISTS idx_workbench_study_patient ON imaging_study(patient_id);
CREATE INDEX IF NOT EXISTS idx_workbench_study_source ON imaging_study(source_type);