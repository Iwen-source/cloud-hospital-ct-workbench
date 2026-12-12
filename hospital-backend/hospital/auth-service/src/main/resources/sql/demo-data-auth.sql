-- Demo data seed for auth_db.
-- Safe to re-run: inserts use deterministic IDs and ON CONFLICT guards.

-- Keep using the existing BCrypt hash for password `123456`.
-- Do not overwrite any runtime AI configuration here.

INSERT INTO roles (role_id, role_name) VALUES
    (1, 'PATIENT'),
    (2, 'DOCTOR'),
    (3, 'ADMIN')
ON CONFLICT (role_id) DO UPDATE
SET role_name = EXCLUDED.role_name;

INSERT INTO settle_category (id, settle_code, settle_name, sequence_no, delmark) VALUES
    (1, 'ZIFEI', '自费', 1, 1),
    (2, 'YIBAO', '医保', 2, 1),
    (3, 'XINNONGHE', '新农合', 3, 1),
    (4, 'GONGFEI', '公费', 4, 1)
ON CONFLICT (id) DO UPDATE
SET settle_code = EXCLUDED.settle_code,
    settle_name = EXCLUDED.settle_name,
    sequence_no = EXCLUDED.sequence_no,
    delmark = EXCLUDED.delmark;

INSERT INTO department (dept_id, dept_code, dept_name, dept_type, description, delmark) VALUES
    (1, 'NK', '内科', '临床科室', '内科门诊综合接诊常见内科疾病与慢病复诊。', 1),
    (2, 'WK', '外科', '临床科室', '外科门诊综合处理创伤、手术前后评估与常见外科疾病。', 1),
    (3, 'YXK', '影像科', '医技科室', '承担 CT、DR、MRI 等影像检查与报告出具。', 1),
    (4, 'GK', '骨科', '临床科室', '诊治骨折、关节损伤、脊柱退变与运动损伤。', 1),
    (5, 'EK', '儿科', '临床科室', '诊治儿童发热、咳嗽、腹泻及常见生长发育问题。', 1),
    (6, 'FCK', '妇产科', '临床科室', '提供妇科及产科综合门诊诊疗服务。', 1),
    (7, 'YK', '眼科', '临床科室', '诊治屈光、白内障、青光眼及常见眼表疾病。', 1),
    (8, 'PFK', '皮肤科', '临床科室', '诊治湿疹、皮炎、荨麻疹、痤疮等皮肤疾病。', 1),
    (9, 'SJNK', '神经内科', '临床科室', '诊治头痛、眩晕、脑梗死、癫痫等神经系统疾病。', 1),
    (10, 'XXGNK', '心血管内科', '临床科室', '诊治高血压、冠心病、心律失常与心衰。', 1),
    (11, 'JYK', '检验科', '医技科室', '承担血常规、生化、免疫及微生物检验。', 1),
    (12, 'KFK', '康复科', '临床科室', '提供骨科、神经系统疾病康复评估与治疗。', 1),
    (13, 'HXNK', '呼吸内科', '临床科室', '诊治发热、咳嗽、肺炎、哮喘、慢阻肺等呼吸系统疾病。', 1),
    (14, 'XHNK', '消化内科', '临床科室', '诊治胃炎、消化性溃疡、反流及腹痛腹泻。', 1),
    (15, 'NFMK', '内分泌科', '临床科室', '诊治糖尿病、甲状腺疾病、代谢综合征等。', 1),
    (16, 'SNK', '肾内科', '临床科室', '诊治蛋白尿、肾炎、慢性肾病与电解质紊乱。', 1),
    (17, 'PWK', '普外科', '临床科室', '诊治阑尾炎、胆囊疾病、疝气及常见普外疾病。', 1),
    (18, 'SJWK', '神经外科', '临床科室', '诊治颅脑损伤、脑出血后评估及脊髓神经外科疾病。', 1),
    (19, 'MNWK', '泌尿外科', '临床科室', '诊治泌尿系结石、前列腺疾病及排尿异常。', 1),
    (20, 'XWK', '胸外科', '临床科室', '诊治胸部创伤、肺结节外科评估与胸部手术随访。', 1),
    (21, 'FK', '妇科', '临床科室', '诊治阴道炎、月经不调、盆腔炎及妇科筛查。', 1),
    (22, 'CK', '产科', '临床科室', '提供孕期建档、产检、妊娠合并症评估。', 1),
    (23, 'EBHK', '耳鼻喉科', '临床科室', '诊治鼻炎、咽炎、中耳炎、眩晕及鼾症。', 1),
    (24, 'KQK', '口腔科', '临床科室', '开展牙体牙髓、牙周、修复及口腔常见病诊疗。', 1),
    (25, 'JZK', '急诊科', '临床科室', '承担急危重症首诊、创伤急救与急诊留观。', 1),
    (26, 'ZYK', '中医科', '临床科室', '提供中药、针灸、推拿及中医辨证治疗。', 1),
    (27, 'MZK', '麻醉科', '医技科室', '负责围术期麻醉评估、疼痛管理与镇静支持。', 1),
    (28, 'YF', '药房', '医技科室', '承担门诊处方审核、配药发药及用药咨询。', 1)
ON CONFLICT (dept_id) DO UPDATE
SET dept_code = EXCLUDED.dept_code,
    dept_name = EXCLUDED.dept_name,
    dept_type = EXCLUDED.dept_type,
    description = EXCLUDED.description,
    delmark = EXCLUDED.delmark;

INSERT INTO users (user_id, phone, password_hash, user_type, real_name, id_card_no, status) VALUES
    (1001, '13800001001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'ADMIN', '张管理', '110101199001011234', 'ACTIVE'),
    (1002, '13800001002', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'ADMIN', '周主任', '110101199104071236', 'ACTIVE'),
    (2001, '13800002001', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'CASHIER', '李收费', '110101199002021235', 'ACTIVE'),
    (2002, '13800002002', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'CASHIER', '王收费', '110101199003031236', 'ACTIVE'),
    (2003, '13800002003', '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu', 'CASHIER', '陈收费', '110101199111051238', 'ACTIVE')
ON CONFLICT (user_id) DO UPDATE
SET phone = EXCLUDED.phone,
    password_hash = EXCLUDED.password_hash,
    user_type = EXCLUDED.user_type,
    real_name = EXCLUDED.real_name,
    id_card_no = EXCLUDED.id_card_no,
    status = EXCLUDED.status;

INSERT INTO user_roles (user_id, role_id) VALUES
    (1001, 3),
    (1002, 3)
ON CONFLICT DO NOTHING;

WITH dept_seed AS (
    SELECT *
    FROM (VALUES
        (1, '内科', 'OUTPATIENT', 3, '擅长高血压、糖脂代谢异常、呼吸道与消化道常见病综合诊疗。'),
        (2, '外科', 'OUTPATIENT', 3, '擅长浅表肿物、外伤清创、术前评估及普通外科门诊处理。'),
        (3, '影像科', 'IMAGING', 2, '擅长 CT、MRI、DR 影像判读与急诊影像评估。'),
        (4, '骨科', 'OUTPATIENT', 3, '擅长骨折、关节退变、运动损伤和脊柱退行性疾病诊治。'),
        (5, '儿科', 'OUTPATIENT', 3, '擅长儿童发热、咳嗽、腹泻、过敏与生长发育评估。'),
        (6, '妇产科', 'OUTPATIENT', 2, '擅长妇产科常见病、多发病及孕产期综合管理。'),
        (7, '眼科', 'OUTPATIENT', 2, '擅长干眼、结膜炎、白内障筛查和眼底慢病随访。'),
        (8, '皮肤科', 'OUTPATIENT', 2, '擅长湿疹、皮炎、荨麻疹、痤疮和真菌感染治疗。'),
        (9, '神经内科', 'OUTPATIENT', 3, '擅长头痛、眩晕、脑梗死、周围神经病与睡眠问题评估。'),
        (10, '心血管内科', 'OUTPATIENT', 3, '擅长高血压、冠心病、房颤、胸闷胸痛及心衰管理。'),
        (11, '检验科', 'LAB', 2, '擅长血液、生化、免疫及感染指标实验室诊断支持。'),
        (12, '康复科', 'OUTPATIENT', 2, '擅长卒中后康复、骨折术后康复及颈肩腰腿痛治疗。'),
        (13, '呼吸内科', 'OUTPATIENT', 3, '擅长肺炎、哮喘、慢阻肺、长期咳嗽和肺部感染诊治。'),
        (14, '消化内科', 'OUTPATIENT', 3, '擅长胃炎、反流、消化不良、腹痛腹泻及肝胆疾病随访。'),
        (15, '内分泌科', 'OUTPATIENT', 3, '擅长糖尿病、甲状腺结节、肥胖及骨质疏松管理。'),
        (16, '肾内科', 'OUTPATIENT', 2, '擅长血尿蛋白尿、慢性肾病与高尿酸血症管理。'),
        (17, '普外科', 'OUTPATIENT', 3, '擅长阑尾、胆囊、疝气、乳腺及甲状腺常见外科疾病。'),
        (18, '神经外科', 'OUTPATIENT', 2, '擅长颅脑外伤、脑出血术后随访和神经外科评估。'),
        (19, '泌尿外科', 'OUTPATIENT', 2, '擅长泌尿系结石、前列腺增生与血尿排查。'),
        (20, '胸外科', 'OUTPATIENT', 2, '擅长胸痛外科评估、肺结节会诊与胸部创伤处理。'),
        (21, '妇科', 'OUTPATIENT', 3, '擅长阴道炎、宫颈病变筛查、月经异常和盆腔炎治疗。'),
        (22, '产科', 'OUTPATIENT', 3, '擅长孕期产检、妊娠期糖尿病管理和高危妊娠评估。'),
        (23, '耳鼻喉科', 'OUTPATIENT', 2, '擅长鼻炎、鼻窦炎、咽喉炎、中耳炎与眩晕诊疗。'),
        (24, '口腔科', 'OUTPATIENT', 2, '擅长龋齿、牙龈炎、牙周疾病及口腔疼痛处理。'),
        (25, '急诊科', 'OUTPATIENT', 3, '擅长急性创伤、胸痛、腹痛、发热和急危重症首诊。'),
        (26, '中医科', 'OUTPATIENT', 2, '擅长失眠、慢性疼痛、脾胃病和亚健康中医调理。'),
        (27, '麻醉科', 'TREATMENT', 2, '擅长围术期麻醉评估、门诊镇静及急性疼痛控制。'),
        (28, '药房', 'PHARMACY', 2, '负责处方审核、发药指导与常见慢病用药咨询。')
    ) AS t(dept_id, dept_name, doctor_type, doctor_count, intro_template)
),
doctor_ranked AS (
    SELECT
        ROW_NUMBER() OVER (ORDER BY dept_id, slot_no) AS seq,
        dept_id,
        dept_name,
        doctor_type,
        slot_no,
        intro_template
    FROM dept_seed
    CROSS JOIN LATERAL generate_series(1, doctor_count) AS slot_no
),
doctor_seed AS (
    SELECT
        810000000000 + seq AS doctor_id,
        '13920' || LPAD(seq::text, 6, '0') AS phone,
        (510101198001010000 + seq)::text AS id_card_no,
        (
            (ARRAY['陈','林','顾','沈','孟','许','贺','郭','邵','宋','陶','程','韩','陆','邱','彭','唐','高','罗','魏','胡','苏','黎','郑'])[((seq - 1) % 24) + 1] ||
            (ARRAY['思远','知行','嘉言','若宁','承安','景然','雨桐','安禾','书瑶','逸辰','清越','景行','昱衡','沐言','舒宁','星妍','闻溪','庭舟','初夏','泽宁','予安','静姝','书澄','明哲','可心','言溪','怀瑾','靖雯','星野','云舒','宸安','映秋','和悦','乐彤','南乔','以晴'])[((seq - 1) % 36) + 1]
        ) AS doctor_name,
        CASE
            WHEN slot_no = 1 THEN '主任医师'
            WHEN slot_no = 2 THEN '副主任医师'
            ELSE '主治医师'
        END AS title,
        doctor_type,
        dept_id,
        dept_name,
        intro_template || ' 长期参与大型综合医院多学科协作门诊。' AS intro,
        'DOC-CERT-' || LPAD(seq::text, 6, '0') AS certificate_no,
        'https://example.invalid/avatar/doctor-' || seq || '.png' AS avatar_url
    FROM doctor_ranked
)
INSERT INTO users (user_id, phone, password_hash, user_type, real_name, id_card_no, status)
SELECT
    doctor_id,
    phone,
    '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu',
    'DOCTOR',
    doctor_name,
    id_card_no,
    'ACTIVE'
FROM doctor_seed
ON CONFLICT (user_id) DO UPDATE
SET phone = EXCLUDED.phone,
    password_hash = EXCLUDED.password_hash,
    user_type = EXCLUDED.user_type,
    real_name = EXCLUDED.real_name,
    id_card_no = EXCLUDED.id_card_no,
    status = EXCLUDED.status;

WITH dept_seed AS (
    SELECT *
    FROM (VALUES
        (1, '内科', 'OUTPATIENT', 3, '擅长高血压、糖脂代谢异常、呼吸道与消化道常见病综合诊疗。'),
        (2, '外科', 'OUTPATIENT', 3, '擅长浅表肿物、外伤清创、术前评估及普通外科门诊处理。'),
        (3, '影像科', 'IMAGING', 2, '擅长 CT、MRI、DR 影像判读与急诊影像评估。'),
        (4, '骨科', 'OUTPATIENT', 3, '擅长骨折、关节退变、运动损伤和脊柱退行性疾病诊治。'),
        (5, '儿科', 'OUTPATIENT', 3, '擅长儿童发热、咳嗽、腹泻、过敏与生长发育评估。'),
        (6, '妇产科', 'OUTPATIENT', 2, '擅长妇产科常见病、多发病及孕产期综合管理。'),
        (7, '眼科', 'OUTPATIENT', 2, '擅长干眼、结膜炎、白内障筛查和眼底慢病随访。'),
        (8, '皮肤科', 'OUTPATIENT', 2, '擅长湿疹、皮炎、荨麻疹、痤疮和真菌感染治疗。'),
        (9, '神经内科', 'OUTPATIENT', 3, '擅长头痛、眩晕、脑梗死、周围神经病与睡眠问题评估。'),
        (10, '心血管内科', 'OUTPATIENT', 3, '擅长高血压、冠心病、房颤、胸闷胸痛及心衰管理。'),
        (11, '检验科', 'LAB', 2, '擅长血液、生化、免疫及感染指标实验室诊断支持。'),
        (12, '康复科', 'OUTPATIENT', 2, '擅长卒中后康复、骨折术后康复及颈肩腰腿痛治疗。'),
        (13, '呼吸内科', 'OUTPATIENT', 3, '擅长肺炎、哮喘、慢阻肺、长期咳嗽和肺部感染诊治。'),
        (14, '消化内科', 'OUTPATIENT', 3, '擅长胃炎、反流、消化不良、腹痛腹泻及肝胆疾病随访。'),
        (15, '内分泌科', 'OUTPATIENT', 3, '擅长糖尿病、甲状腺结节、肥胖及骨质疏松管理。'),
        (16, '肾内科', 'OUTPATIENT', 2, '擅长血尿蛋白尿、慢性肾病与高尿酸血症管理。'),
        (17, '普外科', 'OUTPATIENT', 3, '擅长阑尾、胆囊、疝气、乳腺及甲状腺常见外科疾病。'),
        (18, '神经外科', 'OUTPATIENT', 2, '擅长颅脑外伤、脑出血术后随访和神经外科评估。'),
        (19, '泌尿外科', 'OUTPATIENT', 2, '擅长泌尿系结石、前列腺增生与血尿排查。'),
        (20, '胸外科', 'OUTPATIENT', 2, '擅长胸痛外科评估、肺结节会诊与胸部创伤处理。'),
        (21, '妇科', 'OUTPATIENT', 3, '擅长阴道炎、宫颈病变筛查、月经异常和盆腔炎治疗。'),
        (22, '产科', 'OUTPATIENT', 3, '擅长孕期产检、妊娠期糖尿病管理和高危妊娠评估。'),
        (23, '耳鼻喉科', 'OUTPATIENT', 2, '擅长鼻炎、鼻窦炎、咽喉炎、中耳炎与眩晕诊疗。'),
        (24, '口腔科', 'OUTPATIENT', 2, '擅长龋齿、牙龈炎、牙周疾病及口腔疼痛处理。'),
        (25, '急诊科', 'OUTPATIENT', 3, '擅长急性创伤、胸痛、腹痛、发热和急危重症首诊。'),
        (26, '中医科', 'OUTPATIENT', 2, '擅长失眠、慢性疼痛、脾胃病和亚健康中医调理。'),
        (27, '麻醉科', 'TREATMENT', 2, '擅长围术期麻醉评估、门诊镇静及急性疼痛控制。'),
        (28, '药房', 'PHARMACY', 2, '负责处方审核、发药指导与常见慢病用药咨询。')
    ) AS t(dept_id, dept_name, doctor_type, doctor_count, intro_template)
),
doctor_ranked AS (
    SELECT
        ROW_NUMBER() OVER (ORDER BY dept_id, slot_no) AS seq,
        dept_id,
        dept_name,
        doctor_type,
        slot_no,
        intro_template
    FROM dept_seed
    CROSS JOIN LATERAL generate_series(1, doctor_count) AS slot_no
),
doctor_seed AS (
    SELECT
        810000000000 + seq AS doctor_id,
        (
            (ARRAY['陈','林','顾','沈','孟','许','贺','郭','邵','宋','陶','程','韩','陆','邱','彭','唐','高','罗','魏','胡','苏','黎','郑'])[((seq - 1) % 24) + 1] ||
            (ARRAY['思远','知行','嘉言','若宁','承安','景然','雨桐','安禾','书瑶','逸辰','清越','景行','昱衡','沐言','舒宁','星妍','闻溪','庭舟','初夏','泽宁','予安','静姝','书澄','明哲','可心','言溪','怀瑾','靖雯','星野','云舒','宸安','映秋','和悦','乐彤','南乔','以晴'])[((seq - 1) % 36) + 1]
        ) AS doctor_name,
        dept_id,
        dept_name,
        CASE
            WHEN slot_no = 1 THEN '主任医师'
            WHEN slot_no = 2 THEN '副主任医师'
            ELSE '主治医师'
        END AS title,
        doctor_type,
        intro_template || ' 长期参与大型综合医院多学科协作门诊。' AS intro,
        'https://example.invalid/avatar/doctor-' || seq || '.png' AS avatar_url,
        'DOC-CERT-' || LPAD(seq::text, 6, '0') AS certificate_no
    FROM doctor_ranked
)
INSERT INTO doctor_info (doctor_id, doctor_name, dept_id, dept_name, title, intro, avatar_url, certificate_no, doctor_type)
SELECT
    doctor_id,
    doctor_name,
    dept_id,
    dept_name,
    title,
    intro,
    avatar_url,
    certificate_no,
    doctor_type
FROM doctor_seed
ON CONFLICT (doctor_id) DO UPDATE
SET doctor_name = EXCLUDED.doctor_name,
    dept_id = EXCLUDED.dept_id,
    dept_name = EXCLUDED.dept_name,
    title = EXCLUDED.title,
    intro = EXCLUDED.intro,
    avatar_url = EXCLUDED.avatar_url,
    certificate_no = EXCLUDED.certificate_no,
    doctor_type = EXCLUDED.doctor_type;

INSERT INTO user_roles (user_id, role_id)
SELECT doctor_id, 2
FROM doctor_info
WHERE doctor_id >= 810000000001
ON CONFLICT DO NOTHING;

WITH patient_seed AS (
    SELECT
        seq,
        820000000000 + seq AS patient_id,
        '13688' || LPAD(seq::text, 6, '0') AS phone,
        (420101199001010000 + seq)::text AS id_card_no,
        (
            (ARRAY['周','吴','谢','徐','袁','杜','曹','丁','潘','姜','夏','傅','钟','江','崔','梁','侯','卢','汪','任','叶','马','方','蔡'])[((seq - 1) % 24) + 1] ||
            (ARRAY['知夏','景行','若溪','安宁','书逸','语棠','明轩','亦航','嘉悦','星妍','晨曦','浩然','可歆','言初','映雪','闻笙','沐阳','舒然','嘉木','清和','乐瑶','承泽','念安','子衡','予宁','乔安','语晴','牧之','心怡','时安'])[((seq - 1) % 30) + 1]
        ) AS patient_name,
        CASE WHEN seq % 2 = 0 THEN '女' ELSE '男' END AS gender,
        DATE '1968-01-01' + ((seq * 97) % 18000) AS birthday,
        (ARRAY['A','B','AB','O','RH+'])[((seq - 1) % 5) + 1] AS blood_type,
        (ARRAY['无明显药物过敏史','青霉素过敏','海鲜过敏','阿司匹林过敏','花粉过敏'])[((seq - 1) % 5) + 1] AS allergy_history,
        '13866' || LPAD((100000 + seq)::text, 6, '0') AS emergency_contact,
        '海州市' ||
        (ARRAY['滨江区','清河区','杏林区','安澜区','云栖区'])[((seq - 1) % 5) + 1] ||
        (ARRAY['康宁路','学府路','瑞景路','宁安街','同心路'])[((seq - 1) % 5) + 1] ||
        ((seq % 80) + 1) || '号' AS home_address
    FROM generate_series(1, 120) AS seq
)
INSERT INTO users (user_id, phone, password_hash, user_type, real_name, id_card_no, status)
SELECT
    patient_id,
    phone,
    '$2b$10$WJIeKsOPRiC3QsO6tGAsD.wtY/iz/8dF6J1V0Ci2rH8flHhENkpmu',
    'PATIENT',
    patient_name,
    id_card_no,
    'ACTIVE'
FROM patient_seed
ON CONFLICT (user_id) DO UPDATE
SET phone = EXCLUDED.phone,
    password_hash = EXCLUDED.password_hash,
    user_type = EXCLUDED.user_type,
    real_name = EXCLUDED.real_name,
    id_card_no = EXCLUDED.id_card_no,
    status = EXCLUDED.status;

WITH patient_seed AS (
    SELECT
        seq,
        820000000000 + seq AS patient_id,
        (
            (ARRAY['周','吴','谢','徐','袁','杜','曹','丁','潘','姜','夏','傅','钟','江','崔','梁','侯','卢','汪','任','叶','马','方','蔡'])[((seq - 1) % 24) + 1] ||
            (ARRAY['知夏','景行','若溪','安宁','书逸','语棠','明轩','亦航','嘉悦','星妍','晨曦','浩然','可歆','言初','映雪','闻笙','沐阳','舒然','嘉木','清和','乐瑶','承泽','念安','子衡','予宁','乔安','语晴','牧之','心怡','时安'])[((seq - 1) % 30) + 1]
        ) AS patient_name,
        '13866' || LPAD((100000 + seq)::text, 6, '0') AS emergency_contact,
        (ARRAY['无明显药物过敏史','青霉素过敏','海鲜过敏','阿司匹林过敏','花粉过敏'])[((seq - 1) % 5) + 1] AS allergy_history,
        DATE '1968-01-01' + ((seq * 97) % 18000) AS birthday,
        CASE WHEN seq % 2 = 0 THEN '女' ELSE '男' END AS gender,
        '海州市' ||
        (ARRAY['滨江区','清河区','杏林区','安澜区','云栖区'])[((seq - 1) % 5) + 1] ||
        (ARRAY['康宁路','学府路','瑞景路','宁安街','同心路'])[((seq - 1) % 5) + 1] ||
        ((seq % 80) + 1) || '号' AS home_address,
        (ARRAY['A','B','AB','O','RH+'])[((seq - 1) % 5) + 1] AS blood_type
    FROM generate_series(1, 120) AS seq
)
INSERT INTO patient_info (patient_id, patient_name, emergency_contact, allergy_history, birthday, gender, home_address, blood_type)
SELECT
    patient_id,
    patient_name,
    emergency_contact,
    allergy_history,
    birthday,
    gender,
    home_address,
    blood_type
FROM patient_seed
ON CONFLICT (patient_id) DO UPDATE
SET patient_name = EXCLUDED.patient_name,
    emergency_contact = EXCLUDED.emergency_contact,
    allergy_history = EXCLUDED.allergy_history,
    birthday = EXCLUDED.birthday,
    gender = EXCLUDED.gender,
    home_address = EXCLUDED.home_address,
    blood_type = EXCLUDED.blood_type;

INSERT INTO user_roles (user_id, role_id)
SELECT patient_id, 1
FROM patient_info
WHERE patient_id >= 820000000001
ON CONFLICT DO NOTHING;
