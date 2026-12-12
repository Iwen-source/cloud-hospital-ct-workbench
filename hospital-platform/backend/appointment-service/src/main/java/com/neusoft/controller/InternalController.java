package com.neusoft.controller;

import com.neusoft.api.dto.AppointmentDTO;
import com.neusoft.entity.Appointment;
import com.neusoft.mapper.AppointmentMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/appointment-service/internal")
public class InternalController {

    @Autowired
    private AppointmentMapper appointmentMapper;

    @GetMapping("/appointment/{appointmentId}")
    public AppointmentDTO getAppointmentById(@PathVariable("appointmentId") Long appointmentId) {
        Appointment appointment = appointmentMapper.selectById(appointmentId);
        if (appointment == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "挂号记录不存在");
        }

        AppointmentDTO dto = new AppointmentDTO();
        dto.setAppointmentId(appointment.getAppointmentId());
        dto.setPatientId(appointment.getPatientId());
        dto.setPatientName(appointment.getPatientName());
        dto.setScheduleId(appointment.getScheduleId());
        dto.setDoctorName(appointment.getDoctorName());
        dto.setDeptName(appointment.getDeptName());
        dto.setStatus(appointment.getStatus());
        return dto;
    }
}
