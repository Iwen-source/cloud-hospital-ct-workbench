# Database Integration

Use `database/schema.sql` to initialize a PostgreSQL database named `hospital_ct`. The schema uses `ct_*` table names to avoid conflicts with the hospital project tables such as `patient_info`, `medical_record` and `exam_order`.

Future links to hospital data should use nullable logical fields:

- `hospital_patient_id`
- `hospital_doctor_id`
- `hospital_visit_id`
- `hospital_order_id`
- `hospital_record_id`
- `hospital_report_id`

The hospital project currently splits data across service databases. Avoid direct cross-database foreign keys until the main project defines a shared database or integration API.

Initialization:

```bash
createdb hospital_ct
psql -d hospital_ct -f database/schema.sql
```
