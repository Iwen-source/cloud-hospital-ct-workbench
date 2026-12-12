-- Common psychiatric drug catalog expansion.
-- This script is idempotent and intentionally does not add controlled sedative/hypnotic/stimulant drugs
-- such as alprazolam, clonazepam, diazepam, lorazepam, estazolam, zolpidem, eszopiclone or methylphenidate.

BEGIN;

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

WITH common_psych_drugs (
  drug_code, drug_name, generic_name, drug_type, drug_dosage, specification, unit, price, drug_stock,
  manufacturer, is_prescription, is_antibiotic, enabled, indication, usage_instruction_default,
  contraindication, allergy_risk, precautions, stock_warning_threshold, stock_status
) AS (
  VALUES
  ('PSY20260713-001','盐酸舍曲林片','舍曲林','精神科用药','片剂','50mg*14片','盒',38.00,120,'示例厂家',TRUE,FALSE,TRUE,'抑郁障碍、焦虑相关障碍等，需由医生结合诊断确认。','口服，剂量和疗程由医生根据病情逐步调整。','对本品过敏者禁用，合并用药需核对 5-羟色胺综合征风险。','可能出现皮疹、胃肠道不适或过敏反应。','起效需要时间，治疗初期需关注病情变化和自伤风险。',20,'NORMAL'),
  ('PSY20260713-002','草酸艾司西酞普兰片','艾司西酞普兰','精神科用药','片剂','10mg*14片','盒',55.00,120,'示例厂家',TRUE,FALSE,TRUE,'抑郁障碍、焦虑相关障碍等，需由医生结合诊断确认。','口服，剂量和疗程由医生根据病情逐步调整。','对本品过敏者禁用，QT 间期延长风险患者需谨慎。','可能出现皮疹、胃肠道不适或过敏反应。','起效需要时间，关注病情变化、自伤风险及与其他 5-羟色胺药物相互作用。',20,'NORMAL'),
  ('PSY20260713-003','盐酸氟西汀胶囊','氟西汀','精神科用药','胶囊剂','20mg*14粒','盒',42.00,100,'示例厂家',TRUE,FALSE,TRUE,'抑郁障碍等，需由医生结合诊断确认。','口服，剂量和疗程由医生根据病情逐步调整。','对本品过敏者禁用，与 MAOI 合用需严格禁忌。','可能出现皮疹、胃肠道不适或过敏反应。','半衰期较长，起效需要时间，关注自伤风险、激活反应和相互作用。',20,'NORMAL'),
  ('PSY20260713-004','盐酸帕罗西汀片','帕罗西汀','精神科用药','片剂','20mg*14片','盒',46.00,100,'示例厂家',TRUE,FALSE,TRUE,'抑郁障碍、焦虑相关障碍等，需由医生结合诊断确认。','口服，剂量和疗程由医生根据病情逐步调整。','对本品过敏者禁用，与 MAOI 合用需严格禁忌。','可能出现皮疹、胃肠道不适或过敏反应。','注意停药反应、嗜睡和相互作用，治疗初期关注病情变化和自伤风险。',20,'NORMAL'),
  ('PSY20260713-005','马来酸氟伏沙明片','氟伏沙明','精神科用药','片剂','50mg*30片','盒',68.00,80,'示例厂家',TRUE,FALSE,TRUE,'抑郁障碍、强迫相关症状等，需由医生结合诊断确认。','口服，剂量和疗程由医生根据病情逐步调整。','对本品过敏者禁用，与 MAOI 或禁忌合并药物同用需避免。','可能出现皮疹、胃肠道不适或过敏反应。','关注相互作用、镇静和胃肠反应，治疗初期需关注病情变化。',20,'NORMAL'),
  ('PSY20260713-006','盐酸度洛西汀肠溶胶囊','度洛西汀','精神科用药','肠溶胶囊','30mg*14粒','盒',78.00,100,'示例厂家',TRUE,FALSE,TRUE,'抑郁障碍、焦虑相关障碍或神经病理性疼痛等，需由医生确认。','口服，肠溶制剂不得压碎，剂量由医生调整。','对本品过敏者禁用，严重肝肾功能异常者需谨慎或禁用。','可能出现皮疹、胃肠道不适或过敏反应。','注意血压、肝功能、停药反应和 5-羟色胺相关相互作用。',20,'NORMAL'),
  ('PSY20260713-007','盐酸文拉法辛缓释胶囊','文拉法辛','精神科用药','缓释胶囊','75mg*14粒','盒',72.00,100,'示例厂家',TRUE,FALSE,TRUE,'抑郁障碍、焦虑相关障碍等，需由医生结合诊断确认。','口服，缓释制剂不得压碎，剂量由医生逐步调整。','对本品过敏者禁用，血压控制不佳者需谨慎。','可能出现皮疹、胃肠道不适或过敏反应。','注意血压、心率、停药反应和相互作用，治疗初期关注自伤风险。',20,'NORMAL'),
  ('PSY20260713-008','米氮平片','米氮平','精神科用药','片剂','15mg*20片','盒',58.00,80,'示例厂家',TRUE,FALSE,TRUE,'抑郁障碍等，需由医生结合诊断确认。','口服，剂量和用药时间由医生根据病情调整。','对本品过敏者禁用，合并镇静药物需谨慎。','可能出现皮疹、嗜睡、体重增加或过敏反应。','注意嗜睡、体重和代谢变化，治疗初期关注病情变化。',20,'NORMAL'),
  ('PSY20260713-009','盐酸曲唑酮片','曲唑酮','精神科用药','片剂','50mg*20片','盒',52.00,80,'示例厂家',TRUE,FALSE,TRUE,'抑郁相关症状或睡眠问题等，需由医生结合诊断确认。','口服，剂量和用药时间由医生根据病情调整。','对本品过敏者禁用，心血管风险患者需谨慎。','可能出现皮疹、头晕、嗜睡或过敏反应。','注意镇静、体位性低血压、心电风险和药物相互作用。',20,'NORMAL'),
  ('PSY20260713-010','利培酮片','利培酮','精神科用药','片剂','1mg*20片','盒',35.00,100,'示例厂家',TRUE,FALSE,TRUE,'精神病性症状、双相相关症状等，需由精神科或有资质医生确认。','口服，剂量由医生根据症状和耐受性逐步调整。','对本品过敏者禁用，帕金森病、癫痫或心血管风险者需谨慎。','可能出现皮疹、锥体外系反应或过敏反应。','注意体重、血糖、血脂、泌乳素、锥体外系反应和心电风险。',20,'NORMAL'),
  ('PSY20260713-011','奥氮平片','奥氮平','精神科用药','片剂','5mg*14片','盒',64.00,100,'示例厂家',TRUE,FALSE,TRUE,'精神病性症状、双相相关症状等，需由精神科或有资质医生确认。','口服，剂量由医生根据症状和耐受性调整。','对本品过敏者禁用，糖脂代谢异常患者需谨慎。','可能出现皮疹、嗜睡、体重增加或过敏反应。','重点监测体重、血糖、血脂、镇静和锥体外系反应。',20,'NORMAL'),
  ('PSY20260713-012','富马酸喹硫平片','喹硫平','精神科用药','片剂','25mg*20片','盒',48.00,100,'示例厂家',TRUE,FALSE,TRUE,'精神病性症状、双相相关症状等，需由精神科或有资质医生确认。','口服，剂量由医生根据症状和耐受性调整。','对本品过敏者禁用，心血管风险或明显镇静风险者需谨慎。','可能出现皮疹、嗜睡、体位性低血压或过敏反应。','注意镇静、体位性低血压、体重、血糖、血脂和心电风险。',20,'NORMAL'),
  ('PSY20260713-013','阿立哌唑片','阿立哌唑','精神科用药','片剂','5mg*14片','盒',88.00,80,'示例厂家',TRUE,FALSE,TRUE,'精神病性症状、双相相关症状等，需由精神科或有资质医生确认。','口服，剂量由医生根据症状和耐受性调整。','对本品过敏者禁用，冲动控制问题或癫痫风险者需谨慎。','可能出现皮疹、静坐不能或过敏反应。','注意静坐不能、激越、失眠、冲动控制问题及其他不良反应。',20,'NORMAL'),
  ('PSY20260713-014','氨磺必利片','氨磺必利','精神科用药','片剂','0.2g*20片','盒',76.00,80,'示例厂家',TRUE,FALSE,TRUE,'精神病性症状等，需由精神科或有资质医生确认。','口服，剂量由医生根据症状和耐受性调整。','对本品过敏者禁用，泌乳素相关肿瘤或严重肾功能异常者需谨慎。','可能出现皮疹、锥体外系反应或过敏反应。','注意泌乳素、锥体外系反应、肾功能调整和心电风险。',20,'NORMAL'),
  ('PSY20260713-015','碳酸锂片','碳酸锂','精神科用药','片剂','0.25g*100片','瓶',32.00,60,'示例厂家',TRUE,FALSE,TRUE,'双相障碍相关治疗等，必须由医生结合检查和监测条件确认。','口服，剂量必须由医生根据血药浓度和耐受性调整。','对本品过敏者禁用，严重肾功能不全、明显脱水或钠耗竭等情况需禁用或谨慎。','可能出现皮疹、胃肠不适、震颤或过敏反应。','必须提示血药浓度、肾功能、甲状腺功能和中毒风险，注意脱水、低钠和相互作用。',20,'NORMAL'),
  ('PSY20260713-016','丙戊酸钠缓释片','丙戊酸钠','精神科用药','缓释片','0.5g*30片','盒',58.00,80,'示例厂家',TRUE,FALSE,TRUE,'双相障碍相关治疗或癫痫相关用药等，需医生确认。','口服，缓释制剂不得压碎，剂量由医生结合监测调整。','对本品过敏者禁用，严重肝病、妊娠相关风险需严格评估。','可能出现皮疹、胃肠不适、肝功能异常或过敏反应。','注意肝功能、血常规、血药浓度、体重变化和妊娠风险。',20,'NORMAL'),
  ('PSY20260713-017','拉莫三嗪片','拉莫三嗪','精神科用药','片剂','25mg*30片','盒',66.00,80,'示例厂家',TRUE,FALSE,TRUE,'双相障碍相关治疗或癫痫相关用药等，需医生确认。','口服，必须按医生方案逐渐加量。','对本品过敏者禁用，既往严重皮疹或合并丙戊酸钠等情况需谨慎。','可能出现皮疹，严重皮肤反应需立即评估。','必须提示皮疹和严重皮肤反应风险，需要逐渐加量并避免自行加量。',20,'NORMAL'),
  ('PSY20260713-018','盐酸丁螺环酮片','丁螺环酮','精神科用药','片剂','5mg*20片','盒',30.00,100,'示例厂家',TRUE,FALSE,TRUE,'焦虑相关症状等，需由医生结合诊断确认。','口服，剂量和疗程由医生根据病情调整。','对本品过敏者禁用，合并 MAOI 等药物需谨慎。','可能出现皮疹、头晕、胃肠不适或过敏反应。','并非即时起效的急救药物，需规律用药并关注相互作用。',20,'NORMAL')
)
INSERT INTO drug_item (
  drug_code, drug_name, generic_name, drug_type, drug_dosage, specification, unit, price, drug_stock,
  manufacturer, is_prescription, is_antibiotic, enabled, indication, usage_instruction_default,
  contraindication, allergy_risk, precautions, stock_warning_threshold, stock_status,
  creation_date, created_at, updated_at
)
SELECT
  drug_code, drug_name, generic_name, drug_type, drug_dosage, specification, unit, price, drug_stock,
  manufacturer, is_prescription, is_antibiotic, enabled, indication, usage_instruction_default,
  contraindication, allergy_risk, precautions, stock_warning_threshold, stock_status,
  CURRENT_DATE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM common_psych_drugs
ON CONFLICT (drug_name) DO UPDATE SET
  generic_name = COALESCE(drug_item.generic_name, EXCLUDED.generic_name),
  drug_type = COALESCE(drug_item.drug_type, EXCLUDED.drug_type),
  drug_dosage = COALESCE(drug_item.drug_dosage, EXCLUDED.drug_dosage),
  specification = COALESCE(drug_item.specification, EXCLUDED.specification),
  unit = COALESCE(drug_item.unit, EXCLUDED.unit),
  manufacturer = COALESCE(drug_item.manufacturer, EXCLUDED.manufacturer),
  is_prescription = COALESCE(drug_item.is_prescription, EXCLUDED.is_prescription),
  is_antibiotic = COALESCE(drug_item.is_antibiotic, EXCLUDED.is_antibiotic),
  enabled = COALESCE(drug_item.enabled, EXCLUDED.enabled),
  indication = COALESCE(drug_item.indication, EXCLUDED.indication),
  usage_instruction_default = COALESCE(drug_item.usage_instruction_default, EXCLUDED.usage_instruction_default),
  contraindication = COALESCE(drug_item.contraindication, EXCLUDED.contraindication),
  allergy_risk = COALESCE(drug_item.allergy_risk, EXCLUDED.allergy_risk),
  precautions = COALESCE(drug_item.precautions, EXCLUDED.precautions),
  stock_warning_threshold = COALESCE(drug_item.stock_warning_threshold, EXCLUDED.stock_warning_threshold),
  stock_status = CASE
    WHEN drug_item.drug_stock IS NULL THEN COALESCE(drug_item.stock_status, EXCLUDED.stock_status)
    WHEN drug_item.drug_stock <= 0 THEN 'OUT_OF_STOCK'
    WHEN drug_item.drug_stock <= COALESCE(drug_item.stock_warning_threshold, EXCLUDED.stock_warning_threshold, 20) THEN 'LOW'
    ELSE 'NORMAL'
  END,
  updated_at = CURRENT_TIMESTAMP;

COMMIT;

-- Rollback example, run manually only after confirming these demo drugs are not referenced by prescriptions:
-- BEGIN;
-- DELETE FROM drug_item
-- WHERE drug_code LIKE 'PSY20260713-%'
--   AND NOT EXISTS (
--     SELECT 1 FROM prescription p WHERE p.drug_id = drug_item.drug_id
--   );
-- COMMIT;
