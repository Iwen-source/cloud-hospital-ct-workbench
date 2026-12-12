package com.neusoft.vo;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 药品库存展示对象
 */
@Data
public class DrugStockVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 药品ID
     */
    private Long drugId;
    
    /**
     * 药品编码
     */
    private String drugCode;
    
    /**
     * 药品名称
     */
    private String drugName;
    
    /**
     * 药品类型
     */
    private String drugType;
    
    /**
     * 药剂类型
     */
    private String drugDosage;
    
    /**
     * 药品规格
     */
    private String specification;
    
    /**
     * 药品单位
     */
    private String unit;
    
    /**
     * 库存数量
     */
    private Long drugStock;
    
    /**
     * 药品单价（元）
     */
    private BigDecimal price;
    
    /**
     * 生产厂家
     */
    private String manufacturer;
    
    /**
     * 是否处方药
     */
    private Boolean isPrescription;

    /**
     * 是否抗菌药物
     */
    private Boolean isAntibiotic;

    /**
     * 是否启用
     */
    private Boolean enabled;

    /**
     * 通用名称
     */
    private String genericName;

    /**
     * 批准文号或演示编号
     */
    private String approvalNumber;

    /**
     * 适应证
     */
    private String indication;

    /**
     * 常规用法说明
     */
    private String usageInstructionDefault;

    /**
     * 禁忌证
     */
    private String contraindication;

    /**
     * 过敏风险
     */
    private String allergyRisk;

    /**
     * 注意事项
     */
    private String precautions;

    /**
     * 库存预警值
     */
    private Long stockWarningThreshold;
    
    /**
     * 库存总金额（元）
     */
    private BigDecimal totalValue;
    
    /**
     * 库存状态（充足/不足/紧缺）
     */
    private String stockStatus;
}
