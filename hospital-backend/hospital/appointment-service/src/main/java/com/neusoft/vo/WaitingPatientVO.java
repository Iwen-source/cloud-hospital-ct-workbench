package com.neusoft.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 待诊患者VO - 用于前端展示（医生查看待诊列表）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WaitingPatientVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 挂号ID
     */
    private Long appointmentId;

    /**
     * 患者ID
     */
    private Long patientId;

    /**
     * 排班ID
     */
    private Long scheduleId;
    
    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 性别：男/女/未知
     */
    private String gender;

    /**
     * 出生日期 yyyy-MM-dd
     */
    private String birthday;

    /**
     * 动态年龄
     */
    private Integer age;
    
    /**
     * 就诊序号
     */
    private Integer visitNumber;
    
    /**
     * 状态：WAITING/CALLED
     */
    private String status;
    
    /**
     * 来源类型：ONLINE/WALK_IN
     */
    private String sourceType;

    private String workDate;
    
    /**
     * 叫号时间
     */
    private String callTime;
    
    /**
     * 挂号时间
     */
    private String bookedAt;
}
