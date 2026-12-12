package com.neusoft.vo;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 药品信息展示对象
 */
@Data
public class DrugInfoVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 药品ID
     */
    private Long drugId;
    
    /**
     * 药品名称
     */
    private String drugName;
    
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
}
