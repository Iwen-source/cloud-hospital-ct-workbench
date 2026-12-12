package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("prescription")
public class Prescription implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    @TableId(type = IdType.ASSIGN_ID)
    private Long prescriptionId;
    
    private Long recordId;
    
    private Long drugId;
    
    private String drugName;
    
    private String dosage;
    
    private String frequency;
    
    private String usageInstruction;
    
    private Integer daysSupply;
    
    private Integer quantity;

    private String drugState;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime creationTime;

    private LocalDateTime dispensedAt;

    private Long dispensedBy;
}
