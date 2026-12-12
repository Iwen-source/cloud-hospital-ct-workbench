package com.neusoft.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class PrescriptionRequest {
    
    @NotNull(message = "病历ID不能为空")
    private Long recordId;
    
    @NotNull(message = "药品ID不能为空")
    private Long drugId;
    
    private String dosage;
    
    private String frequency;
    
    private String usageInstruction;
    
    private Integer daysSupply;
    
    private Integer quantity;
}
