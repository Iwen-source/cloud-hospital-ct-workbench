package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户基础表实体类
 */
@Data
@TableName("users")
public class User implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 用户ID（雪花算法生成）
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long userId;
    
    /**
     * 手机号（登录账号）
     */
    private String phone;
    
    /**
     * 密码哈希（BCrypt加密）
     */
    private String passwordHash;
    
    /**
     * 用户类型：PATIENT/DOCTOR/ADMIN
     */
    private String userType;
    
    /**
     * 真实姓名
     */
    private String realName;
    
    /**
     * 身份证号（患者必填）
     */
    private String idCardNo;
    
    /**
     * 状态：ACTIVE/LOCKED
     */
    private String status;
    
    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    
    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
