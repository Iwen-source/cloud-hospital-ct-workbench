package com.neusoft.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 医生信息查询响应DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DoctorQueryResponse implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 医生ID
     */
    private Long doctorId;
    
    /**
     * 手机号
     */
    private String phone;
    
    /**
     * 真实姓名
     */
    private String realName;
    
    /**
     * 科室ID
     */
    private Long deptId;
    
    /**
     * 科室名称
     */
    private String deptName;
    
    /**
     * 职称
     */
    private String title;
    
    /**
     * 医生简介
     */
    private String intro;
    
    /**
     * 头像URL
     */
    private String avatarUrl;
    
    /**
     * 医师资格证号
     */
    private String certificateNo;
    
    /**
     * 账户状态
     */
    private String status;
}
