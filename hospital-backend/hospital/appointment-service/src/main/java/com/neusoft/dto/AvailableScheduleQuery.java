package com.neusoft.dto;

import lombok.Data;

@Data
public class AvailableScheduleQuery {
    private Integer page = 1;
    private Integer size = 20;
    private Long departmentId;
    private Long doctorId;
    private String scheduleDate;
    private String sortBy = "date";
    private String sortOrder = "asc";
}
