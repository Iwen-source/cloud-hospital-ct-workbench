package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("settlement")
public class Settlement implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    @TableId(type = IdType.ASSIGN_ID)
    private Long settlementId;
    
    private Long appointmentId;
    
    private Long patientId;
    
    private String settlementType;
    
    private BigDecimal amount;
    
    private String settlementMethod;
    
    private LocalDateTime settlementTime;
    
    private Long operatorId;
    
    private String status;
    
    private LocalDateTime refundTime;
    
    private String refundReason;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
