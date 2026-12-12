-- Demo data seed for appointment_db.
-- Safe to re-run: deterministic IDs + ON CONFLICT guards.

INSERT INTO regist_level (id, regist_code, regist_name, regist_fee, regist_quota, sequence_no, delmark, title) VALUES
    (1, 'PT', '普通号', 10.00, 60, 1, 1, '住院医师,主治医师'),
    (2, 'ZJ', '专家号', 30.00, 40, 2, 1, '副主任医师,主任医师'),
    (3, 'ZZYS', '主任医师号', 50.00, 25, 3, 1, '主任医师')
ON CONFLICT (id) DO UPDATE
SET regist_code = EXCLUDED.regist_code,
    regist_name = EXCLUDED.regist_name,
    regist_fee = EXCLUDED.regist_fee,
    regist_quota = EXCLUDED.regist_quota,
    sequence_no = EXCLUDED.sequence_no,
    delmark = EXCLUDED.delmark,
    title = EXCLUDED.title;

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
        (26, '中医科', 'OUTPATIENT', 2),
        (27, '麻醉科', 'TREATMENT', 2),
        (28, '药房', 'PHARMACY', 2)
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
    dept_name,
    doctor_type,
    slot_no,
    CASE
        WHEN slot_no = 1 THEN '主任医师'
        WHEN slot_no = 2 THEN '副主任医师'
        ELSE '主治医师'
    END AS title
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

CREATE TEMP TABLE tmp_demo_schedule_seed AS
WITH date_seed AS (
    SELECT
        work_date::date,
        ROW_NUMBER() OVER (ORDER BY work_date) AS day_no
    FROM generate_series(CURRENT_DATE - 10, CURRENT_DATE + 13, interval '1 day') AS work_date
)
SELECT
    910000000000 + ROW_NUMBER() OVER (ORDER BY work_date, dept_id, doctor_id, time_slot) AS schedule_id,
    doctor_id,
    dept_id,
    doctor_name,
    dept_name,
    work_date,
    time_slot,
    total_quota,
    remain_quota,
    CASE WHEN remain_quota <= 0 THEN 'FULL' ELSE 'ACTIVE' END AS status,
    regist_level_id
FROM (
    SELECT
        d.doctor_id,
        d.dept_id,
        d.doctor_name,
        d.dept_name,
        ds.work_date,
        'MORNING'::varchar(20) AS time_slot,
        CASE WHEN d.slot_no = 1 THEN 24 WHEN d.slot_no = 2 THEN 20 ELSE 16 END AS total_quota,
        CASE
            WHEN ds.work_date < CURRENT_DATE THEN GREATEST(0, (CASE WHEN d.slot_no = 1 THEN 24 WHEN d.slot_no = 2 THEN 20 ELSE 16 END) - (10 + ((ds.day_no + d.dept_id + d.slot_no) % 8)))
            WHEN ds.work_date = CURRENT_DATE THEN GREATEST(1, (CASE WHEN d.slot_no = 1 THEN 24 WHEN d.slot_no = 2 THEN 20 ELSE 16 END) - (4 + ((d.dept_id + d.slot_no) % 6)))
            ELSE GREATEST(2, (CASE WHEN d.slot_no = 1 THEN 24 WHEN d.slot_no = 2 THEN 20 ELSE 16 END) - ((ds.day_no + d.dept_id + d.slot_no) % 7))
        END AS remain_quota,
        CASE WHEN d.slot_no = 1 THEN 3 WHEN d.slot_no = 2 THEN 2 ELSE 1 END AS regist_level_id
    FROM tmp_demo_doctors d
    JOIN date_seed ds ON TRUE
    WHERE d.doctor_type = 'OUTPATIENT'
      AND (
            d.slot_no = 1
         OR (d.slot_no = 2 AND MOD(ds.day_no, 2) = 0)
         OR (d.slot_no = 3 AND EXTRACT(ISODOW FROM ds.work_date) BETWEEN 1 AND 5 AND MOD(ds.day_no, 3) = 0)
      )

    UNION ALL

    SELECT
        d.doctor_id,
        d.dept_id,
        d.doctor_name,
        d.dept_name,
        ds.work_date,
        'EVENING'::varchar(20) AS time_slot,
        18 AS total_quota,
        CASE
            WHEN ds.work_date < CURRENT_DATE THEN GREATEST(0, 18 - (8 + MOD(ds.day_no + d.slot_no, 5)))
            WHEN ds.work_date = CURRENT_DATE THEN GREATEST(3, 18 - (5 + MOD(d.dept_id, 4)))
            ELSE GREATEST(4, 18 - MOD(ds.day_no + d.dept_id, 6))
        END AS remain_quota,
        2 AS regist_level_id
    FROM tmp_demo_doctors d
    JOIN date_seed ds ON TRUE
    WHERE d.dept_id = 25
      AND d.slot_no <= 2
) seeded;

INSERT INTO schedule (schedule_id, regist_level_id, doctor_id, dept_id, doctor_name, dept_name, work_date, time_slot, total_quota, remain_quota, status)
SELECT
    schedule_id,
    regist_level_id,
    doctor_id,
    dept_id,
    doctor_name,
    dept_name,
    work_date,
    time_slot,
    total_quota,
    remain_quota,
    status
FROM tmp_demo_schedule_seed
ON CONFLICT (schedule_id) DO UPDATE
SET regist_level_id = EXCLUDED.regist_level_id,
    doctor_id = EXCLUDED.doctor_id,
    dept_id = EXCLUDED.dept_id,
    doctor_name = EXCLUDED.doctor_name,
    dept_name = EXCLUDED.dept_name,
    work_date = EXCLUDED.work_date,
    time_slot = EXCLUDED.time_slot,
    total_quota = EXCLUDED.total_quota,
    remain_quota = EXCLUDED.remain_quota,
    status = EXCLUDED.status;

CREATE TEMP TABLE tmp_demo_appointment_seed AS
WITH candidate_schedule AS (
    SELECT
        s.*,
        ROW_NUMBER() OVER (ORDER BY s.work_date, s.dept_id, s.doctor_id, s.time_slot, s.schedule_id) AS seq
    FROM tmp_demo_schedule_seed s
    WHERE s.work_date BETWEEN CURRENT_DATE - 10 AND CURRENT_DATE + 7
),
limited AS (
    SELECT *
    FROM candidate_schedule
    WHERE seq <= 220
),
patient_pick AS (
    SELECT
        l.*,
        p.patient_id,
        p.patient_name,
        ((l.seq - 1) % 120) + 1 AS patient_seq
    FROM limited l
    JOIN tmp_demo_patients p
      ON p.seq = ((l.seq - 1) % 120) + 1
)
SELECT
    950000000000 + seq AS appointment_id,
    patient_id,
    patient_name,
    schedule_id,
    work_date,
    doctor_name,
    dept_name,
    'APT' || TO_CHAR(work_date, 'YYYYMMDD') || LPAD(seq::text, 5, '0') AS appointment_no,
    1 AS visit_number,
    CASE
        WHEN work_date < CURRENT_DATE THEN CASE WHEN MOD(seq, 9) = 0 THEN 'CANCELLED' ELSE 'FINISHED' END
        WHEN work_date = CURRENT_DATE THEN CASE
            WHEN MOD(seq, 7) IN (0, 1) THEN 'WAITING'
            WHEN MOD(seq, 7) = 2 THEN 'DOCTORING'
            ELSE 'FINISHED'
        END
        ELSE 'WAITING'
    END AS status,
    CASE WHEN MOD(seq, 5) = 0 THEN 'WALK_IN' ELSE 'ONLINE' END AS source_type,
    (work_date - ((MOD(seq, 5) + 1) || ' days')::interval + ((8 + MOD(seq, 8)) || ' hours')::interval)::timestamp AS booked_at,
    CASE WHEN work_date < CURRENT_DATE AND MOD(seq, 9) = 0 THEN (work_date - interval '1 day' + interval '16 hours')::timestamp ELSE NULL END AS cancelled_at,
    'MR' || RIGHT((100000000000 + patient_id + seq)::text, 10) AS case_number,
    regist_level_id,
    CASE WHEN MOD(seq, 4) = 0 THEN 2 WHEN MOD(seq, 4) = 1 THEN 1 WHEN MOD(seq, 4) = 2 THEN 3 ELSE 4 END AS settle_category_id,
    CASE WHEN MOD(seq, 3) = 0 THEN '是' ELSE '否' END AS is_book,
    (ARRAY['微信','支付宝','银行卡','医保卡','现金'])[(MOD(seq, 5) + 1)] AS regist_method,
    CASE regist_level_id WHEN 3 THEN 50.00 WHEN 2 THEN 30.00 ELSE 10.00 END::decimal(8,2) AS regist_money
FROM patient_pick;

INSERT INTO appointment (
    appointment_id, patient_id, patient_name, schedule_id, work_date, doctor_name, dept_name,
    appointment_no, visit_number, status, source_type, booked_at, cancelled_at,
    case_number, regist_level_id, settle_category_id, is_book, regist_method, regist_money
)
SELECT
    appointment_id, patient_id, patient_name, schedule_id, work_date, doctor_name, dept_name,
    appointment_no, visit_number, status, source_type, booked_at, cancelled_at,
    case_number, regist_level_id, settle_category_id, is_book, regist_method, regist_money
FROM tmp_demo_appointment_seed
ON CONFLICT (appointment_id) DO UPDATE
SET patient_id = EXCLUDED.patient_id,
    patient_name = EXCLUDED.patient_name,
    schedule_id = EXCLUDED.schedule_id,
    work_date = EXCLUDED.work_date,
    doctor_name = EXCLUDED.doctor_name,
    dept_name = EXCLUDED.dept_name,
    appointment_no = EXCLUDED.appointment_no,
    visit_number = EXCLUDED.visit_number,
    status = EXCLUDED.status,
    source_type = EXCLUDED.source_type,
    booked_at = EXCLUDED.booked_at,
    cancelled_at = EXCLUDED.cancelled_at,
    case_number = EXCLUDED.case_number,
    regist_level_id = EXCLUDED.regist_level_id,
    settle_category_id = EXCLUDED.settle_category_id,
    is_book = EXCLUDED.is_book,
    regist_method = EXCLUDED.regist_method,
    regist_money = EXCLUDED.regist_money;

INSERT INTO waiting_queue (
    queue_id, appointment_id, patient_id, patient_name, schedule_id, work_date, queue_number, status, call_time, finish_time
)
SELECT
    955000000000 + ROW_NUMBER() OVER (ORDER BY appointment_id) AS queue_id,
    appointment_id,
    patient_id,
    patient_name,
    schedule_id,
    work_date,
    1 AS queue_number,
    CASE
        WHEN status = 'WAITING' THEN 'WAITING'
        WHEN status = 'DOCTORING' THEN 'CALLED'
        WHEN status = 'FINISHED' THEN 'FINISHED'
        ELSE 'SKIP'
    END AS queue_status,
    CASE
        WHEN status = 'DOCTORING' THEN booked_at + interval '20 minutes'
        WHEN status = 'FINISHED' THEN booked_at + interval '35 minutes'
        ELSE NULL
    END AS call_time,
    CASE WHEN status = 'FINISHED' THEN booked_at + interval '65 minutes' ELSE NULL END AS finish_time
FROM tmp_demo_appointment_seed
ON CONFLICT (queue_id) DO NOTHING;

INSERT INTO settlement (
    settlement_id, appointment_id, patient_id, settlement_type, amount, settlement_method,
    settlement_time, operator_id, status, refund_time, refund_reason, created_at
)
SELECT
    960000000000 + ROW_NUMBER() OVER (ORDER BY appointment_id) * 10 + 1 AS settlement_id,
    appointment_id,
    patient_id,
    'REGISTRATION',
    regist_money,
    CASE regist_method
        WHEN '现金' THEN 'CASH'
        WHEN '银行卡' THEN 'CARD'
        WHEN '医保卡' THEN 'MEDICAL'
        WHEN '微信' THEN 'WECHAT'
        ELSE 'ALIPAY'
    END,
    booked_at + interval '3 minutes',
    CASE WHEN MOD(appointment_id, 2) = 0 THEN 2001 ELSE 2002 END,
    CASE WHEN status = 'CANCELLED' THEN 'REFUNDED' ELSE 'PAID' END,
    CASE WHEN status = 'CANCELLED' THEN cancelled_at ELSE NULL END,
    CASE WHEN status = 'CANCELLED' THEN '患者行程调整，自动退号演示数据' ELSE NULL END,
    booked_at + interval '3 minutes'
FROM tmp_demo_appointment_seed
ON CONFLICT (settlement_id) DO NOTHING;

INSERT INTO settlement (
    settlement_id, appointment_id, patient_id, settlement_type, amount, settlement_method,
    settlement_time, operator_id, status, refund_time, refund_reason, created_at
)
SELECT
    960000000000 + ROW_NUMBER() OVER (ORDER BY appointment_id) * 10 + 2 AS settlement_id,
    appointment_id,
    patient_id,
    'REGISTRATION',
    -regist_money,
    'ALIPAY',
    cancelled_at,
    2002,
    'PAID',
    NULL,
    '退号退款',
    cancelled_at
FROM tmp_demo_appointment_seed
WHERE status = 'CANCELLED'
ON CONFLICT (settlement_id) DO NOTHING;

INSERT INTO settlement (
    settlement_id, appointment_id, patient_id, settlement_type, amount, settlement_method,
    settlement_time, operator_id, status, created_at
)
SELECT
    960000000000 + ROW_NUMBER() OVER (ORDER BY appointment_id) * 10 + 3 AS settlement_id,
    appointment_id,
    patient_id,
    'EXAMINATION',
    CASE
        WHEN dept_name IN ('神经内科', '急诊科', '神经外科') THEN 350.00
        WHEN dept_name IN ('骨科', '普外科', '外科') THEN 180.00
        ELSE 80.00
    END,
    CASE
        WHEN MOD(appointment_id, 4) = 0 THEN 'MEDICAL'
        WHEN MOD(appointment_id, 4) = 1 THEN 'WECHAT'
        WHEN MOD(appointment_id, 4) = 2 THEN 'ALIPAY'
        ELSE 'CARD'
    END,
    booked_at + interval '2 hours',
    2001,
    'PAID',
    booked_at + interval '2 hours'
FROM tmp_demo_appointment_seed
WHERE status IN ('FINISHED', 'DOCTORING')
  AND MOD(appointment_id, 3) = 0
ON CONFLICT (settlement_id) DO NOTHING;

INSERT INTO settlement (
    settlement_id, appointment_id, patient_id, settlement_type, amount, settlement_method,
    settlement_time, operator_id, status, created_at
)
SELECT
    960000000000 + ROW_NUMBER() OVER (ORDER BY appointment_id) * 10 + 4 AS settlement_id,
    appointment_id,
    patient_id,
    'DRUG',
    (38 + MOD(appointment_id, 6) * 12)::decimal(10,2),
    CASE
        WHEN MOD(appointment_id, 5) = 0 THEN 'CASH'
        WHEN MOD(appointment_id, 5) = 1 THEN 'WECHAT'
        WHEN MOD(appointment_id, 5) = 2 THEN 'ALIPAY'
        WHEN MOD(appointment_id, 5) = 3 THEN 'CARD'
        ELSE 'MEDICAL'
    END,
    booked_at + interval '4 hours',
    2003,
    'PAID',
    booked_at + interval '4 hours'
FROM tmp_demo_appointment_seed
WHERE status IN ('FINISHED', 'DOCTORING')
  AND MOD(appointment_id, 2) = 0
ON CONFLICT (settlement_id) DO NOTHING;
