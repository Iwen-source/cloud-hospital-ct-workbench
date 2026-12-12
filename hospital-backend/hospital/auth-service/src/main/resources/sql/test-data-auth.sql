-- =============================================
-- auth_db 测试数据
-- 注意：先执行建表 SQL，再执行本文件
-- 所有用户密码默认为 123456 (BCrypt 加密)
-- =============================================

-- =============================================
-- 1. 科室表 department
-- =============================================
INSERT INTO department (dept_id, dept_name, dept_code, dept_type, description, delmark)
VALUES
(1,  '内科',     'NK',  '临床科室', '诊治内科系统疾病',  1),
(2,  '外科',     'WK',  '临床科室', '诊治外科系统疾病',  1),
(3,  '骨科',     'GK',  '临床科室', '诊治骨骼关节疾病',  1),
(4,  '儿科',     'EK',  '临床科室', '诊治儿童疾病',      1),
(5,  '妇产科',   'FCK', '临床科室', '诊治妇科产科疾病',  1),
(6,  '眼科',     'YK',  '临床科室', '诊治眼科疾病',      1),
(7,  '耳鼻喉科', 'EBH', '临床科室', '诊治耳鼻喉疾病',    1),
(8,  '皮肤科',   'PFK', '临床科室', '诊治皮肤疾病',      1),
(9,  '神经内科', 'SJNK','临床科室', '诊治神经系统疾病',  1),
(10, '心血管内科','XXGNK','临床科室','诊治心血管疾病',    1),
(11, '影像科',   'YXK', '医技科室', 'CT、X光、MRI等检查', 1),
(12, '检验科',   'JYK', '医技科室', '血常规、生化等检验', 1),
(13, '药房',     'YF',  '医技科室', '药品管理与发放',    1);

-- =============================================
-- 2. 结算类别表 settle_category
-- =============================================
INSERT INTO settle_category (id, settle_code, settle_name, sequence_no, delmark)
VALUES
(1, 'ZIFEI',    '自费',   1, 1),
(2, 'YIBAO',    '医保',   2, 1),
(3, 'XINNONGHE','新农合', 3, 1),
(4, 'GONGFEI',  '公费',   4, 1);

-- =============================================
-- 3. 用户表 users
-- password_hash 均为 "123456" 的 BCrypt 加密值
-- =============================================
INSERT INTO users (user_id, phone, password_hash, user_type, real_name, id_card_no, status)
VALUES
-- 管理员（排班管理员）
(1001, '13800001001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'ADMIN', '张管理', '110101199001011234', 'ACTIVE'),

-- 挂号收费员
(2001, '13800002001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'CASHIER', '李收费', '110101199002021235', 'ACTIVE'),
(2002, '13800002002', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'CASHIER', '王收费', '110101199003031236', 'ACTIVE'),

-- 门诊医生
(3001, '13800003001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '赵医生', '110101198001011201', 'ACTIVE'),
(3002, '13800003002', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '钱医生', '110101198002021202', 'ACTIVE'),
(3003, '13800003003', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '孙医生', '110101198003031203', 'ACTIVE'),
(3004, '13800003004', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '周医生', '110101198004041204', 'ACTIVE'),

-- 检查医生（影像科）
(4001, '13800004001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '吴检查', '110101197001011101', 'ACTIVE'),
(4002, '13800004002', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '郑检查', '110101197002021102', 'ACTIVE'),
(4003, '13800004003', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '王影像', '110101197003031103', 'ACTIVE'),

-- 检验医生（检验科）
(4101, '13800004101', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '陈检验', '110101197004041104', 'ACTIVE'),
(4102, '13800004102', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '林检验', '110101197005051105', 'ACTIVE'),

-- 处置医生
(5001, '13800005001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '冯处置', '110101197501011301', 'ACTIVE'),
(5002, '13800005002', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '何处置', '110101197502021302', 'ACTIVE'),

-- 药库医生
(6001, '13800006001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '褚药库', '110101196501011401', 'ACTIVE'),
(6002, '13800006002', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '卫药房', '110101196502021402', 'ACTIVE'),

-- 患者
(7001, '13800007001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'PATIENT', '张三', '320102199003154078', 'ACTIVE'),
(7002, '13800007002', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'PATIENT', '李四', '320102199105204079', 'ACTIVE'),
(7003, '13800007003', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'PATIENT', '王五', '320102198512104080', 'ACTIVE'),
(7004, '13800007004', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'PATIENT', '赵六', '320102199207304081', 'ACTIVE'),
(7005, '13800007005', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'PATIENT', '孙七', '320102198812254082', 'ACTIVE');
-- =============================================
-- 4. 医生扩展信息表 doctor_info
-- =============================================
INSERT INTO doctor_info (doctor_id, doctor_name, dept_id, dept_name, title, doctor_type, intro)
VALUES
(3001, '赵医生', 9,  '神经内科',   '主任医师',   'OUTPATIENT', '擅长脑血管疾病、偏头痛等神经系统疾病诊疗'),
(3002, '钱医生', 10, '心血管内科', '副主任医师', 'OUTPATIENT', '擅长高血压、冠心病等心血管疾病诊疗'),
(3003, '孙医生', 1,  '内科',       '主治医师',   'OUTPATIENT', '擅长内科常见病、多发病诊疗'),
(3004, '周医生', 3,  '骨科',       '主任医师',   'OUTPATIENT', '擅长骨折、关节置换等骨科疾病诊疗'),
(4001, '吴检查', 11, '影像科',     '副主任医师', 'IMAGING',    '擅长CT、MRI影像诊断'),
(4002, '郑检查', 11, '影像科',     '主治医师',   'IMAGING',    '擅长X光、B超影像诊断'),
(4003, '王影像', 11, '影像科',     '住院医师',   'IMAGING',    '擅长X光影像诊断'),
(4101, '陈检验', 12, '检验科',     '副主任医师', 'LAB',        '擅长生化、免疫检验'),
(4102, '林检验', 12, '检验科',     '主治医师',   'LAB',        '擅长血常规、微生物检验'),
(5001, '冯处置', 2,  '外科',       '主治医师',   'TREATMENT',  '擅长清创缝合、换药等外科处置'),
(5002, '何处置', 2,  '外科',       '住院医师',   'TREATMENT',  '擅长换药、拆线等外科处置'),
(6001, '褚药库', 13, '药房',       '主管药师',   'PHARMACY',   '负责药品管理与发放'),
(6002, '卫药房', 13, '药房',       '药师',       'PHARMACY',   '负责药品发放与咨询');

INSERT INTO doctor_info (doctor_id, doctor_name, dept_id, dept_name, title, doctor_type, intro)
VALUES
    (4101, '陈检验', 12, '检验科',     '副主任医师', 'LAB',        '擅长生化、免疫检验'),
    (4102, '林检验', 12, '检验科',     '主治医师',   'LAB',        '擅长血常规、微生物检验');

INSERT INTO users (user_id, phone, password_hash, user_type, real_name, id_card_no, status)
VALUES
-- 检验医生（检验科）
(4101, '13800004101', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '陈检验', '110101197004041104', 'ACTIVE'),
(4102, '13800004102', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '林检验', '110101197005051105', 'ACTIVE');

-- =============================================
-- 5. 患者扩展信息表 patient_info
-- =============================================
INSERT INTO patient_info (patient_id, patient_name, gender, birthday, home_address,  emergency_contact, blood_type, allergy_history)
VALUES
(7001, '张三', '男', '1990-03-15', '北京市朝阳区建国路88号',   '13800007001', 'A', '无'),
(7002, '李四', '女', '1991-05-20', '北京市海淀区中关村大街1号',  '13800007002', 'B', '青霉素过敏'),
(7003, '王五', '男', '1985-12-10', '上海市浦东新区陆家嘴环路2号',   '13800007003', 'O', '无'),
(7004, '赵六', '女', '1992-07-30', '广州市天河区体育西路3号',   '13800007004', 'AB', '磺胺类过敏'),
(7005, '孙七', '男', '1988-12-25', '深圳市南山区科技园南路4号',   '13800007005', 'A', '无');
