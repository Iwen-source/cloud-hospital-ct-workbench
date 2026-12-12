package com.neusoft.vo;

import lombok.Data;
import java.io.Serializable;

/**
 * 处方展示对象
 */
@Data
public class PrescriptionVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 处方ID
     */
    private Long prescriptionId;
    
    /**
     * 病历ID
     */
    private Long recordId;
    
    /**
     * 药品ID
     */
    private Long drugId;
    
    /**
     * 药品名称
     */
    private String drugName;
    
    /**
     * 剂量
     */
    private String dosage;
    
    /**
     * 用药频率
     */
    private String frequency;
    
    /**
     * 使用说明
     */
    private String usageInstruction;
    
    /**
     * 用药天数
     */
    private Integer daysSupply;
    
    /**
     * 数量
     */
    private Integer quantity;
    
    /**
     * 药品单价（元）
     */
    private java.math.BigDecimal price;
    
    /**
     * 药品规格
     */
    private String specification;
    
    /**
     * 药品单位
     */
    private String unit;
    
    /**
     * 小计金额（元）
     */
    private java.math.BigDecimal totalAmount;

    /**
     * 发药状态
     */
    private String drugState;

    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 医生姓名
     */
    private String doctorName;
}
