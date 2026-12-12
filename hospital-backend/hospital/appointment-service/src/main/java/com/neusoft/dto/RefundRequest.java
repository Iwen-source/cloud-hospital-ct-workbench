package com.neusoft.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RefundRequest {
    
    @NotNull(message = "结算记录ID不能为空")
    private Long settlementId;
    
    private String refundReason;
    
    private Long operatorId;
}
