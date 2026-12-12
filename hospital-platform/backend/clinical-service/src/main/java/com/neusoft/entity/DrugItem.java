package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("drug_item")
public class DrugItem implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    @TableId(type = IdType.AUTO)
    private Long drugId;
    
    private String drugCode;
    
    private String drugName;
    
    private String drugType;
    
    private String drugDosage;
    
    private String specification;
    
    private String unit;
    
    private BigDecimal price;
    
    private Long drugStock;
    
    private String manufacturer;
    
    private Boolean isPrescription;

    private Boolean isAntibiotic;

    private Boolean enabled;

    private String genericName;

    private String approvalNumber;

    private String indication;

    private String usageInstructionDefault;

    private String contraindication;

    private String allergyRisk;

    private String precautions;

    private Long stockWarningThreshold;

    private String stockStatus;
    
    private LocalDate creationDate;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
