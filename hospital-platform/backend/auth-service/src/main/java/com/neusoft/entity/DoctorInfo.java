package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;

/**
 * 医生扩展信息表实体类
 */
@Data
@TableName("doctor_info")
public class DoctorInfo implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 关联 users.user_id
     */
    @TableId(type = IdType.INPUT)
    private Long doctorId;
    
    /**
     * 医生姓名
     */
    private String doctorName;
    
    /**
     * 所属科室ID，关联 department 表
     */
    private Long deptId;
    
    /**
     * 所属科室名称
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
     * 医生类型
     */
    private String doctorType;
}
