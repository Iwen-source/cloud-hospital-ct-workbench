package com.neusoft.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 科室信息DTO - 用于服务间远程调用
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 科室ID
     */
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
