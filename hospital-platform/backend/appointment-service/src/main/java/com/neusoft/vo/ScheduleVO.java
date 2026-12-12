package com.neusoft.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 排班信息VO - 用于前端展示（管理员查询排班列表）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 排班ID
     */
    private Long scheduleId;
    
    /**
     * 工作日期
     */
    private String workDate;
    
    /**
     * 时段代码：MORNING/AFTERNOON/EVENING
     */
    private String timeSlot;
    
    /**
     * 时段描述：上午/下午/晚上
     */
    private String timeSlotDesc;
    
    /**
     * 总号源数
     */
    private Integer totalQuota;
    
    /**
     * 剩余号源数
     */
    private Integer remainQuota;
    
    /**
     * 排班状态：ACTIVE/FULL/CANCELLED
     */
    private String status;
    
    /**
     * 医生ID
     */
    private Long doctorId;
    
    /**
     * 医生姓名
     */
    private String doctorName;
    
    /**
     * 医生职称
     */
    private String doctorTitle;
    
    /**
     * 科室ID
     */
    private Long deptId;
    
    /**
     * 科室名称
     */
    private String deptName;

    private String deptParentName;

    /**
     * 挂号级别ID
     */
    private Integer registLevelId;

    /**
     * 号别名称
     */
    private String registName;

    /**
     * 挂号费
     */
    private java.math.BigDecimal registFee;
}
