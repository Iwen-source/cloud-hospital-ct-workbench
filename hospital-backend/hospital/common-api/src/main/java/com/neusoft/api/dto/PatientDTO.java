package com.neusoft.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 患者信息DTO - 用于服务间远程调用
 * 仅包含预约服务需要的核心字段
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PatientDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 患者ID
     */
    private Long patientId;

    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 手机号
     */
    private String phone;

    /**
     * 身份证号
     */
    private String idCardNo;

    /**
     * 标准化性别：男/女/未知
     */
    private String gender;

    /**
     * 出生日期，ISO yyyy-MM-dd
     */
    private String birthday;

    /**
     * 根据出生日期动态计算的年龄
     */
    private Integer age;
}
