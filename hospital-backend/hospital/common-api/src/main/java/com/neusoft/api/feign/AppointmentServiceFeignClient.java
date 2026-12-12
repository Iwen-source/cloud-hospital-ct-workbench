package com.neusoft.api.feign;

import com.neusoft.api.dto.AppointmentDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "appointment-service", path = "/appointment-service/internal")
public interface AppointmentServiceFeignClient {

    @GetMapping("/appointment/{appointmentId}")
    AppointmentDTO getAppointmentById(@PathVariable("appointmentId") Long appointmentId);
}
