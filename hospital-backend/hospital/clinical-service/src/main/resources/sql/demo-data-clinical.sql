-- Demo data seed for clinical_db.
-- Safe to re-run: deterministic IDs + ON CONFLICT guards.

INSERT INTO disease (id, disease_code, disease_name, disease_icd, disease_category) VALUES
    (1, 'PT', '偏头痛', 'G43.9', '神经系统'),
    (2, 'GY', '高血压病', 'I10', '心血管系统'),
    (3, 'GXB', '冠状动脉粥样硬化性心脏病', 'I25.1', '心血管系统'),
    (4, 'TNB', '2型糖尿病', 'E11.9', '内分泌系统'),
    (5, 'QGY', '急性上呼吸道感染', 'J06.9', '呼吸系统'),
    (6, 'MZP', '支气管哮喘', 'J45.9', '呼吸系统'),
    (7, 'WXWY', '慢性胃炎', 'K29.5', '消化系统'),
    (8, 'WSGJ', '胃食管反流病', 'K21.9', '消化系统'),
    (9, 'GZ', '闭合性骨折', 'S82.9', '骨骼系统'),
    (10, 'YZJPCTC', '腰椎间盘突出症', 'M51.2', '骨骼系统'),
    (11, 'NJS', '脑梗死后遗症', 'I69.3', '神经系统'),
    (12, 'PFY', '接触性皮炎', 'L23.9', '皮肤系统'),
    (13, 'YGY', '阴道炎', 'N76.0', '妇科系统'),
    (14, 'PQQY', '盆腔炎性疾病', 'N73.9', '妇科系统'),
    (15, 'EKFR', '儿童急性发热', 'R50.9', '儿科'),
    (16, 'NLJS', '尿路结石', 'N20.0', '泌尿系统'),
    (17, 'CKSNB', '慢性肾脏病', 'N18.9', '肾脏系统'),
    (18, 'ZCGZY', '智齿冠周炎', 'K05.2', '口腔系统'),
    (19, 'GXJMY', '过敏性结膜炎', 'H10.1', '眼科'),
    (20, 'JXYY', '急性咽炎', 'J02.9', '耳鼻喉系统'),
    (21, 'FJJJ', '肺结节', 'R91.1', '胸外科'),
    (22, 'DNYS', '胆囊炎', 'K81.9', '普外科'),
    (23, 'YQGXTNB', '妊娠期糖尿病', 'O24.4', '产科'),
    (24, 'SMZA', '失眠障碍', 'G47.0', '中医/神经系统')
ON CONFLICT (id) DO UPDATE
SET disease_code = EXCLUDED.disease_code,
    disease_name = EXCLUDED.disease_name,
    disease_icd = EXCLUDED.disease_icd,
    disease_category = EXCLUDED.disease_category;

INSERT INTO exam_item (exam_item_id, tech_code, exam_name, exam_type, body_part, price, price_type, deptment_id, preparation) VALUES
    (101, 'CT001', '头部CT平扫', 'IMAGING', '头部', 350.00, '检查费', 3, '检查前去除头部金属物，急诊患者优先。'),
    (102, 'XG001', '胸部X光', 'IMAGING', '胸部', 120.00, '检查费', 3, '去除金属饰品，保持站立位。'),
    (103, 'BC001', '腹部B超', 'IMAGING', '腹部', 200.00, '检查费', 3, '检查前需空腹 8 小时。'),
    (104, 'MR001', '膝关节MRI', 'IMAGING', '膝关节', 600.00, '检查费', 3, '去除金属物品，不能配合者需提前告知。'),
    (105, 'ECG001', '心电图', 'IMAGING', '心脏', 80.00, '检查费', 3, '检查前安静休息 5 分钟。'),
    (201, 'LAB001', '血常规', 'LAB', '血液', 25.00, '检验费', 11, '无需特殊准备。'),
    (202, 'LAB002', '肝功能检查', 'LAB', '血液', 80.00, '检验费', 11, '建议空腹 8 小时。'),
    (203, 'LAB003', '肾功能检查', 'LAB', '血液', 60.00, '检验费', 11, '建议空腹 8 小时。'),
    (204, 'LAB004', '血糖检测', 'LAB', '血液', 15.00, '检验费', 11, '空腹优先。'),
    (205, 'LAB005', '血脂检查', 'LAB', '血液', 70.00, '检验费', 11, '建议空腹 12 小时。'),
    (206, 'LAB006', '尿常规', 'LAB', '尿液', 20.00, '检验费', 11, '晨尿最佳。'),
    (207, 'LAB007', '糖化血红蛋白', 'LAB', '血液', 68.00, '检验费', 11, '无需空腹。'),
    (208, 'LAB008', 'C反应蛋白', 'LAB', '血液', 42.00, '检验费', 11, '无需特殊准备。'),
    (209, 'LAB009', '甲状腺功能三项', 'LAB', '血液', 150.00, '检验费', 11, '抽血前避免剧烈运动。'),
    (210, 'LAB010', '尿酸', 'LAB', '血液', 28.00, '检验费', 11, '近期避免大量饮酒。'),
    (301, 'TREAT001', '清创缝合', 'TREATMENT', '创口', 150.00, '处置费', 2, '需局部麻醉。'),
    (302, 'TREAT002', '换药', 'TREATMENT', '患处', 30.00, '处置费', 2, '保持创面清洁干燥。'),
    (303, 'TREAT003', '石膏固定', 'TREATMENT', '患肢', 200.00, '处置费', 4, '固定前需影像确认骨折位置。'),
    (305, 'CT002', '胸部CT平扫', 'IMAGING', '胸部', 380.00, '检查费', 3, '屏气配合检查。'),
    (306, 'CT003', '腰椎CT平扫', 'IMAGING', '腰椎', 320.00, '检查费', 3, '检查前去除腰部金属物。'),
    (307, 'US001', '泌尿系超声', 'IMAGING', '泌尿系统', 160.00, '检查费', 3, '检查前适量饮水憋尿。'),
    (308, 'US002', '妇科超声', 'IMAGING', '盆腔', 180.00, '检查费', 3, '经腹检查需适度憋尿。'),
    (309, 'US003', '甲状腺超声', 'IMAGING', '甲状腺', 120.00, '检查费', 3, '无需特殊准备。'),
    (310, 'XR002', '四肢X线', 'IMAGING', '四肢', 140.00, '检查费', 3, '按技术员要求摆位。'),
    (311, 'XR003', '胸椎X线', 'IMAGING', '胸椎', 140.00, '检查费', 3, '检查前去除金属物。'),
    (312, 'ECG002', '动态血压监测', 'IMAGING', '心血管', 120.00, '检查费', 3, '佩戴期间避免沐浴。')
ON CONFLICT (exam_item_id) DO UPDATE
SET tech_code = EXCLUDED.tech_code,
    exam_name = EXCLUDED.exam_name,
    exam_type = EXCLUDED.exam_type,
    body_part = EXCLUDED.body_part,
    price = EXCLUDED.price,
    price_type = EXCLUDED.price_type,
    deptment_id = EXCLUDED.deptment_id,
    preparation = EXCLUDED.preparation;

INSERT INTO drug_item (drug_id, drug_code, drug_name, drug_type, drug_dosage, specification, unit, price, drug_stock, manufacturer, is_prescription, creation_date)
OVERRIDING SYSTEM VALUE
VALUES
    (1, 'AMXL', '阿莫西林胶囊', '西药', '胶囊', '0.5g*24粒', '盒', 12.50, 500, '华北制药', TRUE, CURRENT_DATE),
    (2, 'BLF', '布洛芬缓释胶囊', '西药', '胶囊', '0.3g*20粒', '盒', 15.80, 300, '中美史克', TRUE, CURRENT_DATE),
    (3, 'XCDP', '硝苯地平缓释片', '西药', '片剂', '30mg*30片', '盒', 28.00, 260, '拜耳医药', TRUE, CURRENT_DATE),
    (4, 'ASPL', '阿司匹林肠溶片', '西药', '片剂', '100mg*30片', '盒', 9.50, 420, '沈阳药业', TRUE, CURRENT_DATE),
    (5, 'EJSG', '盐酸二甲双胍片', '西药', '片剂', '0.5g*30片', '盒', 18.00, 360, '中美上海', TRUE, CURRENT_DATE),
    (6, 'PDL', '蒲地蓝消炎口服液', '中成药', '口服液', '10ml*12支', '盒', 35.00, 180, '济川药业', TRUE, CURRENT_DATE),
    (7, 'GMQR', '感冒清热颗粒', '中成药', '颗粒', '12g*10袋', '盒', 15.00, 350, '同仁堂', FALSE, CURRENT_DATE),
    (8, 'YNBY', '云南白药气雾剂', '中成药', '气雾剂', '85g', '瓶', 38.00, 150, '云南白药', TRUE, CURRENT_DATE),
    (9, 'TBKW', '头孢克肟分散片', '西药', '片剂', '0.1g*6片', '盒', 22.00, 280, '白云山', TRUE, CURRENT_DATE),
    (10, 'MTS', '蒙脱石散', '西药', '散剂', '3g*10袋', '盒', 12.00, 200, '博福-益普生', FALSE, CURRENT_DATE),
    (11, 'DYYAF', '对乙酰氨基酚片', '西药', '片剂', '0.5g*24片', '盒', 8.50, 450, '东北制药', FALSE, CURRENT_DATE),
    (12, 'AMLZ', '奥美拉唑肠溶胶囊', '西药', '胶囊', '20mg*14粒', '盒', 24.00, 320, '阿斯利康', TRUE, CURRENT_DATE),
    (13, 'JXA', '缬沙坦胶囊', '西药', '胶囊', '80mg*14粒', '盒', 32.00, 260, '诺华', TRUE, CURRENT_DATE),
    (14, 'ATFTT', '阿托伐他汀钙片', '西药', '片剂', '20mg*7片', '盒', 36.00, 210, '辉瑞', TRUE, CURRENT_DATE),
    (15, 'LLTD', '氯雷他定片', '西药', '片剂', '10mg*12片', '盒', 14.00, 340, '开瑞坦', FALSE, CURRENT_DATE),
    (16, 'FFAFFA', '复方氨酚烷胺胶囊', '西药', '胶囊', '10粒/盒', '盒', 16.00, 280, '哈药集团', FALSE, CURRENT_DATE),
    (17, 'ZYFSX', '左氧氟沙星片', '西药', '片剂', '0.5g*6片', '盒', 26.00, 240, '第一三共', TRUE, CURRENT_DATE),
    (18, 'FTL', '双氯芬酸二乙胺乳胶剂', '西药', '外用', '20g', '支', 28.00, 160, '扶他林', FALSE, CURRENT_DATE),
    (19, 'SLS', '0.9%氯化钠注射液', '西药', '注射液', '500ml', '瓶', 4.00, 600, '科伦药业', TRUE, CURRENT_DATE),
    (20, 'VITD', '维生素D滴剂', '西药', '滴剂', '24粒', '盒', 32.00, 180, '国药集团', FALSE, CURRENT_DATE),
    (21, 'SMLY', '沙美特罗替卡松吸入粉雾剂', '西药', '吸入剂', '50/250ug', '盒', 168.00, 120, '葛兰素史克', TRUE, CURRENT_DATE),
    (22, 'MTSJ', '孟鲁司特钠片', '西药', '片剂', '10mg*7片', '盒', 28.00, 190, '默沙东', TRUE, CURRENT_DATE),
    (23, 'QXNN', '曲昔奈德鼻喷雾剂', '西药', '喷雾剂', '120喷', '瓶', 42.00, 110, '仙琚制药', TRUE, CURRENT_DATE),
    (24, 'KFS', '口服补液盐散', '西药', '散剂', '5.125g*6袋', '盒', 9.00, 210, '康恩贝', FALSE, CURRENT_DATE),
    (25, 'BSS', '铝碳酸镁咀嚼片', '西药', '片剂', '0.5g*24片', '盒', 22.00, 210, '拜耳', TRUE, CURRENT_DATE),
    (26, 'DSMT', '多潘立酮片', '西药', '片剂', '10mg*30片', '盒', 18.00, 180, '西安杨森', TRUE, CURRENT_DATE),
    (27, 'ACS', '阿卡波糖片', '西药', '片剂', '50mg*30片', '盒', 36.00, 220, '拜耳', TRUE, CURRENT_DATE),
    (28, 'LSJ', '氯沙坦钾片', '西药', '片剂', '50mg*14片', '盒', 28.00, 200, '默沙东', TRUE, CURRENT_DATE),
    (29, 'MHQ', '美洛昔康片', '西药', '片剂', '7.5mg*10片', '盒', 23.00, 180, '扬子江', TRUE, CURRENT_DATE),
    (30, 'TSB', '碳酸氢钠片', '西药', '片剂', '0.5g*100片', '瓶', 6.00, 240, '石药集团', TRUE, CURRENT_DATE),
    (31, 'FQJ', '复方黄黛片', '中成药', '片剂', '0.4g*36片', '盒', 31.00, 120, '北京同仁堂', TRUE, CURRENT_DATE),
    (32, 'DHS', '地红霉素肠溶片', '西药', '片剂', '0.25g*6片', '盒', 34.00, 100, '海南制药', TRUE, CURRENT_DATE),
    (33, 'CGZ', '甲硝唑片', '西药', '片剂', '0.2g*24片', '盒', 6.50, 320, '石药集团', TRUE, CURRENT_DATE),
    (34, 'LXJ', '洛索洛芬钠片', '西药', '片剂', '60mg*12片', '盒', 17.00, 160, '第一三共', TRUE, CURRENT_DATE),
    (35, 'KT', '酮替芬片', '西药', '片剂', '1mg*100片', '瓶', 11.00, 150, '辰欣药业', FALSE, CURRENT_DATE),
    (36, 'JSGY', '金嗓开音胶囊', '中成药', '胶囊', '0.4g*24粒', '盒', 28.00, 120, '西安碑林', TRUE, CURRENT_DATE),
    (37, 'YHTG', '银黄含片', '中成药', '含片', '24片', '盒', 14.00, 150, '贵州百灵', FALSE, CURRENT_DATE),
    (38, 'YYJJ', '右旋糖酐铁口服液', '西药', '口服液', '10ml*12支', '盒', 26.00, 90, '哈药集团', TRUE, CURRENT_DATE),
    (39, 'GJTN', '骨化三醇软胶囊', '西药', '胶囊', '0.25ug*10粒', '盒', 42.00, 80, '罗氏', TRUE, CURRENT_DATE),
    (40, 'BDNF', '布地奈德鼻喷雾剂', '西药', '喷雾剂', '120喷', '瓶', 58.00, 100, '阿斯利康', TRUE, CURRENT_DATE)
ON CONFLICT (drug_id) DO UPDATE
SET drug_code = EXCLUDED.drug_code,
    drug_name = EXCLUDED.drug_name,
    drug_type = EXCLUDED.drug_type,
    drug_dosage = EXCLUDED.drug_dosage,
    specification = EXCLUDED.specification,
    unit = EXCLUDED.unit,
    price = EXCLUDED.price,
    drug_stock = GREATEST(drug_item.drug_stock, EXCLUDED.drug_stock),
    manufacturer = EXCLUDED.manufacturer,
    is_prescription = EXCLUDED.is_prescription;

CREATE TEMP TABLE tmp_demo_doctors AS
WITH dept_seed AS (
    SELECT *
    FROM (VALUES
        (1, '内科', 'OUTPATIENT', 3),
        (2, '外科', 'OUTPATIENT', 3),
        (3, '影像科', 'IMAGING', 2),
        (4, '骨科', 'OUTPATIENT', 3),
        (5, '儿科', 'OUTPATIENT', 3),
        (6, '妇产科', 'OUTPATIENT', 2),
        (7, '眼科', 'OUTPATIENT', 2),
        (8, '皮肤科', 'OUTPATIENT', 2),
        (9, '神经内科', 'OUTPATIENT', 3),
        (10, '心血管内科', 'OUTPATIENT', 3),
        (11, '检验科', 'LAB', 2),
        (12, '康复科', 'OUTPATIENT', 2),
        (13, '呼吸内科', 'OUTPATIENT', 3),
        (14, '消化内科', 'OUTPATIENT', 3),
        (15, '内分泌科', 'OUTPATIENT', 3),
        (16, '肾内科', 'OUTPATIENT', 2),
        (17, '普外科', 'OUTPATIENT', 3),
        (18, '神经外科', 'OUTPATIENT', 2),
        (19, '泌尿外科', 'OUTPATIENT', 2),
        (20, '胸外科', 'OUTPATIENT', 2),
        (21, '妇科', 'OUTPATIENT', 3),
        (22, '产科', 'OUTPATIENT', 3),
        (23, '耳鼻喉科', 'OUTPATIENT', 2),
        (24, '口腔科', 'OUTPATIENT', 2),
        (25, '急诊科', 'OUTPATIENT', 3),
        (26, '中医科', 'OUTPATIENT', 2)
    ) AS t(dept_id, dept_name, doctor_type, doctor_count)
),
doctor_ranked AS (
    SELECT
        ROW_NUMBER() OVER (ORDER BY dept_id, slot_no) AS seq,
        dept_id,
        dept_name,
        doctor_type,
        slot_no
    FROM dept_seed
    CROSS JOIN LATERAL generate_series(1, doctor_count) AS slot_no
)
SELECT
    810000000000 + seq AS doctor_id,
    (
        (ARRAY['陈','林','顾','沈','孟','许','贺','郭','邵','宋','陶','程','韩','陆','邱','彭','唐','高','罗','魏','胡','苏','黎','郑'])[((seq - 1) % 24) + 1] ||
        (ARRAY['思远','知行','嘉言','若宁','承安','景然','雨桐','安禾','书瑶','逸辰','清越','景行','昱衡','沐言','舒宁','星妍','闻溪','庭舟','初夏','泽宁','予安','静姝','书澄','明哲','可心','言溪','怀瑾','靖雯','星野','云舒','宸安','映秋','和悦','乐彤','南乔','以晴'])[((seq - 1) % 36) + 1]
    ) AS doctor_name,
    dept_id,
    dept_name
    ,
    slot_no
FROM doctor_ranked;

CREATE TEMP TABLE tmp_demo_patients AS
SELECT
    seq,
    820000000000 + seq AS patient_id,
    (
        (ARRAY['周','吴','谢','徐','袁','杜','曹','丁','潘','姜','夏','傅','钟','江','崔','梁','侯','卢','汪','任','叶','马','方','蔡'])[((seq - 1) % 24) + 1] ||
        (ARRAY['知夏','景行','若溪','安宁','书逸','语棠','明轩','亦航','嘉悦','星妍','晨曦','浩然','可歆','言初','映雪','闻笙','沐阳','舒然','嘉木','清和','乐瑶','承泽','念安','子衡','予宁','乔安','语晴','牧之','心怡','时安'])[((seq - 1) % 30) + 1]
    ) AS patient_name
FROM generate_series(1, 120) AS seq;

CREATE TEMP TABLE tmp_demo_appointment_seed AS
WITH date_seed AS (
    SELECT
        work_date::date,
        ROW_NUMBER() OVER (ORDER BY work_date) AS day_no
    FROM generate_series(CURRENT_DATE - 10, CURRENT_DATE + 7, interval '1 day') AS work_date
),
schedule_like AS (
    SELECT
        ROW_NUMBER() OVER (ORDER BY ds.work_date, d.dept_id, d.doctor_id, d.slot_no) AS seq,
        d.doctor_id,
        d.doctor_name,
        d.dept_id,
        d.dept_name,
        ds.work_date,
        CASE WHEN d.slot_no = 2 AND d.dept_id = 25 THEN 'EVENING' ELSE 'MORNING' END AS time_slot,
        CASE WHEN d.slot_no = 1 THEN 3 WHEN d.slot_no = 2 THEN 2 ELSE 1 END AS regist_level_id
    FROM tmp_demo_doctors d
    JOIN date_seed ds ON TRUE
    WHERE
        d.slot_no = 1
        OR (d.slot_no = 2 AND MOD(ds.day_no, 2) = 0)
        OR (d.slot_no = 3 AND ds.work_date <= CURRENT_DATE AND MOD(ds.day_no, 3) = 0)
),
limited AS (
    SELECT *
    FROM schedule_like
    WHERE seq <= 220
)
SELECT
    l.seq,
    950000000000 + l.seq AS appointment_id,
    p.patient_id,
    p.patient_name,
    doctor_id,
    doctor_name,
    dept_id,
    dept_name,
    work_date,
    time_slot,
    regist_level_id,
    CASE
        WHEN work_date < CURRENT_DATE THEN CASE WHEN MOD(l.seq, 9) = 0 THEN 'CANCELLED' ELSE 'FINISHED' END
        WHEN work_date = CURRENT_DATE THEN CASE
            WHEN MOD(l.seq, 7) IN (0, 1) THEN 'WAITING'
            WHEN MOD(l.seq, 7) = 2 THEN 'DOCTORING'
            ELSE 'FINISHED'
        END
        ELSE 'WAITING'
    END AS appointment_status
FROM limited l
JOIN tmp_demo_patients p
  ON p.seq = ((l.seq - 1) % 120) + 1;

CREATE TEMP TABLE tmp_demo_record_seed AS
SELECT
    970000000000 + ROW_NUMBER() OVER (ORDER BY appointment_id) AS record_id,
    appointment_id,
    patient_id,
    patient_name,
    doctor_id,
    doctor_name,
    dept_name,
    work_date,
    seq,
    CASE
        WHEN dept_name = '呼吸内科' THEN '急性上呼吸道感染'
        WHEN dept_name = '心血管内科' THEN '高血压复诊'
        WHEN dept_name = '内分泌科' THEN '2型糖尿病复诊'
        WHEN dept_name IN ('骨科', '康复科') THEN '腰椎间盘突出伴下肢放射痛'
        WHEN dept_name IN ('神经内科', '神经外科') THEN '偏头痛伴眩晕'
        WHEN dept_name = '消化内科' THEN '慢性胃炎'
        WHEN dept_name = '儿科' THEN '儿童发热待查'
        WHEN dept_name = '皮肤科' THEN '接触性皮炎'
        WHEN dept_name IN ('妇科', '妇产科') THEN '阴道炎伴下腹不适'
        WHEN dept_name = '产科' THEN '孕中期常规产检'
        WHEN dept_name = '泌尿外科' THEN '泌尿系结石'
        WHEN dept_name = '肾内科' THEN '慢性肾脏病随访'
        WHEN dept_name = '口腔科' THEN '智齿冠周炎'
        WHEN dept_name = '眼科' THEN '过敏性结膜炎'
        WHEN dept_name = '耳鼻喉科' THEN '急性咽炎'
        WHEN dept_name = '胸外科' THEN '肺结节随访评估'
        WHEN dept_name IN ('外科', '普外科') THEN '胆囊炎待进一步评估'
        WHEN dept_name = '急诊科' THEN '车祸后头部外伤、四肢疼痛'
        WHEN dept_name = '中医科' THEN '失眠伴颈肩部酸痛'
        ELSE '内科常见病复诊'
    END AS scenario_title,
    appointment_status
FROM tmp_demo_appointment_seed
WHERE work_date <= CURRENT_DATE
  AND appointment_status IN ('FINISHED', 'DOCTORING')
LIMIT 120;

INSERT INTO medical_record (
    record_id, appointment_id, patient_id, patient_name, doctor_id, doctor_name,
    chief_complaint, present_illness, past_history, allergy, physique, present_treat,
    diagnosis, ai_suggestion, proposal, cure, careful, status, created_at, updated_at
)
SELECT
    record_id,
    appointment_id,
    patient_id,
    patient_name,
    doctor_id,
    doctor_name,
    CASE
        WHEN scenario_title = '急性上呼吸道感染' THEN '咳嗽、咽痛 3 天，伴低热。'
        WHEN scenario_title = '高血压复诊' THEN '反复头晕 1 周，既往高血压多年。'
        WHEN scenario_title = '2型糖尿病复诊' THEN '空腹血糖控制欠佳 2 月。'
        WHEN scenario_title = '腰椎间盘突出伴下肢放射痛' THEN '腰痛伴右下肢麻木 2 周。'
        WHEN scenario_title = '偏头痛伴眩晕' THEN '反复偏头痛 1 月，近 2 天加重伴眩晕。'
        WHEN scenario_title = '慢性胃炎' THEN '上腹胀痛、反酸 5 天。'
        WHEN scenario_title = '儿童发热待查' THEN '发热 1 天，伴咽红、食欲下降。'
        WHEN scenario_title = '接触性皮炎' THEN '双前臂瘙痒性红斑 3 天。'
        WHEN scenario_title = '阴道炎伴下腹不适' THEN '白带增多伴外阴不适 4 天。'
        WHEN scenario_title = '孕中期常规产检' THEN '孕 24 周，来院常规产检。'
        WHEN scenario_title = '泌尿系结石' THEN '右侧腰腹部绞痛 6 小时。'
        WHEN scenario_title = '慢性肾脏病随访' THEN '慢性肾病复查，近期乏力。'
        WHEN scenario_title = '智齿冠周炎' THEN '右下后牙肿痛 2 天。'
        WHEN scenario_title = '过敏性结膜炎' THEN '双眼痒、流泪 1 周。'
        WHEN scenario_title = '急性咽炎' THEN '咽痛伴吞咽不适 2 天。'
        WHEN scenario_title = '肺结节随访评估' THEN '体检发现肺结节后复诊。'
        WHEN scenario_title = '胆囊炎待进一步评估' THEN '右上腹疼痛伴恶心 1 天。'
        WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN '车祸后头部撞击，右下肢疼痛不能负重。'
        WHEN scenario_title = '失眠伴颈肩部酸痛' THEN '入睡困难 2 月，颈肩酸痛反复发作。'
        ELSE '反复胸闷、乏力数日。'
    END,
    scenario_title || '。患者症状随活动或进食/体位变化波动，近 1-3 日加重后就诊。',
    CASE
        WHEN scenario_title IN ('高血压复诊','2型糖尿病复诊','慢性肾脏病随访') THEN '既往有慢病病史，规律或间断服药。'
        WHEN scenario_title = '孕中期常规产检' THEN '既往孕产史已登记，无手术史。'
        ELSE '否认重大手术史及传染病史。'
    END,
    CASE
        WHEN MOD(seq, 8) = 0 THEN '青霉素过敏'
        WHEN MOD(seq, 8) = 1 THEN '海鲜过敏'
        ELSE '无明显药物过敏史'
    END,
    CASE
        WHEN scenario_title = '高血压复诊' THEN '血压 154/96mmHg，心率 82 次/分，双肺呼吸音清。'
        WHEN scenario_title = '2型糖尿病复诊' THEN '血压 132/84mmHg，BMI 偏高，足背动脉搏动可。'
        WHEN scenario_title = '腰椎间盘突出伴下肢放射痛' THEN '腰椎旁压痛，右直腿抬高试验阳性。'
        WHEN scenario_title = '偏头痛伴眩晕' THEN '神志清，颈软，双侧瞳孔等大等圆。'
        WHEN scenario_title = '儿童发热待查' THEN '体温 38.7℃，咽部充血，肺部呼吸音粗。'
        WHEN scenario_title = '接触性皮炎' THEN '双前臂可见片状红斑、抓痕，无渗出。'
        WHEN scenario_title = '阴道炎伴下腹不适' THEN '下腹轻压痛，妇检提示分泌物增多。'
        WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN '头顶部肿胀压痛，右小腿肿胀明显，活动受限。'
        ELSE '生命体征基本平稳，专科查体见相应阳性体征。'
    END,
    CASE
        WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN '院外已简单包扎固定，未系统评估。'
        WHEN scenario_title IN ('高血压复诊','2型糖尿病复诊') THEN '自行规律服用基础慢病药物。'
        ELSE '未特殊处理后就诊。'
    END,
    scenario_title,
    CASE
        WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN '{"risk":"HIGH","suggestion":"建议先完善头颅CT及肢体影像，排除颅脑损伤与骨折。"}'
        WHEN scenario_title IN ('偏头痛伴眩晕','肺结节随访评估') THEN '{"risk":"MEDIUM","suggestion":"建议结合影像及实验室检查进一步评估。"}'
        ELSE '{"risk":"LOW","suggestion":"结合临床症状及检查结果综合判断。"}'
    END::jsonb,
    CASE
        WHEN scenario_title IN ('偏头痛伴眩晕','车祸后头部外伤、四肢疼痛') THEN '建议完善头颅CT、必要时复查神经系统查体。'
        WHEN scenario_title IN ('腰椎间盘突出伴下肢放射痛') THEN '建议完善腰椎CT或 MRI。'
        WHEN scenario_title IN ('高血压复诊') THEN '建议完善心电图、血脂及动态血压监测。'
        WHEN scenario_title IN ('2型糖尿病复诊') THEN '建议完善空腹血糖、糖化血红蛋白、肾功能。'
        WHEN scenario_title IN ('慢性胃炎','胆囊炎待进一步评估') THEN '建议完善腹部超声及肝功能。'
        WHEN scenario_title IN ('儿童发热待查','急性上呼吸道感染') THEN '建议完善血常规、CRP。'
        ELSE '建议根据病情变化择期完善相关检查。'
    END,
    CASE
        WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN '急诊留观，完善影像后视结果转骨科/神经外科。'
        WHEN scenario_title = '孕中期常规产检' THEN '继续孕期规范产检，监测血糖及血压。'
        ELSE '予对症治疗并结合检查结果进一步处理。'
    END,
    CASE
        WHEN scenario_title IN ('高血压复诊','2型糖尿病复诊','慢性肾脏病随访') THEN '继续规律用药，控制饮食，1-2 周复诊。'
        WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN '如出现意识障碍、剧烈头痛、呕吐或肢体麻木加重需立即复诊。'
        ELSE '注意休息，多饮水，症状加重及时复诊。'
    END,
    CASE WHEN appointment_status = 'DOCTORING' THEN 'DIAGNOSED' ELSE 'COMPLETED' END,
    (work_date::timestamp + interval '9 hours'),
    (work_date::timestamp + interval '10 hours')
FROM tmp_demo_record_seed
ON CONFLICT (record_id) DO UPDATE
SET appointment_id = EXCLUDED.appointment_id,
    patient_id = EXCLUDED.patient_id,
    patient_name = EXCLUDED.patient_name,
    doctor_id = EXCLUDED.doctor_id,
    doctor_name = EXCLUDED.doctor_name,
    chief_complaint = EXCLUDED.chief_complaint,
    present_illness = EXCLUDED.present_illness,
    past_history = EXCLUDED.past_history,
    allergy = EXCLUDED.allergy,
    physique = EXCLUDED.physique,
    present_treat = EXCLUDED.present_treat,
    diagnosis = EXCLUDED.diagnosis,
    ai_suggestion = EXCLUDED.ai_suggestion,
    proposal = EXCLUDED.proposal,
    cure = EXCLUDED.cure,
    careful = EXCLUDED.careful,
    status = EXCLUDED.status,
    created_at = EXCLUDED.created_at,
    updated_at = EXCLUDED.updated_at;

INSERT INTO medical_record_disease (medical_record_id, disease_id)
SELECT record_id,
    CASE
        WHEN scenario_title = '急性上呼吸道感染' THEN 5
        WHEN scenario_title = '高血压复诊' THEN 2
        WHEN scenario_title = '2型糖尿病复诊' THEN 4
        WHEN scenario_title = '腰椎间盘突出伴下肢放射痛' THEN 10
        WHEN scenario_title = '偏头痛伴眩晕' THEN 1
        WHEN scenario_title = '慢性胃炎' THEN 7
        WHEN scenario_title = '儿童发热待查' THEN 15
        WHEN scenario_title = '接触性皮炎' THEN 12
        WHEN scenario_title = '阴道炎伴下腹不适' THEN 13
        WHEN scenario_title = '孕中期常规产检' THEN 23
        WHEN scenario_title = '泌尿系结石' THEN 16
        WHEN scenario_title = '慢性肾脏病随访' THEN 17
        WHEN scenario_title = '智齿冠周炎' THEN 18
        WHEN scenario_title = '过敏性结膜炎' THEN 19
        WHEN scenario_title = '急性咽炎' THEN 20
        WHEN scenario_title = '肺结节随访评估' THEN 21
        WHEN scenario_title = '胆囊炎待进一步评估' THEN 22
        WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN 9
        WHEN scenario_title = '失眠伴颈肩部酸痛' THEN 24
        ELSE 2
    END AS disease_id
FROM tmp_demo_record_seed
ON CONFLICT DO NOTHING;

INSERT INTO prescription (
    prescription_id, record_id, drug_id, drug_name, dosage, frequency,
    usage_instruction, days_supply, quantity, drug_state, creation_time, dispensed_at, dispensed_by
)
SELECT
    980000000000 + ROW_NUMBER() OVER (ORDER BY record_id) * 10 + 1 AS prescription_id,
    record_id,
    CASE
        WHEN scenario_title = '急性上呼吸道感染' THEN 16
        WHEN scenario_title = '高血压复诊' THEN 13
        WHEN scenario_title = '2型糖尿病复诊' THEN 5
        WHEN scenario_title = '腰椎间盘突出伴下肢放射痛' THEN 29
        WHEN scenario_title = '偏头痛伴眩晕' THEN 2
        WHEN scenario_title = '慢性胃炎' THEN 12
        WHEN scenario_title = '儿童发热待查' THEN 11
        WHEN scenario_title = '接触性皮炎' THEN 15
        WHEN scenario_title = '阴道炎伴下腹不适' THEN 33
        WHEN scenario_title = '孕中期常规产检' THEN 20
        WHEN scenario_title = '泌尿系结石' THEN 17
        WHEN scenario_title = '慢性肾脏病随访' THEN 30
        WHEN scenario_title = '智齿冠周炎' THEN 17
        WHEN scenario_title = '过敏性结膜炎' THEN 15
        WHEN scenario_title = '急性咽炎' THEN 37
        WHEN scenario_title = '肺结节随访评估' THEN 21
        WHEN scenario_title = '胆囊炎待进一步评估' THEN 25
        WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN 8
        WHEN scenario_title = '失眠伴颈肩部酸痛' THEN 31
        ELSE 13
    END AS drug_id,
    CASE
        WHEN scenario_title = '急性上呼吸道感染' THEN '复方氨酚烷胺胶囊'
        WHEN scenario_title = '高血压复诊' THEN '缬沙坦胶囊'
        WHEN scenario_title = '2型糖尿病复诊' THEN '盐酸二甲双胍片'
        WHEN scenario_title = '腰椎间盘突出伴下肢放射痛' THEN '美洛昔康片'
        WHEN scenario_title = '偏头痛伴眩晕' THEN '布洛芬缓释胶囊'
        WHEN scenario_title = '慢性胃炎' THEN '奥美拉唑肠溶胶囊'
        WHEN scenario_title = '儿童发热待查' THEN '对乙酰氨基酚片'
        WHEN scenario_title = '接触性皮炎' THEN '氯雷他定片'
        WHEN scenario_title = '阴道炎伴下腹不适' THEN '甲硝唑片'
        WHEN scenario_title = '孕中期常规产检' THEN '维生素D滴剂'
        WHEN scenario_title = '泌尿系结石' THEN '左氧氟沙星片'
        WHEN scenario_title = '慢性肾脏病随访' THEN '碳酸氢钠片'
        WHEN scenario_title = '智齿冠周炎' THEN '左氧氟沙星片'
        WHEN scenario_title = '过敏性结膜炎' THEN '氯雷他定片'
        WHEN scenario_title = '急性咽炎' THEN '银黄含片'
        WHEN scenario_title = '肺结节随访评估' THEN '沙美特罗替卡松吸入粉雾剂'
        WHEN scenario_title = '胆囊炎待进一步评估' THEN '铝碳酸镁咀嚼片'
        WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN '云南白药气雾剂'
        WHEN scenario_title = '失眠伴颈肩部酸痛' THEN '复方黄黛片'
        ELSE '缬沙坦胶囊'
    END AS drug_name,
    CASE
        WHEN scenario_title IN ('高血压复诊','2型糖尿病复诊','慢性肾脏病随访') THEN '1片'
        WHEN scenario_title IN ('车祸后头部外伤、四肢疼痛') THEN '外用适量'
        ELSE '1次1粒/片'
    END AS dosage,
    CASE WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN 'tid' ELSE 'bid' END AS frequency,
    CASE
        WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN '外用喷于患处'
        WHEN scenario_title IN ('慢性胃炎','胆囊炎待进一步评估') THEN '饭前口服'
        ELSE '饭后口服'
    END AS usage_instruction,
    CASE WHEN scenario_title IN ('高血压复诊','2型糖尿病复诊','慢性肾脏病随访') THEN 14 ELSE 5 END AS days_supply,
    CASE WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN 2 ELSE 1 * (CASE WHEN scenario_title IN ('高血压复诊','2型糖尿病复诊','慢性肾脏病随访') THEN 2 ELSE 1 END) * (CASE WHEN scenario_title = '儿童发热待查' THEN 2 ELSE 1 END) * 10 END AS quantity,
    CASE WHEN MOD(record_id, 3) = 0 THEN 'DISPENSED' ELSE 'UNDISPENSED' END,
    (work_date::timestamp + interval '10 hours'),
    CASE WHEN MOD(record_id, 3) = 0 THEN (work_date::timestamp + interval '11 hours') ELSE NULL END,
    CASE WHEN MOD(record_id, 3) = 0 THEN 810000000083 ELSE NULL END
FROM tmp_demo_record_seed
ON CONFLICT (prescription_id) DO NOTHING;

INSERT INTO prescription (
    prescription_id, record_id, drug_id, drug_name, dosage, frequency,
    usage_instruction, days_supply, quantity, drug_state, creation_time, dispensed_at, dispensed_by
)
SELECT
    980000000000 + ROW_NUMBER() OVER (ORDER BY record_id) * 10 + 2 AS prescription_id,
    record_id,
    CASE
        WHEN scenario_title = '高血压复诊' THEN 14
        WHEN scenario_title = '2型糖尿病复诊' THEN 27
        WHEN scenario_title = '急性上呼吸道感染' THEN 7
        WHEN scenario_title = '腰椎间盘突出伴下肢放射痛' THEN 18
        WHEN scenario_title = '慢性胃炎' THEN 25
        WHEN scenario_title = '儿童发热待查' THEN 24
        WHEN scenario_title = '偏头痛伴眩晕' THEN 11
        ELSE NULL
    END,
    CASE
        WHEN scenario_title = '高血压复诊' THEN '阿托伐他汀钙片'
        WHEN scenario_title = '2型糖尿病复诊' THEN '阿卡波糖片'
        WHEN scenario_title = '急性上呼吸道感染' THEN '感冒清热颗粒'
        WHEN scenario_title = '腰椎间盘突出伴下肢放射痛' THEN '双氯芬酸二乙胺乳胶剂'
        WHEN scenario_title = '慢性胃炎' THEN '铝碳酸镁咀嚼片'
        WHEN scenario_title = '儿童发热待查' THEN '口服补液盐散'
        WHEN scenario_title = '偏头痛伴眩晕' THEN '对乙酰氨基酚片'
        ELSE NULL
    END,
    '1次1片',
    'bid',
    '按医嘱使用',
    5,
    10,
    CASE WHEN MOD(record_id, 4) = 0 THEN 'DISPENSED' ELSE 'UNDISPENSED' END,
    (work_date::timestamp + interval '10 hours 10 minutes'),
    CASE WHEN MOD(record_id, 4) = 0 THEN (work_date::timestamp + interval '11 hours 10 minutes') ELSE NULL END,
    CASE WHEN MOD(record_id, 4) = 0 THEN 810000000083 ELSE NULL END
FROM tmp_demo_record_seed
WHERE scenario_title IN ('高血压复诊','2型糖尿病复诊','急性上呼吸道感染','腰椎间盘突出伴下肢放射痛','慢性胃炎','儿童发热待查','偏头痛伴眩晕')
ON CONFLICT (prescription_id) DO NOTHING;

INSERT INTO exam_order (
    exam_order_id, record_id, appointment_id, exam_item_id, item_name, exam_position, exam_notes,
    request_employee_id, result_employee_id, status, ordered_at, result_time, result_summary, remark
)
SELECT
    975000000000 + ROW_NUMBER() OVER (ORDER BY record_id) * 10 + 1 AS exam_order_id,
    record_id,
    appointment_id,
    CASE
        WHEN scenario_title IN ('偏头痛伴眩晕','车祸后头部外伤、四肢疼痛') THEN 101
        WHEN scenario_title = '肺结节随访评估' THEN 305
        WHEN scenario_title = '腰椎间盘突出伴下肢放射痛' THEN 306
        WHEN scenario_title = '高血压复诊' THEN 105
        WHEN scenario_title = '2型糖尿病复诊' THEN 207
        WHEN scenario_title IN ('慢性胃炎','胆囊炎待进一步评估') THEN 103
        WHEN scenario_title IN ('儿童发热待查','急性上呼吸道感染') THEN 201
        WHEN scenario_title = '泌尿系结石' THEN 307
        WHEN scenario_title = '阴道炎伴下腹不适' THEN 308
        WHEN scenario_title = '过敏性结膜炎' THEN 309
        WHEN scenario_title = '智齿冠周炎' THEN 201
        WHEN scenario_title = '急性咽炎' THEN 208
        ELSE 201
    END AS exam_item_id,
    CASE
        WHEN scenario_title IN ('偏头痛伴眩晕','车祸后头部外伤、四肢疼痛') THEN '头部CT平扫'
        WHEN scenario_title = '肺结节随访评估' THEN '胸部CT平扫'
        WHEN scenario_title = '腰椎间盘突出伴下肢放射痛' THEN '腰椎CT平扫'
        WHEN scenario_title = '高血压复诊' THEN '心电图'
        WHEN scenario_title = '2型糖尿病复诊' THEN '糖化血红蛋白'
        WHEN scenario_title IN ('慢性胃炎','胆囊炎待进一步评估') THEN '腹部B超'
        WHEN scenario_title IN ('儿童发热待查','急性上呼吸道感染') THEN '血常规'
        WHEN scenario_title = '泌尿系结石' THEN '泌尿系超声'
        WHEN scenario_title = '阴道炎伴下腹不适' THEN '妇科超声'
        WHEN scenario_title = '过敏性结膜炎' THEN '甲状腺超声'
        WHEN scenario_title = '急性咽炎' THEN 'C反应蛋白'
        ELSE '血常规'
    END AS item_name,
    CASE
        WHEN scenario_title IN ('偏头痛伴眩晕','车祸后头部外伤、四肢疼痛') THEN '头颅'
        WHEN scenario_title = '肺结节随访评估' THEN '胸部'
        WHEN scenario_title = '腰椎间盘突出伴下肢放射痛' THEN '腰椎'
        WHEN scenario_title = '泌尿系结石' THEN '双肾输尿管膀胱区'
        WHEN scenario_title = '阴道炎伴下腹不适' THEN '盆腔'
        ELSE NULL
    END AS exam_position,
    '演示检查申请单',
    doctor_id,
    CASE WHEN appointment_status = 'DOCTORING' THEN NULL ELSE 810000000007 END AS result_employee_id,
    CASE
        WHEN appointment_status = 'DOCTORING' THEN 'IN_PROGRESS'
        WHEN scenario_title IN ('孕中期常规产检','接触性皮炎') THEN 'ORDERED'
        ELSE 'COMPLETED'
    END AS status,
    (work_date::timestamp + interval '10 hours 30 minutes') AS ordered_at,
    CASE
        WHEN appointment_status = 'DOCTORING' THEN NULL
        WHEN scenario_title IN ('孕中期常规产检','接触性皮炎') THEN NULL
        ELSE (work_date::timestamp + interval '14 hours')
    END AS result_time,
    CASE
        WHEN scenario_title = '偏头痛伴眩晕' THEN '未见急性颅内出血征象。'
        WHEN scenario_title = '车祸后头部外伤、四肢疼痛' THEN '右小腿可疑骨皮质连续性中断，建议骨科结合影像处理。'
        WHEN scenario_title = '肺结节随访评估' THEN '右上肺磨玻璃结节较前变化不大。'
        WHEN scenario_title = '高血压复诊' THEN '窦性心律，偶发室早。'
        WHEN scenario_title = '2型糖尿病复诊' THEN '糖化血红蛋白升高，提示近期血糖控制欠佳。'
        WHEN scenario_title = '慢性胃炎' THEN '肝胆胰脾超声未见明显异常。'
        WHEN scenario_title = '儿童发热待查' THEN '白细胞轻度升高。'
        WHEN scenario_title = '急性上呼吸道感染' THEN '中性粒细胞比例轻度升高。'
        WHEN scenario_title = '泌尿系结石' THEN '右肾盂可见强回声伴后方声影。'
        WHEN scenario_title = '阴道炎伴下腹不适' THEN '盆腔少量积液。'
        ELSE NULL
    END AS result_summary,
    CASE
        WHEN scenario_title IN ('偏头痛伴眩晕','车祸后头部外伤、四肢疼痛','肺结节随访评估') THEN '可联动 CT 工作台演示'
        ELSE '常规医技结果'
    END AS remark
FROM tmp_demo_record_seed
ON CONFLICT (exam_order_id) DO NOTHING;

CREATE TEMP TABLE tmp_demo_ct_orders AS
SELECT
    eo.exam_order_id,
    eo.record_id,
    mr.patient_id,
    mr.patient_name,
    mr.doctor_id,
    mr.doctor_name,
    eo.item_name,
    ROW_NUMBER() OVER (ORDER BY eo.exam_order_id) - 1 AS case_no
FROM exam_order eo
JOIN medical_record mr ON mr.record_id = eo.record_id
WHERE eo.item_name IN ('头部CT平扫', '胸部CT平扫', '腰椎CT平扫')
  AND eo.status = 'COMPLETED'
ORDER BY eo.exam_order_id
LIMIT 24;

INSERT INTO imaging_study (
    study_id, exam_order_id, patient_id, study_date, body_part, modality, status, study_description, study_path, created_at, updated_at
)
SELECT
    990000000000 + ROW_NUMBER() OVER (ORDER BY exam_order_id) AS study_id,
    exam_order_id,
    patient_id,
    CURRENT_TIMESTAMP - ((ROW_NUMBER() OVER (ORDER BY exam_order_id)) || ' hours')::interval,
    CASE
        WHEN item_name = '头部CT平扫' THEN '头部'
        WHEN item_name = '胸部CT平扫' THEN '胸部'
        ELSE '腰椎'
    END,
    'CT',
    'REPORTED',
    item_name || '（CQ500 演示关联）',
    '/ct-data/CQ500/CQ500_orig/CQ500CT' || case_no || ' CQ500CT' || case_no,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM tmp_demo_ct_orders
ON CONFLICT (study_id) DO NOTHING;

INSERT INTO dicom_file (
    study_id, patient_id, original_path, file_size, sop_instance_uid, series_uid, series_description, instance_no, uploaded_at
)
SELECT
    990000000000 + ROW_NUMBER() OVER (ORDER BY exam_order_id) AS study_id,
    patient_id,
    '/ct-data/CQ500/CQ500_orig/CQ500CT' || case_no || ' CQ500CT' || case_no || '/Unknown Study/CT Plain',
    1048576 + (case_no * 1024),
    '1.2.840.113619.demo.sop.' || case_no,
    '1.2.840.113619.demo.series.' || case_no,
    'CT Plain',
    1,
    CURRENT_TIMESTAMP
FROM tmp_demo_ct_orders
ON CONFLICT DO NOTHING;

INSERT INTO ai_report (
    study_id, findings, impression, mask_summary, report_url, generated_at, updated_at
)
SELECT
    990000000000 + ROW_NUMBER() OVER (ORDER BY exam_order_id) AS study_id,
    CASE
        WHEN item_name = '头部CT平扫' THEN '头颅 CT 平扫示脑实质密度未见明显异常高密度影，脑室系统形态基本可。'
        WHEN item_name = '胸部CT平扫' THEN '胸部 CT 示肺窗可见散在小结节影，未见明显胸腔积液。'
        ELSE '腰椎 CT 示椎体序列尚整，局部退行性改变可见。'
    END,
    CASE
        WHEN item_name = '头部CT平扫' THEN '未见明确急性颅内出血征象，请结合临床。'
        WHEN item_name = '胸部CT平扫' THEN '肺结节建议定期随访复查。'
        ELSE '考虑腰椎退变，必要时进一步 MRI 评估。'
    END,
    '关联 CQ500 演示数据，AI 结果仅供医生参考。',
    '/ct-workbench/reports/' || (990000000000 + ROW_NUMBER() OVER (ORDER BY exam_order_id)) || '.pdf',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM tmp_demo_ct_orders
ON CONFLICT (study_id) DO NOTHING;

INSERT INTO ai_session (record_id, study_id, title, created_at, updated_at)
SELECT
    record_id,
    990000000000 + ROW_NUMBER() OVER (ORDER BY exam_order_id) AS study_id,
    'CT 会话 - ' || patient_name,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM tmp_demo_ct_orders
WHERE MOD(record_id, 2) = 0
ON CONFLICT DO NOTHING;

INSERT INTO ct_patient (
    patient_id, hospital_patient_id, hospital_user_id, patient_name, gender, birthday, phone, id_card_no,
    case_number, source_type, created_at, updated_at
)
SELECT
    7000000 + ROW_NUMBER() OVER (ORDER BY patient_id) AS ct_patient_id,
    patient_id,
    patient_id,
    patient_name,
    CASE WHEN MOD(patient_id, 2) = 0 THEN 'FEMALE' ELSE 'MALE' END,
    DATE '1975-01-01' + (((ROW_NUMBER() OVER (ORDER BY patient_id)) * 23)::int),
    '13688' || LPAD((ROW_NUMBER() OVER (ORDER BY patient_id))::text, 6, '0'),
    (420101199001010000 + ROW_NUMBER() OVER (ORDER BY patient_id))::text,
    'CT-' || RIGHT(patient_id::text, 6),
    'HOSPITAL',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM (
    SELECT DISTINCT patient_id, patient_name
    FROM tmp_demo_ct_orders
) p
ON CONFLICT (patient_id) DO NOTHING;

INSERT INTO ct_study (
    study_id, case_id, patient_id, hospital_patient_id, hospital_doctor_id, hospital_visit_id, hospital_order_id,
    hospital_record_id, accession_no, study_no, modality, body_part, study_description, study_status, data_source,
    study_path, study_time, created_at, updated_at
)
SELECT
    8800000 + ROW_NUMBER() OVER (ORDER BY exam_order_id) AS ct_study_id,
    'CQ500-CT-' || case_no,
    7000000 + ROW_NUMBER() OVER (ORDER BY exam_order_id),
    patient_id,
    doctor_id,
    appointment_id,
    exam_order_id,
    record_id,
    'ACC' || exam_order_id,
    'STU' || exam_order_id,
    'CT',
    CASE
        WHEN item_name = '头部CT平扫' THEN '头部'
        WHEN item_name = '胸部CT平扫' THEN '胸部'
        ELSE '腰椎'
    END,
    item_name || '（云医院关联演示）',
    'REPORTED',
    'HOSPITAL',
    '/ct-data/CQ500/CQ500_orig/CQ500CT' || case_no || ' CQ500CT' || case_no,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM (
    SELECT c.*, mr.appointment_id
    FROM tmp_demo_ct_orders c
    JOIN medical_record mr ON mr.record_id = c.record_id
) x
ON CONFLICT (study_id) DO NOTHING;

INSERT INTO ct_report (
    study_id, hospital_patient_id, hospital_doctor_id, report_no, report_title, exam_method,
    imaging_findings, imaging_diagnosis, recommendation, ai_generated, status, created_by, reviewed_by, finalized_at,
    created_at, updated_at
)
SELECT
    8800000 + ROW_NUMBER() OVER (ORDER BY exam_order_id) AS ct_study_id,
    patient_id,
    doctor_id,
    'CTR' || exam_order_id,
    item_name || '报告',
    item_name,
    CASE
        WHEN item_name = '头部CT平扫' THEN '头颅平扫未见明显急性异常高密度影。'
        WHEN item_name = '胸部CT平扫' THEN '胸部可见小结节影，边界尚清。'
        ELSE '腰椎退行性改变。'
    END,
    CASE
        WHEN item_name = '头部CT平扫' THEN '未见明确急性颅内出血。'
        WHEN item_name = '胸部CT平扫' THEN '建议定期胸部影像随访。'
        ELSE '考虑腰椎退变。'
    END,
    'AI 结果仅供参考，最终诊断以影像医师审核为准。',
    TRUE,
    'FINALIZED',
    doctor_id,
    doctor_id,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM tmp_demo_ct_orders
ON CONFLICT DO NOTHING;

INSERT INTO ct_ai_analysis (
    study_id, hospital_patient_id, hospital_doctor_id, doctor_id, provider, model, purpose, risk_level,
    has_abnormality, summary, findings, suggestions, raw_response, disclaimer, created_at
)
SELECT
    8800000 + ROW_NUMBER() OVER (ORDER BY exam_order_id) AS ct_study_id,
    patient_id,
    doctor_id,
    doctor_id,
    'demo-provider',
    'demo-ct-model',
    'IMAGING_ANALYSIS',
    CASE WHEN item_name = '头部CT平扫' THEN 'MEDIUM' ELSE 'LOW' END,
    CASE WHEN item_name IN ('胸部CT平扫', '腰椎CT平扫') THEN TRUE ELSE FALSE END,
    CASE
        WHEN item_name = '头部CT平扫' THEN 'AI 未提示明确急性颅内出血，建议结合临床症状。'
        WHEN item_name = '胸部CT平扫' THEN 'AI 提示肺部小结节，建议随访。'
        ELSE 'AI 提示腰椎退变改变。'
    END,
    '["示例结构化所见"]'::jsonb,
    '["建议结合原始影像与临床判断"]'::jsonb,
    '{"mock":true}'::jsonb,
    'AI 分析仅供医生参考，不能作为最终诊断依据。',
    CURRENT_TIMESTAMP
FROM tmp_demo_ct_orders
ON CONFLICT DO NOTHING;
