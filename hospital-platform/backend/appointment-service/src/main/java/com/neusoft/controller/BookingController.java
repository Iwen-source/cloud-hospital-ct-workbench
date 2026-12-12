package com.neusoft.controller;

import com.neusoft.common.Result;
import com.neusoft.dto.AvailableScheduleQuery;
import com.neusoft.dto.BookingRequest;
import com.neusoft.dto.CancelRequest;
import com.neusoft.service.AppointmentService;
import com.neusoft.vo.AppointmentVO;
import com.neusoft.vo.BookingResponseVO;
import com.neusoft.vo.CancelAppointmentVO;
import com.neusoft.vo.WalkInResponseVO;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/appointment-service/booking")
public class BookingController {
    
    @Autowired
    private AppointmentService appointmentService;
    
    /**
     * 患者挂号
     */
    @PostMapping("/book")
    public Result<BookingResponseVO> bookAppointment(@Valid @RequestBody BookingRequest request) {
        BookingResponseVO data = appointmentService.bookAppointmentVO(request);
        return Result.success(data);
    }
    
    /**
     * 查询患者挂号记录
     */
    @GetMapping("/appointment")
    public Result<Map<String, Object>> listAppointments(@RequestParam("patientId") Long patientId) {
        List<AppointmentVO> appointments = appointmentService.listAppointmentsVO(patientId);
        
        Map<String, Object> result = new HashMap<>();
        result.put("content", appointments);
        result.put("total", appointments.size());
        result.put("page", 1);
        result.put("size", appointments.size());
        
        return Result.success(result);
    }
    
    /**
     * 查询可挂号的科室和医生（返回未来N天排班，含医生职称、科室信息）
     */
    @GetMapping("/list")
    public Result<Map<String, Object>> listAvailableSchedules(AvailableScheduleQuery query) {
        Map<String, Object> schedules = appointmentService.listAvailableSchedulesPage(query);
        return Result.success(schedules);
    }
    
    /**
     * 患者取消挂号
     */
    @PutMapping("/cancel")
    public Result<CancelAppointmentVO> cancelAppointment(@Valid @RequestBody CancelRequest request) {
        CancelAppointmentVO data = appointmentService.cancelAppointmentVO(request.getAppointmentId());
        return Result.success(data);
    }

    /**
     * 线下挂号（挂号收费员用）
     */
    @PostMapping("/walk-in")
    public Result<WalkInResponseVO> walkInBooking(@Valid @RequestBody BookingRequest request) {
        WalkInResponseVO data = appointmentService.walkInBookingVO(request);
        return Result.success(data);
    }
}
