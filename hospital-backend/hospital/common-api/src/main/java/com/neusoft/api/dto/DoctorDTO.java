package com.neusoft.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 医生信息DTO - 用于服务间远程调用
 * 仅包含预约服务需要的核心字段
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DoctorDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 医生ID
     */
    private Long doctorId;

    /**
     * 医生姓名
     */
    private String doctorName;

    /**
     * 职称（主任医师/副主任医师/主治医师/住院医师）
     */
    private String title;

    /**
     * 所属科室ID
     */
    private Long deptId;

    /**
     * 所属科室名称
     */
    private String deptName;

    /**
     * 医生类型（OUTPATIENT/IMAGING/TREATMENT/PHARMACY）
     */
    private String doctorType;
}
