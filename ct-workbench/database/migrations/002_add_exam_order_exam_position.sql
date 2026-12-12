-- 检查申请单的检查部位字段补齐
-- 后端 WorkbenchService.patientImagingStudies / studySeries 查询 exam_order.exam_position，
-- 早期 schema.sql 未包含该列，全新部署时工作台“影像检查”接口会因缺列返回 503。
ALTER TABLE exam_order ADD COLUMN IF NOT EXISTS exam_position VARCHAR(255);