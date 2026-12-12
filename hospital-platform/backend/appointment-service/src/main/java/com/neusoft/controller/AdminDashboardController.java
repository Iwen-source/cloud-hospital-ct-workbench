package com.neusoft.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.api.dto.DoctorDTO;
import com.neusoft.api.feign.AuthServiceFeignClient;
import com.neusoft.api.feign.ClinicalServiceFeignClient;
import com.neusoft.common.Result;
import com.neusoft.entity.Appointment;
import com.neusoft.entity.Schedule;
import com.neusoft.mapper.AppointmentMapper;
import com.neusoft.mapper.ScheduleMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/appointment-service/admin/dashboard")
public class AdminDashboardController {

    @Autowired
    private AuthServiceFeignClient authServiceFeignClient;

    @Autowired
    private ClinicalServiceFeignClient clinicalServiceFeignClient;

    @Autowired
    private ScheduleMapper scheduleMapper;

    @Autowired
    private AppointmentMapper appointmentMapper;

    @GetMapping("/stats")
    public Result<Map<String, Object>> getStats(@RequestParam(value = "date", required = false) String date) {
        LocalDate targetDate = parseDateOrToday(date);
        Map<String, Object> stats = new LinkedHashMap<>();

        stats.put("doctorCount", countDoctors());
        stats.put("todayScheduleCount", scheduleMapper.selectCount(
                new LambdaQueryWrapper<Schedule>().eq(Schedule::getWorkDate, targetDate)
        ));
        stats.put("drugCount", countDrugs());
        stats.put("todayAppointmentCount", appointmentMapper.selectCount(
                new LambdaQueryWrapper<Appointment>().eq(Appointment::getWorkDate, targetDate)
        ));

        return Result.success(stats);
    }

    private LocalDate parseDateOrToday(String date) {
        if (date == null || date.isBlank()) {
            return LocalDate.now();
        }
        try {
            return LocalDate.parse(date);
        } catch (DateTimeParseException ex) {
            return LocalDate.now();
        }
    }

    private Long countDoctors() {
        try {
            List<DoctorDTO> doctors = authServiceFeignClient.listDoctors();
            return doctors == null ? 0L : (long) doctors.size();
        } catch (Exception ex) {
            log.warn("统计医生总数失败", ex);
            return null;
        }
    }

    private Long countDrugs() {
        try {
            return clinicalServiceFeignClient.countDrugs();
        } catch (Exception ex) {
            log.warn("统计药品总数失败", ex);
            return null;
        }
    }
}
