package com.neusoft.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BookingRequest {

    @NotNull(message = "排班ID不能为空")
    private Long scheduleId;

    private Long patientId;

    private String patientName;

    private String idCardNo;

    private Integer registLevelId;

    private Integer settleCategoryId;

    private String isBook;

    private String registMethod;
}
