package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 挂号记录表实体类
 */
@Data
@TableName("appointment")
public class Appointment implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    @TableId(type = IdType.ASSIGN_ID)
    private Long appointmentId;
    
    private Long patientId;
    
    private String patientName;
    
    private Long scheduleId;
    
    private String doctorName;
    
    private String deptName;
    
    private String appointmentNo;
    
    private Integer visitNumber;
    
    private String status;
    
    private String sourceType;

    private LocalDate workDate;

    private String caseNumber;

    private Integer registLevelId;

    private Integer settleCategoryId;

    private String isBook;

    private String registMethod;

    private BigDecimal registMoney;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime bookedAt;
    
    private LocalDateTime cancelledAt;
}
