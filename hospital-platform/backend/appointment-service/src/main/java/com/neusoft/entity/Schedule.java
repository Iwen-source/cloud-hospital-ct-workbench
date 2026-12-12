package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 医生排班表实体类
 */
@Data
@TableName("schedule")
public class Schedule implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    @TableId(type = IdType.ASSIGN_ID)
    private Long scheduleId;
    
    private Long doctorId;
    
    private Long deptId;
    
    private String doctorName;
    
    private String deptName;
    
    private LocalDate workDate;
    
    private String timeSlot;
    
    private Integer totalQuota;
    
    private Integer remainQuota;
    
    private String status;

    private Integer registLevelId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
