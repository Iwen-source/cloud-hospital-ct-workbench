package com.neusoft.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CancelRequest {
    
    @NotNull(message = "挂号ID不能为空")
    private Long appointmentId;
}
