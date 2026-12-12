-- 药品字典扩展字段（与 DrugItem 实体对齐，幂等）
-- 2026-12-12: drug_item 表缺少实体已有字段，导致 /prescription/*、/drug-stocks/* 查询报
-- "column is_antibiotic does not exist"。补齐列，不覆盖已有数据。
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS is_antibiotic BOOLEAN DEFAULT FALSE;
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS enabled BOOLEAN DEFAULT TRUE;
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS generic_name VARCHAR(120);
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS approval_number VARCHAR(80);
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS indication TEXT;
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS usage_instruction_default TEXT;
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS contraindication TEXT;
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS allergy_risk TEXT;
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS precautions TEXT;
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS stock_warning_threshold BIGINT DEFAULT 20;
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS stock_status VARCHAR(30) DEFAULT 'NORMAL';
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE drug_item ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;

UPDATE drug_item SET stock_status = CASE
    WHEN drug_stock IS NULL THEN 'NORMAL'
    WHEN drug_stock <= 0 THEN 'OUT'
    WHEN drug_stock <= COALESCE(stock_warning_threshold, 20) THEN 'LOW'
    ELSE 'NORMAL'
END
WHERE stock_status IS NULL OR stock_status = 'NORMAL';