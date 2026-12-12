package com.neusoft.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AppointmentDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long appointmentId;

    private Long patientId;

    private String patientName;

    private Long scheduleId;

    private String doctorName;

    private String deptName;

    private String status;
}
