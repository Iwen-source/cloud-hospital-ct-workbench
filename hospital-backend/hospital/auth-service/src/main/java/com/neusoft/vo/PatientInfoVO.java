package com.neusoft.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 患者信息VO - 用于前端展示
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PatientInfoVO implements Serializable {
    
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
     * 身份证号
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
     * 既往病史
     */
    private String pastHistory;

    /**
     * 家族病史
     */
    private String familyHistory;

    /**
     * 当前用药情况
     */
    private String currentMedication;

    /**
     * 慢性病情况
     */
    private String chronicDisease;
    
    /**
     * 出生日期
     */
    private String birthday;

    /**
     * 年龄
     */
    private Integer age;

    /**
     * 性别
     */
    private String gender;

    /**
     * 身高(cm)
     */
    private BigDecimal heightCm;

    /**
     * 体重(kg)
     */
    private BigDecimal weightKg;
    
    /**
     * 血型
     */
    private String bloodType;

    /**
     * 家庭住址
     */
    private String homeAddress;

    /**
     * 备注
     */
    private String remark;

    /**
     * 账户状态
     */
    private String status;
}
