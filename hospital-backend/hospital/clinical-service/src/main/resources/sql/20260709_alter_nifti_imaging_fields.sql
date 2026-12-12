ALTER TABLE imaging_study
  ADD COLUMN IF NOT EXISTS source_type VARCHAR(32) DEFAULT 'dicom',
  ADD COLUMN IF NOT EXISTS file_path TEXT;

ALTER TABLE dicom_file
  ADD COLUMN IF NOT EXISTS source_type VARCHAR(32) DEFAULT 'dicom';

CREATE INDEX IF NOT EXISTS idx_workbench_study_patient ON imaging_study(patient_id);
CREATE INDEX IF NOT EXISTS idx_workbench_study_source ON imaging_study(source_type);
