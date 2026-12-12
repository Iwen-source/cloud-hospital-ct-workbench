-- 结算记录表（分步收费）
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

-- 索引
CREATE INDEX idx_settlement_appointment ON settlement(appointment_id);
CREATE INDEX idx_settlement_patient ON settlement(patient_id);
CREATE INDEX idx_settlement_status ON settlement(status);
