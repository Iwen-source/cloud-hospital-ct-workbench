package com.neusoft.vo;

import lombok.Data;
import java.io.Serializable;

/**
 * AI诊断建议展示对象
 */
@Data
public class AiDiagnosisVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 可能的诊断结果
     */
    private String possibleDiagnosis;
    
    /**
     * 置信度（0-1）
     */
    private Double confidence;
    
    /**
     * 建议的检查项目
     */
    private String suggestedExams;
    
    /**
     * 建议的用药方案
     */
    private String suggestedMedications;
    
    /**
     * 注意事项
     */
    private String precautions;
    
    /**
     * 严重程度评估
     */
    private String severityLevel;
    
    /**
     * 建议就诊科室
     */
    private String recommendedDepartment;
    
    /**
     * AI分析原始数据（JSON格式）
     */
    private String rawData;
}
