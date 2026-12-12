-- 演示数据：给「李医生 / 王医生」补今日与次日排班、预约、候诊队列、病历与费用
-- 幂等：固定主键 + ON CONFLICT DO NOTHING，可重复执行
-- 用法：psql -f scripts/seed-demo-today.sql（分别对 appointment_db 与 clinical_db 执行对应段落）

-- ============ appointment_db ============
\connect appointment_db

INSERT INTO schedule (schedule_id, regist_level_id, doctor_id, dept_id, doctor_name, dept_name, work_date, time_slot, total_quota, remain_quota, status)
VALUES
  (920000000901, 1, 2069294998218199043, 1, '李医生', '内科', current_date,     'MORNING',   24, 10, 'ACTIVE'),
  (920000000902, 2, 2069294998218199043, 1, '李医生', '内科', current_date,     'AFTERNOON', 18, 18, 'ACTIVE'),
  (920000000903, 1, 2069294998218199043, 1, '李医生', '内科', current_date + 1, 'MORNING',   24, 11, 'ACTIVE'),
  (920000000904, 2, 2069294998218199043, 1, '李医生', '内科', current_date + 2, 'MORNING',   24, 24, 'ACTIVE'),
  (920000000905, 2, 2069294998218199044, 2, '王医生', '外科', current_date + 1, 'MORNING',   24, 21, 'ACTIVE')
ON CONFLICT (schedule_id) DO NOTHING;

INSERT INTO appointment (appointment_id, patient_id, patient_name, schedule_id, work_date, doctor_name, dept_name, appointment_no, visit_number, status, source_type, booked_at, regist_money)
VALUES
  -- 今日 李医生：待诊 8
  (2140000000000000001, 820000000002, '吴景行', 920000000901, current_date, '李医生', '内科', '2026121200001', 1, 'WAITING',   'ONLINE',  now(), 50.00),
  (2140000000000000002, 820000000003, '谢若溪', 920000000901, current_date, '李医生', '内科', '2026121200002', 2, 'WAITING',   'ONLINE',  now(), 50.00),
  (2140000000000000003, 820000000004, '徐安宁', 920000000901, current_date, '李医生', '内科', '2026121200003', 3, 'WAITING',   'ONLINE',  now(), 50.00),
  (2140000000000000004, 820000000005, '袁书逸', 920000000901, current_date, '李医生', '内科', '2026121200004', 4, 'WAITING',   'WALK_IN', now(), 50.00),
  (2140000000000000005, 820000000006, '杜语棠', 920000000901, current_date, '李医生', '内科', '2026121200005', 5, 'WAITING',   'WALK_IN', now(), 50.00),
  (2140000000000000006, 820000000007, '曹明轩', 920000000901, current_date, '李医生', '内科', '2026121200006', 6, 'WAITING',   'ONLINE',  now(), 50.00),
  (2140000000000000007, 820000000008, '丁亦航', 920000000901, current_date, '李医生', '内科', '2026121200007', 7, 'WAITING',   'ONLINE',  now(), 50.00),
  (2140000000000000008, 820000000009, '潘嘉悦', 920000000901, current_date, '李医生', '内科', '2026121200008', 8, 'WAITING',   'ONLINE',  now(), 50.00),
  -- 今日 李医生：就诊中 2
  (2140000000000000009, 820000000010, '姜星妍', 920000000901, current_date, '李医生', '内科', '2026121200009', 9, 'DOCTORING', 'ONLINE',  now(), 50.00),
  (2140000000000000010, 820000000011, '夏晨曦', 920000000901, current_date, '李医生', '内科', '2026121200010', 10, 'DOCTORING', 'WALK_IN', now(), 50.00),
  -- 今日 李医生：已完成 2（配病历）
  (2140000000000000011, 820000000012, '傅浩然', 920000000901, current_date, '李医生', '内科', '2026121200011', 11, 'FINISHED', 'ONLINE',  now(), 50.00),
  (2140000000000000012, 820000000013, '钟可歆', 920000000901, current_date, '李医生', '内科', '2026121200012', 12, 'FINISHED', 'ONLINE',  now(), 50.00),
  -- 次日 李医生：待诊 7（含患者 周知夏）
  (2140000000000000013, 820000000001, '周知夏', 920000000903, current_date + 1, '李医生', '内科', '2026121300001', 1, 'WAITING', 'ONLINE', now(), 50.00),
  (2140000000000000014, 820000000014, '江言初', 920000000903, current_date + 1, '李医生', '内科', '2026121300002', 2, 'WAITING', 'ONLINE', now(), 50.00),
  (2140000000000000015, 820000000015, '崔映雪', 920000000903, current_date + 1, '李医生', '内科', '2026121300003', 3, 'WAITING', 'ONLINE', now(), 50.00),
  (2140000000000000016, 820000000016, '梁闻笙', 920000000903, current_date + 1, '李医生', '内科', '2026121300004', 4, 'WAITING', 'WALK_IN', now(), 50.00),
  (2140000000000000017, 820000000017, '侯沐阳', 920000000903, current_date + 1, '李医生', '内科', '2026121300005', 5, 'WAITING', 'ONLINE', now(), 50.00),
  (2140000000000000018, 820000000018, '卢舒然', 920000000903, current_date + 1, '李医生', '内科', '2026121300006', 6, 'WAITING', 'ONLINE', now(), 50.00),
  (2140000000000000019, 820000000019, '汪嘉木', 920000000903, current_date + 1, '李医生', '内科', '2026121300007', 7, 'WAITING', 'ONLINE', now(), 50.00),
  -- 次日 王医生：待诊 3
  (2140000000000000020, 820000000020, '任清和', 920000000905, current_date + 1, '王医生', '外科', '2026121300101', 1, 'WAITING', 'ONLINE', now(), 50.00),
  (2140000000000000021, 820000000021, '叶乐瑶', 920000000905, current_date + 1, '王医生', '外科', '2026121300102', 2, 'WAITING', 'ONLINE', now(), 50.00),
  (2140000000000000022, 820000000022, '马承泽', 920000000905, current_date + 1, '王医生', '外科', '2026121300103', 3, 'WAITING', 'ONLINE', now(), 50.00)
ON CONFLICT (appointment_id) DO NOTHING;

-- 今日候诊队列（与 8 位 WAITING 对应）
INSERT INTO waiting_queue (queue_id, appointment_id, patient_id, patient_name, schedule_id, work_date, queue_number, status)
VALUES
  (2140000000000000101, 2140000000000000001, 820000000002, '吴景行', 920000000901, current_date, 1, 'WAITING'),
  (2140000000000000102, 2140000000000000002, 820000000003, '谢若溪', 920000000901, current_date, 2, 'WAITING'),
  (2140000000000000103, 2140000000000000003, 820000000004, '徐安宁', 920000000901, current_date, 3, 'WAITING'),
  (2140000000000000104, 2140000000000000004, 820000000005, '袁书逸', 920000000901, current_date, 4, 'WAITING'),
  (2140000000000000105, 2140000000000000005, 820000000006, '杜语棠', 920000000901, current_date, 5, 'WAITING'),
  (2140000000000000106, 2140000000000000006, 820000000007, '曹明轩', 920000000901, current_date, 6, 'WAITING'),
  (2140000000000000107, 2140000000000000007, 820000000008, '丁亦航', 920000000901, current_date, 7, 'WAITING'),
  (2140000000000000108, 2140000000000000008, 820000000009, '潘嘉悦', 920000000901, current_date, 8, 'WAITING')
ON CONFLICT (queue_id) DO NOTHING;

-- 今日挂号费结算（收费端可见）
INSERT INTO settlement (settlement_id, appointment_id, patient_id, settlement_type, amount, settlement_method, settlement_time, operator_id, status)
VALUES
  (2140000000000000201, 2140000000000000011, 820000000012, 'REGISTRATION', 50.00, 'WECHAT', now(), 2001, 'PAID'),
  (2140000000000000202, 2140000000000000012, 820000000013, 'REGISTRATION', 50.00, 'ALIPAY', now(), 2001, 'PAID'),
  (2140000000000000203, 2140000000000000013, 820000000001, 'REGISTRATION', 50.00, 'WECHAT', now(), 2001, 'PAID')
ON CONFLICT (settlement_id) DO NOTHING;

-- ============ clinical_db ============
\connect clinical_db

INSERT INTO medical_record (record_id, appointment_id, patient_id, patient_name, doctor_id, doctor_name, chief_complaint, present_illness, past_history, allergy, physique, diagnosis, proposal, cure, careful, status, created_at, updated_at)
VALUES
  (970000000201, 2140000000000000011, 820000000012, '傅浩然', 2069294998218199043, '李医生',
   '反复胸闷 2 周，活动后加重', '2 周前无明显诱因出现胸闷，爬楼时明显，休息 5 分钟可缓解，无放射痛。',
   '高血压病史 5 年，规律服用氨氯地平', '否认药物过敏', '血压 146/92 mmHg，心率 78 次/分，律齐',
   '原发性高血压 2 级（中危）；胸闷待查', '完善心电图、心脏超声与血脂检查；氨氯地平维持，加用阿司匹林 100mg qd', '低盐低脂饮食，每周自测血压 3 次', '如出现持续胸痛超过 15 分钟立即急诊', 'COMPLETED', now() - interval '3 hour', now() - interval '3 hour'),
  (970000000202, 2140000000000000012, 820000000013, '钟可歆', 2069294998218199043, '李医生',
   '咽痛伴发热 3 天', '3 天前受凉后出现咽痛、发热，最高 38.6℃，自服布洛芬可暂退，伴乏力、食欲差。',
   '既往体健', '青霉素过敏', '体温 38.2℃，咽部充血，双侧扁桃体 II 度肿大，未见脓点',
   '急性化脓性扁桃体炎', '复查血常规与 CRP；改用阿奇霉素 0.5g qd × 5 天，含服西地碘片', '多饮温水，清淡饮食，注意休息', '体温持续 39℃ 以上或出现呼吸困难需复诊', 'COMPLETED', now() - interval '2 hour', now() - interval '2 hour')
ON CONFLICT (record_id) DO NOTHING;