package com.neusoft.vo;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 检查申请展示对象
 */
@Data
public class ExamOrderVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 检查申请ID
     */
    private Long examOrderId;
    
    /**
     * 病历ID
     */
    private Long recordId;
    
    /**
     * 挂号ID
     */
    private Long appointmentId;
    
    /**
     * 检查项目ID
     */
    private Long examItemId;
    
    /**
     * 检查项目名称
     */
    private String itemName;
    
    /**
     * 检查部位
     */
    private String bodyPart;
    
    /**
     * 检查部位（详细）
     */
    private String examPosition;
    
    /**
     * 检查注意事项
     */
    private String examNotes;
    
    /**
     * 检查状态
     */
    private String status;
    
    /**
     * 申请时间
     */
    private LocalDateTime orderedAt;
    
    /**
     * 结果出具时间
     */
    private LocalDateTime resultTime;
    
    /**
     * 检查结果摘要
     */
    private String resultSummary;
    
    /**
     * 检查价格（元）
     */
    private java.math.BigDecimal price;

    /**
     * 检查前准备
     */
    private String preparation;

    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 开立医生姓名
     */
    private String requestDoctorName;

    /**
     * 医技类型
     */
    private String examType;

    /**
     * 备注
     */
    private String remark;
}
