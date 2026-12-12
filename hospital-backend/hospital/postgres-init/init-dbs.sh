#!/bin/bash
set -e

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" <<-EOSQL
    CREATE DATABASE auth_db;
    CREATE DATABASE appointment_db;
    CREATE DATABASE clinical_db;
EOSQL

# 导入建表 SQL（跳过 CREATE DATABASE 行，因数据库已创建）
import_sql() {
    local file=$1
    local db=$2
    sed '/^CREATE DATABASE/d' "$file" | \
        psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$db"
}

import_sql /sql/auth/db.sql auth_db
import_sql /sql/auth/20260709_alter_patient_profile_fields.sql auth_db
import_sql /sql/auth/demo-data-auth.sql auth_db
import_sql /sql/auth/seed-patients.sql auth_db
import_sql /sql/appointment/appointment.sql appointment_db
import_sql /sql/appointment/settlement.sql appointment_db
import_sql /sql/appointment/demo-data-appointment.sql appointment_db
import_sql /sql/clinical/clinical.sql clinical_db
import_sql /sql/clinical/ct-extension.sql clinical_db
import_sql /sql/clinical/20260709_alter_medical_record_text_fields.sql clinical_db
import_sql /sql/clinical/20260709_alter_nifti_imaging_fields.sql clinical_db
import_sql /sql/clinical/demo-data-clinical.sql clinical_db
import_sql /sql/clinical/20260709_clear_patient_imaging_bindings.sql clinical_db
