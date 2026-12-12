-- 创建数据库
CREATE DATABASE appointment_db;

-- 切换到appointment_db数据库后执行以下SQL

-- 7. 医生排班表
CREATE TABLE schedule (
                          schedule_id BIGINT PRIMARY KEY,
                          regist_level_id INT,
                          doctor_id BIGINT NOT NULL,
                          dept_id BIGINT NOT NULL,
                          doctor_name VARCHAR(50) NOT NULL,
                          dept_name VARCHAR(50) NOT NULL,
                          work_date DATE NOT NULL,
                          time_slot VARCHAR(20) NOT NULL CHECK (time_slot IN ('MORNING', 'AFTERNOON', 'EVENING')),
                          total_quota INT NOT NULL CHECK (total_quota > 0),
                          remain_quota INT NOT NULL CHECK (remain_quota >= 0),
                          status VARCHAR(20) DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'FULL', 'CANCELLED')),
                          created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE schedule IS '医生排班表';
COMMENT ON COLUMN schedule.schedule_id IS '排班ID';
COMMENT ON COLUMN schedule.regist_level_id IS '挂号级别ID（来自 regist_level 表）';
COMMENT ON COLUMN schedule.doctor_id IS '医生ID（来自 auth-service）';
COMMENT ON COLUMN schedule.dept_id IS '科室ID（冗余，便于查询）';
COMMENT ON COLUMN schedule.doctor_name IS '医生姓名（冗余，便于查询）';
COMMENT ON COLUMN schedule.dept_name IS '科室名称（冗余，便于查询）';
COMMENT ON COLUMN schedule.work_date IS '出诊日期';
COMMENT ON COLUMN schedule.time_slot IS '时段：MORNING/AFTERNOON/EVENING';
COMMENT ON COLUMN schedule.total_quota IS '总号源数';
COMMENT ON COLUMN schedule.remain_quota IS '剩余号源数（最终以Redis为准）';
COMMENT ON COLUMN schedule.status IS '状态：ACTIVE/FULL/CANCELLED';


-- 8. 挂号记录表
CREATE TABLE appointment (
                             appointment_id BIGINT PRIMARY KEY,
                             patient_id BIGINT NOT NULL,
                             patient_name VARCHAR(30) NOT NULL,
                             schedule_id BIGINT NOT NULL REFERENCES schedule(schedule_id) ON DELETE RESTRICT,
                             work_date DATE NOT NULL,
                             doctor_name VARCHAR(50) NOT NULL,
                             dept_name VARCHAR(50) NOT NULL,
                             appointment_no VARCHAR(30) NOT NULL UNIQUE,
                             visit_number INT,
                             status VARCHAR(20) NOT NULL CHECK (status IN ('WAITING', 'DOCTORING', 'FINISHED', 'CANCELLED')),
                             source_type VARCHAR(20) DEFAULT 'ONLINE' CHECK (source_type IN ('ONLINE', 'WALK_IN')),
                             booked_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                             cancelled_at TIMESTAMP,
                             case_number VARCHAR(64),
                             regist_level_id INT,
                             settle_category_id INT,
                             is_book VARCHAR(4),
                             regist_method VARCHAR(20),
                             regist_money DECIMAL(8,2)
);

COMMENT ON TABLE appointment IS '挂号记录表';
COMMENT ON COLUMN appointment.appointment_id IS '挂号ID';
COMMENT ON COLUMN appointment.patient_id IS '患者ID（来自 auth-service）';
COMMENT ON COLUMN appointment.patient_name IS '患者姓名';
COMMENT ON COLUMN appointment.schedule_id IS '排班ID';
COMMENT ON COLUMN appointment.work_date IS '出诊日期（冗余）';
COMMENT ON COLUMN appointment.doctor_name IS '医生姓名（冗余）';
COMMENT ON COLUMN appointment.dept_name IS '科室名称（冗余）';
COMMENT ON COLUMN appointment.appointment_no IS '挂号单号（业务唯一标识）';
COMMENT ON COLUMN appointment.visit_number IS '就诊序号（同一天同一医生排号）';
COMMENT ON COLUMN appointment.status IS '状态：WAITING/DOCTORING/FINISHED/CANCELLED';
COMMENT ON COLUMN appointment.source_type IS '来源：ONLINE/WALK_IN';
COMMENT ON COLUMN appointment.booked_at IS '挂号时间';
COMMENT ON COLUMN appointment.cancelled_at IS '取消时间（若取消）';
COMMENT ON COLUMN appointment.case_number IS '病历号';
COMMENT ON COLUMN appointment.regist_level_id IS '挂号级别ID';
COMMENT ON COLUMN appointment.settle_category_id IS '结算类别ID';
COMMENT ON COLUMN appointment.is_book IS '病历本要否 是/否';
COMMENT ON COLUMN appointment.regist_method IS '收费方式：现金、银行卡、医保卡、微信、支付宝';
COMMENT ON COLUMN appointment.regist_money IS '挂号金额';

-- 9. 叫号队列表
CREATE TABLE waiting_queue (
                               queue_id BIGINT PRIMARY KEY,
                               appointment_id BIGINT NOT NULL UNIQUE REFERENCES appointment(appointment_id) ON DELETE CASCADE,
                               patient_id BIGINT NOT NULL,
                               patient_name VARCHAR(30) NOT NULL,
                               schedule_id BIGINT NOT NULL,
                               work_date DATE NOT NULL,
                               queue_number INT NOT NULL,
                               status VARCHAR(20) DEFAULT 'WAITING' CHECK (status IN ('WAITING', 'CALLED', 'FINISHED', 'SKIP')),
                               call_time TIMESTAMP,
                               finish_time TIMESTAMP
);

COMMENT ON TABLE waiting_queue IS '叫号队列表';
COMMENT ON COLUMN waiting_queue.queue_id IS '队列记录ID';
COMMENT ON COLUMN waiting_queue.appointment_id IS '挂号记录ID';
COMMENT ON COLUMN waiting_queue.patient_id IS '患者ID（来自 auth-service）';
COMMENT ON COLUMN waiting_queue.patient_name IS '患者姓名（冗余）';
COMMENT ON COLUMN waiting_queue.schedule_id IS '排班ID（冗余）';
COMMENT ON COLUMN schedule.work_date IS '出诊日期';
COMMENT ON COLUMN waiting_queue.queue_number IS '排队号码';
COMMENT ON COLUMN waiting_queue.status IS '状态：WAITING/CALLED/FINISHED/SKIP';
COMMENT ON COLUMN waiting_queue.call_time IS '叫号时间';
COMMENT ON COLUMN waiting_queue.finish_time IS '就诊完成时间';

-- 1. 挂号级别表 regist_level（新建）
-- =============================================
CREATE TABLE IF NOT EXISTS regist_level (
                                            id INT PRIMARY KEY GENERATED BY DEFAULT AS IDENTITY,
                                            regist_code VARCHAR(64) NOT NULL,
                                            regist_name VARCHAR(64) NOT NULL,
                                            regist_fee DECIMAL(8,2) DEFAULT 0,
                                            regist_quota INT DEFAULT 50,
                                            sequence_no INT DEFAULT 0,
                                            delmark INT DEFAULT 1,
                                            title VARCHAR(50)
);

COMMENT ON TABLE regist_level IS '挂号级别表';
COMMENT ON COLUMN regist_level.id IS 'ID';
COMMENT ON COLUMN regist_level.regist_code IS '号别编码';
COMMENT ON COLUMN regist_level.regist_name IS '号别名称，如：普通号、专家号、主任医师号';
COMMENT ON COLUMN regist_level.regist_fee IS '挂号费';
COMMENT ON COLUMN regist_level.regist_quota IS '挂号限额（每日最多挂号人数）';
COMMENT ON COLUMN regist_level.sequence_no IS '显示顺序号';
COMMENT ON COLUMN regist_level.delmark IS '生效标记 1-正常 0-已删除';
COMMENT ON COLUMN regist_level.title IS '职称';

-- 初始化数据
INSERT INTO regist_level (regist_code, regist_name, regist_fee, regist_quota, sequence_no, title) VALUES
                                                                                               ('PT', '普通号', 10.00, 50, 1, '住院医师,主治医师'),
                                                                                               ('ZJ', '专家号', 30.00, 30, 2, '副主任医师,主任医师'),
                                                                                               ('ZZYS', '主任医师号', 50.00, 20, 3, '主任医师');


CREATE TABLE settlement (
                            settlement_id     BIGINT PRIMARY KEY,                              -- 雪花算法生成
                            appointment_id    BIGINT NOT NULL,                                -- 挂号记录ID
                            patient_id        BIGINT NOT NULL,                                -- 患者ID
                            settlement_type   VARCHAR(20) NOT NULL CHECK (settlement_type IN ('REGISTRATION','EXAMINATION','DRUG')),
                            amount            DECIMAL(10,2) NOT NULL,                         -- 金额（正=收费，负=退费）
                            settlement_method VARCHAR(20) CHECK (settlement_method IN ('CASH','CARD','WECHAT','ALIPAY','MEDICAL')),
                            settlement_time   TIMESTAMP DEFAULT CURRENT_TIMESTAMP,            -- 结算时间
                            operator_id       BIGINT,                                         -- 收费员ID
                            status            VARCHAR(20) DEFAULT 'PAID' CHECK (status IN ('PAID','REFUNDED')),
                            refund_time       TIMESTAMP,                                      -- 退费时间
                            refund_reason     TEXT,                                           -- 退费原因
                            created_at        TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE settlement IS '结算记录表';
COMMENT ON COLUMN settlement.settlement_id IS '结算ID';
COMMENT ON COLUMN settlement.appointment_id IS '挂号记录ID';
COMMENT ON COLUMN settlement.patient_id IS '患者ID';
COMMENT ON COLUMN settlement.settlement_type IS '结算类型：REGISTRATION-挂号费/EXAMINATION-检查检验费/DRUG-药品费';
COMMENT ON COLUMN settlement.amount IS '金额（正数=收费，负数=退费）';
COMMENT ON COLUMN settlement.settlement_method IS '支付方式：CASH/CARD/WECHAT/ALIPAY/MEDICAL';
COMMENT ON COLUMN settlement.settlement_time IS '结算时间';
COMMENT ON COLUMN settlement.operator_id IS '收费员ID';
COMMENT ON COLUMN settlement.status IS '状态：PAID-已收费/REFUNDED-已退费';
COMMENT ON COLUMN settlement.refund_time IS '退费时间';
COMMENT ON COLUMN settlement.refund_reason IS '退费原因';
COMMENT ON COLUMN settlement.created_at IS '创建时间';

