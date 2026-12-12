-- =============================================
-- appointment_db 测试数据
-- 注意：先执行建表 SQL，再执行本文件
-- regist_level 使用自增 ID
-- schedule/appointment/waiting_queue 使用雪花 ID（这里手动指定测试ID）
-- =============================================

-- =============================================
-- 1. 挂号级别表 regist_level
-- =============================================
INSERT INTO regist_level (id, regist_code, regist_name, regist_fee, regist_quota, sequence_no, delmark)
VALUES
(1, 'PT',  '普通号',     10.00, 50, 1, 1),
(2, 'ZJ',  '专家号',     30.00, 30, 2, 1),
(3, 'ZZYS','主任医师号', 50.00, 20, 3, 1);

-- =============================================
-- 2. 排班表 schedule
-- =============================================
INSERT INTO schedule (schedule_id, doctor_id, dept_id, doctor_name, dept_name, work_date, time_slot, total_quota, remain_quota, status, regist_level_id)
VALUES
-- 赵医生（神经内科）- 未来一周出诊
(5001, 3001, 9,  '赵医生', '神经内科',   CURRENT_DATE, 'MORNING',   30, 25, 'ACTIVE', 1),
(5002, 3001, 9,  '赵医生', '神经内科',   CURRENT_DATE, 'AFTERNOON', 20, 18, 'ACTIVE', 2),
(5003, 3001, 9,  '赵医生', '神经内科',   CURRENT_DATE + 1, 'MORNING',   30, 30, 'ACTIVE', 2),
(5004, 3001, 9,  '赵医生', '神经内科',   CURRENT_DATE + 2, 'MORNING',   20, 20, 'ACTIVE', 3),

-- 钱医生（心血管内科）
(5005, 3002, 10, '钱医生', '心血管内科', CURRENT_DATE, 'MORNING',   25, 20, 'ACTIVE', 1),
(5006, 3002, 10, '钱医生', '心血管内科', CURRENT_DATE, 'AFTERNOON', 15, 12, 'ACTIVE', 2),
(5007, 3002, 10, '钱医生', '心血管内科', CURRENT_DATE + 1, 'MORNING',   25, 25, 'ACTIVE', 1),

-- 孙医生（内科）
(5008, 3003, 1,  '孙医生', '内科',       CURRENT_DATE, 'MORNING',   40, 35, 'ACTIVE', 1),
(5009, 3003, 1,  '孙医生', '内科',       CURRENT_DATE + 1, 'MORNING',   40, 40, 'ACTIVE', 1),
(5010, 3003, 1,  '孙医生', '内科',       CURRENT_DATE + 2, 'AFTERNOON', 30, 30, 'ACTIVE', 1),

-- 周医生（骨科）
(5011, 3004, 3,  '周医生', '骨科',       CURRENT_DATE, 'MORNING',   20, 15, 'ACTIVE', 3),
(5012, 3004, 3,  '周医生', '骨科',       CURRENT_DATE + 1, 'MORNING',   20, 20, 'ACTIVE', 3);

-- =============================================
-- 3. 挂号记录表 appointment
-- =============================================
INSERT INTO appointment (appointment_id, patient_id, patient_name, schedule_id, doctor_name, dept_name, appointment_no, visit_number, status, source_type, work_date, case_number)
VALUES
-- 张三挂了赵医生的号（已就诊）
(9001, 7001, '张三', 5001, '赵医生', '神经内科', '202606250001', 1, 'FINISHED',  'ONLINE', CURRENT_DATE - 1, 'C2026062507001'),
-- 李四挂了钱医生的号（就诊中）
(9002, 7002, '李四', 5005, '钱医生', '心血管内科', '202606250002', 1, 'DOCTORING', 'ONLINE', CURRENT_DATE,     'C2026062507002'),
-- 王五挂了孙医生的号（等待中）
(9003, 7003, '王五', 5008, '孙医生', '内科',       '202606250003', 2, 'WAITING',   'ONLINE', CURRENT_DATE,     'C2026062507003'),
-- 赵六挂了周医生的号（等待中）
(9004, 7004, '赵六', 5011, '周医生', '骨科',       '202606250004', 1, 'WAITING',   'ONLINE', CURRENT_DATE,     'C2026062507004'),
-- 孙七挂了赵医生的号（等待中）
(9005, 7005, '孙七', 5002, '赵医生', '神经内科',   '202606250005', 1, 'WAITING',   'ONLINE', CURRENT_DATE,     'C2026062507005'),
-- 张三挂了钱医生的号（已取消）
(9006, 7001, '张三', 5006, '钱医生', '心血管内科', '202606250006', 1, 'CANCELLED', 'ONLINE', CURRENT_DATE,     'C2026062507001');

-- =============================================
-- 4. 叫号队列表 waiting_queue
-- =============================================
INSERT INTO waiting_queue (queue_id, appointment_id, patient_id, patient_name, schedule_id, queue_number, status, work_date)
VALUES
-- 李四的就诊中队列
(9101, 9002, 7002, '李四', 5005, 1, 'CALLED',  CURRENT_DATE),
-- 王五等待中
(9102, 9003, 7003, '王五', 5008, 2, 'WAITING', CURRENT_DATE),
-- 赵六等待中
(9103, 9004, 7004, '赵六', 5011, 1, 'WAITING', CURRENT_DATE),
-- 孙七等待中
(9104, 9005, 7005, '孙七', 5002, 1, 'WAITING', CURRENT_DATE),
-- 张三已取消
(9105, 9006, 7001, '张三', 5006, 1, 'SKIP',    CURRENT_DATE);
