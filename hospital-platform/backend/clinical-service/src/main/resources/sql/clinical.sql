CREATE DATABASE clinical_db;
CREATE TABLE medical_record (
    -- 基础主键与关联信息
                                record_id BIGINT PRIMARY KEY,
                                appointment_id BIGINT NOT NULL UNIQUE,
                                patient_id BIGINT NOT NULL,
                                patient_name VARCHAR(20) NOT NULL,
                                doctor_id BIGINT NOT NULL,
                                doctor_name VARCHAR(20) NOT NULL,

    -- 病历核心内容
                                chief_complaint TEXT,             -- 主诉
                                present_illness TEXT,             -- 现病史
                                past_history TEXT,                -- 既往史
                                allergy TEXT,                     -- 过敏史
                                physique TEXT,                    -- 体格检查
                                present_treat TEXT,               -- 现病治疗情况

    -- 诊断与建议
                                diagnosis TEXT,                   -- 诊断结果（建议存ICD-10编码+文本）
                                ai_suggestion JSONB,              -- AI辅助诊断建议（结构化存储）
                                proposal TEXT,                    -- 检查/检验建议
                                cure TEXT,                        -- 处理意见/治疗方案
                                careful TEXT,                     -- 注意事项/医嘱

    -- 状态与时间戳
                                status VARCHAR(20) DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','DIAGNOSED', 'COMPLETED')),
                                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 表与字段注释
COMMENT ON TABLE medical_record IS '电子病历表';
COMMENT ON COLUMN medical_record.record_id IS '病历ID';
COMMENT ON COLUMN medical_record.appointment_id IS '关联挂号记录ID（逻辑外键，来自 appointment-service）';
COMMENT ON COLUMN medical_record.patient_id IS '患者ID（冗余字段，便于查询）';
COMMENT ON COLUMN medical_record.patient_name IS '患者姓名（冗余字段）';
COMMENT ON COLUMN medical_record.doctor_id IS '医生ID（冗余字段）';
COMMENT ON COLUMN medical_record.doctor_name IS '医生姓名（冗余字段）';
COMMENT ON COLUMN medical_record.chief_complaint IS '主诉：患者感受最主要的痛苦及持续时间';
COMMENT ON COLUMN medical_record.present_illness IS '现病史：本次疾病的发生、发展、演变和诊治经过';
COMMENT ON COLUMN medical_record.past_history IS '既往史：患者过去的健康状况和曾患疾病情况';
COMMENT ON COLUMN medical_record.allergy IS '过敏史：药物或食物过敏情况';
COMMENT ON COLUMN medical_record.physique IS '体格检查：生命体征及各系统检查结果';
COMMENT ON COLUMN medical_record.present_treat IS '现病治疗情况：院外或本院已进行的治疗措施';
COMMENT ON COLUMN medical_record.diagnosis IS '诊断结果：初步诊断或确诊结果';
COMMENT ON COLUMN medical_record.ai_suggestion IS 'AI辅助诊断建议：包含疑似疾病、推荐检查等结构化数据';
COMMENT ON COLUMN medical_record.proposal IS '检查/检验建议：医生建议进行的进一步检查项目';
COMMENT ON COLUMN medical_record.cure IS '处理意见：具体的治疗方案、用药建议或手术计划';
COMMENT ON COLUMN medical_record.careful IS '注意事项：复诊时间、饮食禁忌、生活指导等';
COMMENT ON COLUMN medical_record.status IS '病历状态：DRAFT(草稿)/DIAGNOSED(已诊断)/COMPLETED(已完成)';

-- 表注释：处方表 - 记录医生开具的药品详情
CREATE TABLE prescription (
    -- 基础与关联信息
                              prescription_id BIGSERIAL PRIMARY KEY,
                              record_id BIGINT NOT NULL REFERENCES medical_record(record_id), -- 关联的病历ID

    -- 药品信息与快照
                              drug_id BIGINT NOT NULL,              -- 药品字典ID
                              drug_name VARCHAR(100) NOT NULL,      -- 药品通用名 (开单时的快照，防止字典修改导致历史数据异常)

    -- 用药指导
                              dosage VARCHAR(50) NOT NULL,          -- 单次剂量 (如：10mg)
                              frequency VARCHAR(50) NOT NULL,       -- 用药频率 (如：bid, tid, qd)
                              usage_instruction VARCHAR(200),       -- 用法说明 (如：饭后口服、睡前服用)
                              days_supply INT NOT NULL,             -- 开药天数
                              quantity INT NOT NULL,                -- 总数量 (如：20片)

    -- 状态与流转追踪
                              drug_state VARCHAR(20) DEFAULT 'UNDISPENSED' CHECK (drug_state IN ('UNDISPENSED', 'DISPENSED', 'CANCELLED')), -- 发药状态
                              creation_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP, -- 开立时间
                              dispensed_at TIMESTAMP,               -- 实际发药时间
                              dispensed_by BIGINT                   -- 发药人员ID (药师)
);

-- 表与字段注释
COMMENT ON TABLE prescription IS '处方明细表：记录患者单次就诊开具的药品明细及发药状态';
COMMENT ON COLUMN prescription.prescription_id IS '处方明细ID';
COMMENT ON COLUMN prescription.record_id IS '关联的电子病历ID';
COMMENT ON COLUMN prescription.drug_id IS '药品字典ID';
COMMENT ON COLUMN prescription.drug_name IS '药品名称快照：记录开单时的名称，保证历史数据准确性';
COMMENT ON COLUMN prescription.dosage IS '单次剂量：如10mg、1片';
COMMENT ON COLUMN prescription.frequency IS '用药频率：如bid(每日两次)、tid(每日三次)';
COMMENT ON COLUMN prescription.usage_instruction IS '用法说明：如饭后口服、外用涂抹等';
COMMENT ON COLUMN prescription.days_supply IS '开药天数：用于计算总数量及医保审核';
COMMENT ON COLUMN prescription.quantity IS '发药总数量：如20片、2瓶';
COMMENT ON COLUMN prescription.drug_state IS '发药状态：UNDISPENSED(未发药), DISPENSED(已发药), CANCELLED(已作废)';
COMMENT ON COLUMN prescription.creation_time IS '开立时间：医生开具处方的时间';
COMMENT ON COLUMN prescription.dispensed_at IS '发药时间：药师实际发药的时间';
COMMENT ON COLUMN prescription.dispensed_by IS '发药人员ID：记录实际发药的药师，用于责任追溯';

-- 添加表注释
COMMENT ON TABLE prescription IS '处方表：记录病历中开具的具体药品及用法';

-- 表注释：检查申请单表 - 记录医生开具的影像或检验检查项目
CREATE TABLE exam_order (
    -- 基础与关联信息
                            exam_order_id BIGSERIAL PRIMARY KEY,
                            record_id BIGINT NOT NULL REFERENCES medical_record(record_id), -- 关联的病历ID
                            appointment_id BIGINT,                -- 挂号ID（便于追溯是哪次挂号产生的费用）
                            exam_item_id BIGINT NOT NULL,         -- 检查/检验/处置项目字典ID

    -- 项目快照与部位
                            item_name VARCHAR(100) NOT NULL,      -- 项目名称 (开单时的快照，防止字典修改导致历史数据异常)
                            exam_position VARCHAR(255),           -- 检查/检验/处置部位 (如：左上肺、左下肢)
                            exam_notes TEXT,                      -- 特殊要求/检查目的 (如：增强CT、需空腹)

    -- 人员流转追踪
                            request_employee_id BIGINT,           -- 开立人员ID (通常是门诊医生)
                            result_employee_id BIGINT,            -- 结果录入/审核人员ID (如：出具报告的诊断医生)

    -- 状态与时间戳
                            status VARCHAR(20) DEFAULT 'ORDERED' CHECK (status IN ('ORDERED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')), -- 申请单状态
                            ordered_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, -- 开单时间
                            result_time TIMESTAMP,                -- 结果录入/审核完成时间

    -- 结果与备注
                            result_summary TEXT,                  -- 结果摘要 (检查完成后回写，或关联到专门的报告表)
                            remark VARCHAR(512)                   -- 备注信息
);

-- 表与字段注释
COMMENT ON TABLE exam_order IS '医技申请单表：记录病历中开具的检查、检验及处置项目的全生命周期状态';
COMMENT ON COLUMN exam_order.exam_order_id IS '申请单ID';
COMMENT ON COLUMN exam_order.record_id IS '关联的电子病历ID';
COMMENT ON COLUMN exam_order.appointment_id IS '关联的挂号记录ID';
COMMENT ON COLUMN exam_order.exam_item_id IS '医技项目字典ID';
COMMENT ON COLUMN exam_order.item_name IS '项目名称快照：记录开单时的名称，保证历史数据准确性';
COMMENT ON COLUMN exam_order.exam_position IS '具体部位：如左上肺、左下肢等';
COMMENT ON COLUMN exam_order.exam_notes IS '特殊要求：如增强CT、需憋尿等临床嘱托';
COMMENT ON COLUMN exam_order.request_employee_id IS '开立人员ID：记录开具该申请的医生';
COMMENT ON COLUMN exam_order.result_employee_id IS '结果录入人员ID：记录审核并发布报告的医生';
COMMENT ON COLUMN exam_order.status IS '单据状态：ORDERED(已开立), IN_PROGRESS(执行中), COMPLETED(已完成), CANCELLED(已作废)';
COMMENT ON COLUMN exam_order.ordered_at IS '开单时间';
COMMENT ON COLUMN exam_order.result_time IS '结果出具时间：用于统计医技科室的报告时效(TAT)';
COMMENT ON COLUMN exam_order.result_summary IS '结果摘要：简要结论或关联详细报告表的ID';
COMMENT ON COLUMN exam_order.remark IS '备注：其他需要补充说明的信息';
-- 表注释：药品基础字典表 - 维护院内可用的药品基础信息
CREATE TABLE drug_item (
    -- 基础标识信息
                           drug_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                           drug_code VARCHAR(255),             -- 药品编码（如：国家医保编码或院内自定义编码）
                           drug_name VARCHAR(100) NOT NULL UNIQUE, -- 药品通用名

    -- 药品属性
                           drug_type VARCHAR(64),              -- 药品大类（如：西药、中成药、中药饮片）
                           drug_dosage VARCHAR(64),            -- 剂型（如：片剂、胶囊、注射液）
                           specification VARCHAR(100),         -- 规格 (如：10mg/片)
                           unit VARCHAR(10),                   -- 最小发药单位 (片、瓶、支)

    -- 价格与库存
                           price DECIMAL(10,2),                -- 单价 (元)
                           drug_stock BIGINT,                  -- 当前库存数量

    -- 业务规则与溯源
                           manufacturer VARCHAR(100),          -- 生产厂家
                           is_prescription BOOLEAN DEFAULT TRUE, -- 是否为处方药（控制患者端是否可直接购买）
                           creation_date DATE DEFAULT CURRENT_DATE -- 药品建档/入库日期
);

-- 表与字段注释
COMMENT ON TABLE drug_item IS '药品字典表：维护系统内所有药品的基础属性、价格及库存数据';
COMMENT ON COLUMN drug_item.drug_id IS '药品ID（自增主键）';
COMMENT ON COLUMN drug_item.drug_code IS '药品编码：用于与外部医保系统或财务系统对接的唯一标识';
COMMENT ON COLUMN drug_item.drug_name IS '药品通用名：如阿莫西林胶囊';
COMMENT ON COLUMN drug_item.drug_type IS '药品大类：如西药、中成药、中药饮片等';
COMMENT ON COLUMN drug_item.drug_dosage IS '药剂类型：如片剂、胶囊、注射液、颗粒剂等';
COMMENT ON COLUMN drug_item.specification IS '药品规格：如10mg/片、0.25g*12粒/盒';
COMMENT ON COLUMN drug_item.unit IS '发药单位：如片、瓶、支、盒';
COMMENT ON COLUMN drug_item.price IS '药品单价（元）';
COMMENT ON COLUMN drug_item.drug_stock IS '当前库存数量（实时扣减）';
COMMENT ON COLUMN drug_item.manufacturer IS '生产厂家名称';
COMMENT ON COLUMN drug_item.is_prescription IS '是否处方药：TRUE为处方药，FALSE为非处方药(OTC)';
COMMENT ON COLUMN drug_item.creation_date IS '药品建档日期';
-- 表注释：检查项目字典表 - 维护院内可用的检查项目基础信息
CREATE TABLE exam_item (
    -- 基础信息
                           exam_item_id BIGSERIAL PRIMARY KEY,
                           tech_code VARCHAR(64),              -- 项目编码（如：CT001，便于HIS系统对接）
                           exam_name VARCHAR(100) NOT NULL UNIQUE, -- 项目名称 (如：头部CT平扫)
                           exam_type VARCHAR(20) NOT NULL DEFAULT 'IMAGING', -- 医技类型
                           body_part VARCHAR(50),              -- 检查部位 (头部、胸部等)

    -- 费用与执行科室
                           price DECIMAL(10,2),                -- 价格 (元)
                           price_type VARCHAR(64),             -- 费用分类（如：医保类、自费、新农保、公费用）
                           deptment_id INT,                    -- 执行科室ID（关联科室字典表）

    -- 业务说明
                           preparation TEXT                    -- 检查前准备说明（如：需空腹、需憋尿等）
);

-- 表与字段注释
COMMENT ON TABLE exam_item IS '医技项目字典表：维护系统内所有检查、检验及处置项目的基础数据';
COMMENT ON COLUMN exam_item.exam_item_id IS '项目ID';
COMMENT ON COLUMN exam_item.tech_code IS '项目编码：用于与外部HIS系统或财务系统对接的唯一标识';
COMMENT ON COLUMN exam_item.exam_name IS '项目名称：如头部CT平扫、血常规等';
COMMENT ON COLUMN exam_item.exam_type IS '医技类型：IMAGING(影像检查), LAB(实验室检验), TREATMENT(治疗处置)';
COMMENT ON COLUMN exam_item.body_part IS '检查部位：如头部、胸部、腹部等';
COMMENT ON COLUMN exam_item.price IS '项目单价（元）';
COMMENT ON COLUMN exam_item.price_type IS '费用分类如：医保类、自费、新农保、公费用';
COMMENT ON COLUMN exam_item.deptment_id IS '执行科室ID：指定该项目由哪个科室（如放射科、检验科）执行';
COMMENT ON COLUMN exam_item.preparation IS '检查前准备说明：如需要空腹、需憋尿、需家属陪同等注意事项';


CREATE TABLE IF NOT EXISTS disease (
                                       id INT PRIMARY KEY GENERATED BY DEFAULT AS IDENTITY,
                                       disease_code VARCHAR(64),
                                       disease_name VARCHAR(255) NOT NULL,
                                       disease_icd VARCHAR(64),
                                       disease_category VARCHAR(64)
);

COMMENT ON TABLE disease IS '疾病表';
COMMENT ON COLUMN disease.id IS '疾病ID';
COMMENT ON COLUMN disease.disease_code IS '疾病助记编码';
COMMENT ON COLUMN disease.disease_name IS '疾病名称';
COMMENT ON COLUMN disease.disease_icd IS '国际ICD编码';
COMMENT ON COLUMN disease.disease_category IS '疾病所属分类';



CREATE TABLE IF NOT EXISTS medical_record_disease (
                                                      medical_record_id BIGINT NOT NULL,
                                                      disease_id INT NOT NULL,
                                                      PRIMARY KEY (medical_record_id, disease_id)
);

COMMENT ON TABLE medical_record_disease IS '病历首页疾病关联表';
COMMENT ON COLUMN medical_record_disease.medical_record_id IS '病历ID';
COMMENT ON COLUMN medical_record_disease.disease_id IS '疾病ID';
