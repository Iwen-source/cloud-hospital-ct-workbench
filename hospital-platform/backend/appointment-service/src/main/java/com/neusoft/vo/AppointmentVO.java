package com.neusoft.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 挂号记录VO - 用于前端展示（患者查询挂号记录）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AppointmentVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 挂号ID
     */
    private Long appointmentId;
    
    /**
     * 挂号单号
     */
    private String appointmentNo;
    
    /**
     * 医生姓名
     */
    private String doctorName;
    
    /**
     * 科室名称
     */
    private String deptName;
    
    /**
     * 工作日期
     */
    private String workDate;
    
    /**
     * 时段代码
     */
    private String timeSlot;
    
    /**
     * 时段描述
     */
    private String timeSlotDesc;
    
    /**
     * 挂号状态：WAITING/CALLED/FINISHED/CANCELLED
     */
    private String status;
    
    /**
     * 就诊序号
     */
    private Integer visitNumber;
    
    /**
     * 挂号时间
     */
    private String bookedAt;
    
    /**
     * 取消时间
     */
    private String cancelledAt;
    
    /**
     * 来源类型：ONLINE/WALK_IN
     */
    private String sourceType;

    /**
     * 病历号
     */
    private String caseNumber;

    /**
     * 号别名称
     */
    private String registLevelName;

    /**
     * 结算类别名称
     */
    private String settleCategoryName;

    /**
     * 收费方式
     */
    private String registMethod;

    /**
     * 挂号金额
     */
    private java.math.BigDecimal registMoney;
}
