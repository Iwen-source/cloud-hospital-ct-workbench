-- 创建数据库
CREATE DATABASE auth_db;

-- 切换到auth_db数据库后执行以下SQL

-- 1. 用户基础表
CREATE TABLE users (
                       user_id BIGINT PRIMARY KEY,
                       phone VARCHAR(11) NOT NULL UNIQUE,
                       password_hash VARCHAR(255) NOT NULL,
                       user_type VARCHAR(20) NOT NULL CHECK (user_type IN ('PATIENT', 'DOCTOR', 'ADMIN','CASHIER')),
                       real_name VARCHAR(50),
                       id_card_no VARCHAR(18) UNIQUE,
                       status VARCHAR(20) DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'LOCKED')),
                       created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                       updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE users IS '用户基础表';
COMMENT ON COLUMN users.user_id IS '用户ID（雪花算法生成）';
COMMENT ON COLUMN users.phone IS '手机号（登录账号）';
COMMENT ON COLUMN users.password_hash IS '密码哈希（BCrypt加密）';
COMMENT ON COLUMN users.user_type IS '用户类型：PATIENT/DOCTOR/ADMIN/CASHIER';
COMMENT ON COLUMN users.real_name IS '真实姓名';
COMMENT ON COLUMN users.id_card_no IS '身份证号（患者必填）';
COMMENT ON COLUMN users.status IS '状态：ACTIVE/LOCKED';


-- 2. 患者扩展信息表
CREATE TABLE patient_info (
                              patient_id BIGINT PRIMARY KEY REFERENCES users(user_id) ON DELETE CASCADE,
                              patient_name VARCHAR(50) NOT NULL,
                              emergency_contact VARCHAR(20),
                              allergy_history TEXT,
                              past_history TEXT,
                              family_history TEXT,
                              current_medication TEXT,
                              chronic_disease TEXT,
                              birthday DATE,
                              gender VARCHAR(10) CHECK (gender IN ('男', '女')),
                              height_cm NUMERIC(5,2),
                              weight_kg NUMERIC(5,2),
                              home_address TEXT,
                              blood_type VARCHAR(5) CHECK (blood_type IN ('A', 'B', 'AB', 'O', 'RH+', 'RH-')),
                              remark TEXT
);

COMMENT ON TABLE patient_info IS '患者扩展信息表';
COMMENT ON COLUMN patient_info.patient_id IS '关联 users.user_id';
COMMENT ON COLUMN patient_info.patient_name IS '患者姓名';
COMMENT ON COLUMN patient_info.emergency_contact IS '紧急联系人电话';
COMMENT ON COLUMN patient_info.allergy_history IS '过敏史';
COMMENT ON COLUMN patient_info.past_history IS '既往病史';
COMMENT ON COLUMN patient_info.family_history IS '家族病史';
COMMENT ON COLUMN patient_info.current_medication IS '当前用药情况';
COMMENT ON COLUMN patient_info.chronic_disease IS '慢性病情况';
COMMENT ON COLUMN patient_info.birthday IS '出生日期';
COMMENT ON COLUMN patient_info.gender IS '性别';
COMMENT ON COLUMN patient_info.height_cm IS '身高(cm)';
COMMENT ON COLUMN patient_info.weight_kg IS '体重(kg)';
COMMENT ON COLUMN patient_info.home_address IS '家庭住址';
COMMENT ON COLUMN patient_info.blood_type IS '血型';
COMMENT ON COLUMN patient_info.remark IS '备注';


-- 3. 医生扩展信息表
CREATE TABLE doctor_info (
                             doctor_id BIGINT PRIMARY KEY REFERENCES users(user_id) ON DELETE CASCADE,
                             doctor_name VARCHAR(50),
                             doctor_type VARCHAR(20) DEFAULT 'OUTPATIENT',
                             dept_id BIGINT NOT NULL,
                             dept_name VARCHAR(50) NOT NULL,
                             title VARCHAR(50) CHECK (title IN ('住院医师', '主治医师', '副主任医师', '主任医师')),
                             intro TEXT,
                             avatar_url VARCHAR(255),
                             certificate_no VARCHAR(50) UNIQUE
);

COMMENT ON TABLE doctor_info IS '医生扩展信息表';
COMMENT ON COLUMN doctor_info.doctor_id IS '关联 users.user_id';
COMMENT ON COLUMN doctor_info.doctor_name IS '医生姓名';
COMMENT ON COLUMN doctor_info.doctor_type IS '医生类型:OUTPATIENT/IMAGING/TREATMENT/PHARMACY';
COMMENT ON COLUMN doctor_info.dept_id IS '所属科室ID，关联 department 表';
COMMENT ON COLUMN doctor_info.dept_name IS '所属科室名称';
COMMENT ON COLUMN doctor_info.title IS '职称';
COMMENT ON COLUMN doctor_info.intro IS '医生简介';
COMMENT ON COLUMN doctor_info.avatar_url IS '头像URL';
COMMENT ON COLUMN doctor_info.certificate_no IS '医师资格证号';


-- 4. 科室表
CREATE TABLE department (
                            dept_id BIGINT PRIMARY KEY,
                            dept_code VARCHAR(10),
                            dept_name VARCHAR(50) NOT NULL UNIQUE,
                            dept_type VARCHAR(20),
                            description TEXT,
                            delmark INT DEFAULT 1
);

COMMENT ON TABLE department IS '科室表';
COMMENT ON COLUMN department.dept_code IS '科室编码，如 SJNK';
COMMENT ON COLUMN department.dept_id IS '科室ID';
COMMENT ON COLUMN department.dept_name IS '科室名称';
COMMENT ON COLUMN department.dept_type IS '科室类型';
COMMENT ON COLUMN department.description IS '科室简介';

-- 插入初始科室数据
INSERT INTO department (dept_id, dept_name, description) VALUES
                                                                        (1, '内科', '内科科室'),
                                                                        (2, '外科', '外科科室'),
                                                                        (3, '影像科', '影像科科室'),
                                                                        (4, '骨科', '骨科科室');


-- 5. 角色表
CREATE TABLE roles (
                       role_id BIGINT PRIMARY KEY,
                       role_name VARCHAR(30) NOT NULL UNIQUE CHECK (role_name IN ('PATIENT', 'DOCTOR', 'ADMIN', 'CASHIER'))
);

COMMENT ON TABLE roles IS '角色表';
COMMENT ON COLUMN roles.role_id IS '角色ID';
COMMENT ON COLUMN roles.role_name IS '角色名称：PATIENT/DOCTOR/ADMIN/CASHIER';

INSERT INTO roles (role_id, role_name) VALUES
                                           (1, 'PATIENT'),
                                           (2, 'DOCTOR'),
                                           (3, 'ADMIN'),
                                           (4, 'CASHIER');


-- 6. 用户角色关联表
CREATE TABLE user_roles (
                            user_id BIGINT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
                            role_id BIGINT NOT NULL REFERENCES roles(role_id) ON DELETE CASCADE,
                            PRIMARY KEY (user_id, role_id)
);

COMMENT ON TABLE user_roles IS '用户角色关联表';
COMMENT ON COLUMN user_roles.user_id IS '用户ID';
COMMENT ON COLUMN user_roles.role_id IS '角色ID';

-- 添加更多科室数据
INSERT INTO department (dept_id, dept_name, description) VALUES
                                                             (5, '儿科', '儿童疾病诊疗科室'),
                                                             (6, '妇产科', '妇科与产科综合科室'),
                                                             (7, '眼科', '眼科疾病诊疗科室'),
                                                             (8, '皮肤科', '皮肤疾病诊疗科室'),
                                                             (9, '耳鼻喉科', '耳鼻喉疾病诊疗科室'),
                                                             (10, '口腔科', '口腔疾病诊疗科室'),
                                                             (11, '精神心理科', '精神与心理健康科室'),
                                                             (12, '康复科', '康复治疗科室');
-- 生成DOCTOR类型用户（密码统一为：123456，BCrypt加密）
INSERT INTO users (user_id, phone, password_hash, user_type, real_name, status) VALUES
                                                                                    (2069294998218199043, '13800138001', '$2b$10$Wwy0sk3UlIIwzcQpJ2ISDeDlMss1xJRL2feKOyy8XIn3Eb8TWsZM6', 'DOCTOR', '李医生', 'ACTIVE'),
                                                                                    (2069294998218199044, '13800138002', '$2b$10$Wwy0sk3UlIIwzcQpJ2ISDeDlMss1xJRL2feKOyy8XIn3Eb8TWsZM6', 'DOCTOR', '王医生', 'ACTIVE'),
                                                                                    (2069294998218199045, '13800138003', '$2b$10$Wwy0sk3UlIIwzcQpJ2ISDeDlMss1xJRL2feKOyy8XIn3Eb8TWsZM6', 'DOCTOR', '赵医生', 'ACTIVE'),
                                                                                    (2069294998218199046, '13800138004', '$2b$10$Wwy0sk3UlIIwzcQpJ2ISDeDlMss1xJRL2feKOyy8XIn3Eb8TWsZM6', 'DOCTOR', '孙医生', 'ACTIVE'),
                                                                                    (2069294998218199047, '13800138005', '$2b$10$Wwy0sk3UlIIwzcQpJ2ISDeDlMss1xJRL2feKOyy8XIn3Eb8TWsZM6', 'DOCTOR', '周医生', 'ACTIVE');

-- 插入医生扩展信息
INSERT INTO doctor_info (doctor_id, doctor_name, dept_id, dept_name, title, intro, avatar_url, certificate_no) VALUES
                                                                                                                   (2069294998218199043, '李医生', 1, '内科', '主任医师', '从事内科临床工作20余年，擅长心血管疾病诊治', 'https://example.com/avatar/doctor1.jpg', 'CERT20240001'),
                                                                                                                   (2069294998218199044, '王医生', 2, '外科', '副主任医师', '擅长普外科及微创手术，具有丰富的手术经验', 'https://example.com/avatar/doctor2.jpg', 'CERT20240002'),
                                                                                                                   (2069294998218199045, '赵医生', 5, '儿科', '主治医师', '从事儿科临床工作10年，擅长儿童呼吸系统疾病', 'https://example.com/avatar/doctor3.jpg', 'CERT20240003'),
                                                                                                                   (2069294998218199046, '孙医生', 6, '妇产科', '副主任医师', '擅长妇产科常见病及疑难病症诊治', 'https://example.com/avatar/doctor4.jpg', 'CERT20240004'),
                                                                                                                   (2069294998218199047, '周医生', 4, '骨科', '主任医师', '从事骨科临床工作25年，擅长关节置换及创伤骨科', 'https://example.com/avatar/doctor5.jpg', 'CERT20240005');

-- 为医生用户分配DOCTOR角色
INSERT INTO user_roles (user_id, role_id) VALUES
                                              (2069294998218199043, 2),
                                              (2069294998218199044, 2),
                                              (2069294998218199045, 2),
                                              (2069294998218199046, 2),
                                              (2069294998218199047, 2);

-- 5. 结算类别表 settle_category（新建）
-- =============================================
CREATE TABLE IF NOT EXISTS settle_category (
                                               id INT PRIMARY KEY GENERATED BY DEFAULT AS IDENTITY,
                                               settle_code VARCHAR(64) NOT NULL,
                                               settle_name VARCHAR(64) NOT NULL,
                                               sequence_no INT DEFAULT 0,
                                               delmark INT DEFAULT 1
);

COMMENT ON TABLE settle_category IS '结算类别表';
COMMENT ON COLUMN settle_category.id IS 'ID';
COMMENT ON COLUMN settle_category.settle_code IS '类别编码';
COMMENT ON COLUMN settle_category.settle_name IS '类别名称，如：自费、医保、新农合';
COMMENT ON COLUMN settle_category.sequence_no IS '显示顺序号';
COMMENT ON COLUMN settle_category.delmark IS '生效标记 1-正常 0-已删除';

-- 初始化数据
INSERT INTO settle_category (id, settle_code, settle_name, sequence_no, delmark)
VALUES
    (1, 'ZIFEI',    '自费',   1, 1),
    (2, 'YIBAO',    '医保',   2, 1),
    (3, 'XINNONGHE','新农合', 3, 1),
    (4, 'GONGFEI',  '公费',   4, 1);
