package com.neusoft.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ExamOrderRequest {
    
    @NotNull(message = "病历ID不能为空")
    private Long recordId;
    
    @NotNull(message = "检查项目ID不能为空")
    private Long examItemId;
    
    private String examNotes;
    
    private String examPosition;
    
    private Long appointmentId;
}
