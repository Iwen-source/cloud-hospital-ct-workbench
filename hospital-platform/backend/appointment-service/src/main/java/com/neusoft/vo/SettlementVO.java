package com.neusoft.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class SettlementVO {
    
    private Long settlementId;
    
    private Long appointmentId;
    
    private Long patientId;

    private String patientName;
    
    private String settlementType;
    
    private String settlementTypeName;

    private String feeItemName;
    
    private BigDecimal amount;
    
    private String settlementMethod;
    
    private String settlementMethodName;
    
    private LocalDateTime settlementTime;
    
    private Long operatorId;
    
    private String status;
    
    private LocalDateTime refundTime;
    
    private String refundReason;
    
    private LocalDateTime createdAt;
}
