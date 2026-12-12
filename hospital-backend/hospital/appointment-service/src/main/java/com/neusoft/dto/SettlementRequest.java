package com.neusoft.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class SettlementRequest {
    
    @NotNull(message = "挂号记录ID不能为空")
    private Long appointmentId;
    
    @NotNull(message = "结算类型不能为空")
    @Pattern(regexp = "REGISTRATION|EXAMINATION|DRUG", message = "结算类型不合法")
    private String settlementType;
    
    @NotNull(message = "金额不能为空")
    @DecimalMin(value = "0.01", message = "金额必须大于0")
    private BigDecimal amount;
    
    @Pattern(regexp = "CASH|CARD|WECHAT|ALIPAY|MEDICAL", message = "支付方式不合法")
    private String settlementMethod;
    
    private Long operatorId;
}
