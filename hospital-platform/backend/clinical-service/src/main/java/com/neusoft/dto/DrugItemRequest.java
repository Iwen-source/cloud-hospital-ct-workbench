package com.neusoft.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class DrugItemRequest {
    
    private Long drugId;
    
    private String drugCode;
    
    @NotBlank(message = "药品名称不能为空")
    private String drugName;
    
    private String drugType;
    
    private String drugDosage;
    
    private String specification;
    
    private String unit;
    
    private Long drugStock;
    
    private BigDecimal price;
    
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
}
