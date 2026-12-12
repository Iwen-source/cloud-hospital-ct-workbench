package com.neusoft.vo;

import lombok.Data;
import java.io.Serializable;
import java.util.List;

/**
 * 病历详情展示对象（包含处方和检查申请）
 */
@Data
public class MedicalRecordDetailVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 病历基本信息
     */
    private MedicalRecordVO medicalRecord;
    
    /**
     * 处方列表
     */
    private List<PrescriptionVO> prescriptions;
    
    /**
     * 检查申请列表
     */
    private List<ExamOrderVO> examOrders;
    
    /**
     * 处方总金额（元）
     */
    private java.math.BigDecimal totalPrescriptionAmount;
    
    /**
     * 检查总费用（元）
     */
    private java.math.BigDecimal totalExamAmount;
    
    /**
     * 就诊总费用（元）
     */
    private java.math.BigDecimal totalVisitAmount;
}
