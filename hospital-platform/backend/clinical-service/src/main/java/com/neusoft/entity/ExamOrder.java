package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("exam_order")
public class ExamOrder implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    @TableId(type = IdType.ASSIGN_ID)
    private Long examOrderId;
    
    private Long recordId;
    
    private Long appointmentId;
    
    private Long examItemId;
    
    private String itemName;
    
    private String examPosition;
    
    private String examNotes;
    
    private Long requestEmployeeId;
    
    private Long resultEmployeeId;
    
    private String status;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime orderedAt;
    
    private LocalDateTime resultTime;
    
    private String resultSummary;
    
    private String remark;
}
