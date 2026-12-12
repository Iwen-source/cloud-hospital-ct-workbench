-- 002 之后补：CT 工作台病历详情/报告需要处理意见、治疗建议与注意事项三列
-- 与 clinical-service 的 medical_record 保持一致；缺列时 /api/workbench/patients/{id} 会返回 503
ALTER TABLE medical_record ADD COLUMN IF NOT EXISTS proposal TEXT;
ALTER TABLE medical_record ADD COLUMN IF NOT EXISTS cure TEXT;
ALTER TABLE medical_record ADD COLUMN IF NOT EXISTS careful TEXT;

COMMENT ON COLUMN medical_record.proposal IS '处理意见';
COMMENT ON COLUMN medical_record.cure IS '治疗建议';
COMMENT ON COLUMN medical_record.careful IS '注意事项';