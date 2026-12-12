package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 患者扩展信息表实体类
 */
@Data
@TableName("patient_info")
public class PatientInfo implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 关联 users.user_id
     */
    @TableId(type = IdType.INPUT)
    private Long patientId;
    
    /**
     * 患者姓名
     */
    private String patientName;
    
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
    private LocalDate birthday;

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
}
