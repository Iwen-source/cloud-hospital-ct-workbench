# CT Workbench Database

`schema.sql` provides the PostgreSQL schema prepared for future cloud hospital integration. The workstation now supports a database-driven medical-record workflow while keeping the CQ500 filesystem dataset as a development fallback.

## Initialize

```bash
createdb hospital_ct
psql -d hospital_ct -f database/schema.sql
psql -d hospital_ct -f database/data.sql
```

`data.sql` creates a sample workflow:

- `medical_record.record_id = 100001`
- `exam_order.exam_order_id = 500001`
- `imaging_study.study_id = 600001`
- `dicom_file.original_path` points to the existing CQ500 CT Plain directory

Smoke test:

```bash
curl 'http://127.0.0.1:8088/api/workbench/records/search?recordId=100001'
curl 'http://127.0.0.1:8088/api/workbench/records/100001'
```

## Environment

```bash
POSTGRES_HOST=localhost
POSTGRES_PORT=5432
POSTGRES_DB=hospital_ct
POSTGRES_USER=user
POSTGRES_PASSWORD=root
CT_DATA_PATH=/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data
```

## Hospital Mapping Fields

The CT tables intentionally keep these nullable columns for later integration:

- `hospital_patient_id`: maps to `auth-service.patient_info.patient_id`.
- `hospital_doctor_id`: maps to `auth-service.doctor_info.doctor_id`.
- `hospital_visit_id`: maps to a future visit or appointment aggregate.
- `hospital_order_id`: maps to `clinical-service.exam_order.exam_order_id`.
- `hospital_record_id`: maps to `clinical-service.medical_record.record_id`.
- `hospital_report_id`: maps to the future hospital report table.

## Main Tables

- `ct_patient`: local CT patient index with optional hospital patient link.
- `ct_study`: CT exam/study root, mapped to hospital exam orders.
- `ct_series`: DICOM/CQ500 series metadata.
- `ct_image`: image instance metadata.
- `ct_ai_analysis`: AI analysis results with required doctor-facing disclaimer.
- `ct_ai_message`: AI chat messages and context snapshots.
- `ct_medical_record`: CT-side medical record draft.
- `ct_report`: report draft/review/finalization workflow.
- `ct_measurement`: measurements created in the viewer.
- `ct_annotation`: image annotations.
- `ct_processing_result`: segmentation, artifact detection and export outputs.
- `ct_ai_provider_config`: future persistent AI provider settings.
- `ct_record_template`: report/record templates.

The `ct_*` tables avoid collisions for future integration. The unprefixed `medical_record`, `exam_order`, `imaging_study`, `dicom_file`, `ai_report`, `ai_session` and `ai_message` tables are the CT single-database compatibility workflow, mirroring the hospital clinical/imaging chain.

No direct foreign keys are created to hospital service tables because the current hospital backend is split into service databases. Use the `hospital_*` columns as logical references until the main project defines a shared integration contract.
