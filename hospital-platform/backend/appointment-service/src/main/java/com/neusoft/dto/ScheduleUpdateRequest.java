package com.neusoft.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ScheduleUpdateRequest {
    
    private Long doctorId;
    
    private Long deptId;
    
    private String workDate;
    
    private String timeSlot;
    
    private String status;
    
    private Integer totalQuota;
}
