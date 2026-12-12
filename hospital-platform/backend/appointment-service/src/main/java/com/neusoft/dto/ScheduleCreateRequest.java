package com.neusoft.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ScheduleCreateRequest {

    @NotNull(message = "医生ID不能为空")
    private Long doctorId;

    @NotNull(message = "科室ID不能为空")
    private Long deptId;

    @NotBlank(message = "开始日期不能为空")
    private String startDate;

    @NotBlank(message = "结束日期不能为空")
    private String endDate;

    private String weekDays;

    @NotBlank(message = "时段不能为空")
    private String timeSlot;

    @NotNull(message = "总号源数不能为空")
    private Integer totalQuota;

    private Integer registLevelId;
}
