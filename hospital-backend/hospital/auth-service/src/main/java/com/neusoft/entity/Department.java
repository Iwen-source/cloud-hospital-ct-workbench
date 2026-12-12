package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;

/**
 * 科室表实体类
 */
@Data
@TableName("department")
public class Department implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 科室ID
     */
    @TableId(type = IdType.AUTO)
    private Long deptId;
    
    /**
     * 科室名称
     */
    private String deptName;
    
    /**
     * 科室简介
     */
    private String description;
}
