-- Upgrade existing PostgreSQL databases so AI-generated medical record text is not truncated.
-- Safe to run multiple times; changing TEXT to TEXT is a no-op in PostgreSQL.

ALTER TABLE medical_record
    ALTER COLUMN chief_complaint TYPE TEXT,
    ALTER COLUMN present_illness TYPE TEXT,
    ALTER COLUMN past_history TYPE TEXT,
    ALTER COLUMN diagnosis TYPE TEXT,
    ALTER COLUMN present_treat TYPE TEXT,
    ALTER COLUMN allergy TYPE TEXT,
    ALTER COLUMN physique TYPE TEXT,
    ALTER COLUMN proposal TYPE TEXT,
    ALTER COLUMN careful TYPE TEXT,
    ALTER COLUMN cure TYPE TEXT;
