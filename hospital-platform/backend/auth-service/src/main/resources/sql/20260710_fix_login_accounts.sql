-- Fix demo login accounts for auth_db.
-- Safe to re-run. All accounts use BCrypt hash for password `123456`.

ALTER TABLE roles DROP CONSTRAINT IF EXISTS roles_role_name_check;
ALTER TABLE roles
    ADD CONSTRAINT roles_role_name_check
    CHECK (role_name IN ('PATIENT', 'DOCTOR', 'ADMIN', 'CASHIER'));

INSERT INTO roles (role_id, role_name) VALUES
    (1, 'PATIENT'),
    (2, 'DOCTOR'),
    (3, 'ADMIN'),
    (4, 'CASHIER')
ON CONFLICT (role_id) DO UPDATE
SET role_name = EXCLUDED.role_name;

INSERT INTO department (dept_id, dept_code, dept_name, dept_type, description, delmark) VALUES
    (3, 'YXK', '影像科', '医技科室', '承担 CT、DR、MRI 等影像检查与报告出具。', 1),
    (11, 'JYK', '检验科', '医技科室', '承担血常规、生化、免疫及微生物检验。', 1),
    (27, 'MZK', '麻醉科', '医技科室', '负责围术期麻醉评估、门诊镇静及急性疼痛控制。', 1),
    (28, 'YF', '药房', '医技科室', '承担门诊处方审核、配药发药及用药咨询。', 1)
ON CONFLICT (dept_id) DO UPDATE
SET dept_code = EXCLUDED.dept_code,
    dept_name = EXCLUDED.dept_name,
    dept_type = EXCLUDED.dept_type,
    description = EXCLUDED.description,
    delmark = EXCLUDED.delmark;

WITH account_seed(user_id, phone, password_hash, user_type, real_name, id_card_no, status) AS (
    VALUES
        (830000100001::bigint, '13800138000', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'PATIENT', '测试患者', '990101199001013800', 'ACTIVE'),
        (1001::bigint, '13800001001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'ADMIN', '张管理', '110101199001011234', 'ACTIVE'),
        (2001::bigint, '13800002001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'CASHIER', '李收费', '110101199002021235', 'ACTIVE'),
        (3001::bigint, '13800003001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '赵医生', '990101199003031236', 'ACTIVE'),
        (4101::bigint, '13800004101', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '钱检验', '990101199004041237', 'ACTIVE'),
        (6001::bigint, '13800006001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '孙药师', '990101199006061239', 'ACTIVE'),
        (5001::bigint, '13800005001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'DOCTOR', '周处置', '990101199005051238', 'ACTIVE')
),
upserted AS (
    INSERT INTO users (user_id, phone, password_hash, user_type, real_name, id_card_no, status, created_at, updated_at)
    SELECT user_id, phone, password_hash, user_type, real_name, id_card_no, status, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
    FROM account_seed
    ON CONFLICT (phone) DO UPDATE
    SET password_hash = EXCLUDED.password_hash,
        user_type = EXCLUDED.user_type,
        real_name = EXCLUDED.real_name,
        id_card_no = COALESCE(users.id_card_no, EXCLUDED.id_card_no),
        status = EXCLUDED.status,
        updated_at = CURRENT_TIMESTAMP
    RETURNING user_id, phone, user_type, real_name
)
INSERT INTO patient_info (patient_id, patient_name, emergency_contact, allergy_history, past_history, family_history, current_medication, chronic_disease, birthday, gender, height_cm, weight_kg, home_address, blood_type, remark)
SELECT user_id, real_name, '13800139999', '无明显药物过敏史', '无特殊既往史', '无特殊家族史', '无长期用药', '无', DATE '1990-01-01', '男', 172.00, 70.00, '海州市智慧医院测试地址', 'O', '测试患者账号'
FROM upserted
WHERE phone = '13800138000'
ON CONFLICT (patient_id) DO UPDATE
SET patient_name = EXCLUDED.patient_name,
    emergency_contact = EXCLUDED.emergency_contact,
    allergy_history = EXCLUDED.allergy_history,
    past_history = EXCLUDED.past_history,
    family_history = EXCLUDED.family_history,
    current_medication = EXCLUDED.current_medication,
    chronic_disease = EXCLUDED.chronic_disease,
    birthday = EXCLUDED.birthday,
    gender = EXCLUDED.gender,
    height_cm = EXCLUDED.height_cm,
    weight_kg = EXCLUDED.weight_kg,
    home_address = EXCLUDED.home_address,
    blood_type = EXCLUDED.blood_type,
    remark = EXCLUDED.remark;

WITH doctor_seed(phone, doctor_type, dept_id, dept_name, title, intro, certificate_no) AS (
    VALUES
        ('13800003001', 'OUTPATIENT', 9::bigint, '神经内科', '主任医师', '门诊医生测试账号，负责患者接诊和处方申请。', 'TEST-CERT-3001'),
        ('13800004101', 'LAB', 11::bigint, '检验科', '主治医师', '检验医生测试账号，负责检验申请处理和结果录入。', 'TEST-CERT-4101'),
        ('13800006001', 'PHARMACY', 28::bigint, '药房', '主治医师', '药库医生测试账号，负责药品管理、发药和退药。', 'TEST-CERT-6001'),
        ('13800005001', 'TREATMENT', 27::bigint, '麻醉科', '主治医师', '处置医生测试账号，负责处置申请处理和结果录入。', 'TEST-CERT-5001')
)
INSERT INTO doctor_info (doctor_id, doctor_name, doctor_type, dept_id, dept_name, title, intro, avatar_url, certificate_no)
SELECT u.user_id, u.real_name, d.doctor_type, d.dept_id, d.dept_name, d.title, d.intro, NULL, d.certificate_no
FROM users u
JOIN doctor_seed d ON d.phone = u.phone
ON CONFLICT (doctor_id) DO UPDATE
SET doctor_name = EXCLUDED.doctor_name,
    doctor_type = EXCLUDED.doctor_type,
    dept_id = EXCLUDED.dept_id,
    dept_name = EXCLUDED.dept_name,
    title = EXCLUDED.title,
    intro = EXCLUDED.intro,
    certificate_no = EXCLUDED.certificate_no;

INSERT INTO user_roles (user_id, role_id)
SELECT u.user_id,
       CASE u.user_type
           WHEN 'PATIENT' THEN 1
           WHEN 'DOCTOR' THEN 2
           WHEN 'ADMIN' THEN 3
           WHEN 'CASHIER' THEN 4
       END
FROM users u
WHERE u.phone IN ('13800138000', '13800001001', '13800002001', '13800003001', '13800004101', '13800006001', '13800005001')
ON CONFLICT DO NOTHING;
