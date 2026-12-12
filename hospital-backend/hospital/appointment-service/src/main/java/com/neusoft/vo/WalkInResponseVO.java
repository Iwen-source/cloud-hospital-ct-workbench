package com.neusoft.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 线下挂号响应VO - 用于前端展示
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WalkInResponseVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 挂号ID
     */
    private Long appointmentId;
    
    /**
     * 患者姓名
     */
    private String patientName;
    
    /**
     * 医生姓名
     */
    private String doctorName;
    
    /**
     * 科室名称
     */
    private String deptName;
    
    /**
     * 排队号
     */
    private Integer queueNo;
    
    /**
     * 排班日期
     */
    private String scheduleDate;
}
