package com.neusoft.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CallRequest {
    
    @NotNull(message = "排班ID不能为空")
    private Long scheduleId;
    
    @NotNull(message = "挂号ID不能为空")
    private Long appointmentId;
}
