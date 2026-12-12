package com.neusoft.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 患者信息查询响应DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PatientQueryResponse implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 患者ID
     */
    private Long patientId;
    
    /**
     * 手机号
     */
    private String phone;
    
    /**
     * 真实姓名
     */
    private String realName;
    
    /**
     * 身份证号（脱敏）
     */
    private String idCardNo;
    
    /**
     * 紧急联系人电话
     */
    private String emergencyContact;
    
    /**
     * 过敏史
     */
    private String allergyHistory;
    
    /**
     * 出生日期
     */
    private String birthday;
    
    /**
     * 血型
     */
    private String bloodType;
    
    /**
     * 账户状态
     */
    private String status;
}
