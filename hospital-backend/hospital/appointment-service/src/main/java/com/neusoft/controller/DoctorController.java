package com.neusoft.controller;

import com.neusoft.common.Result;
import com.neusoft.dto.CallRequest;
import com.neusoft.service.AppointmentService;
import com.neusoft.service.WaitingQueueService;
import com.neusoft.vo.CallPatientVO;
import com.neusoft.vo.FinishVisitVO;
import com.neusoft.vo.WaitingPatientVO;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/appointment-service")
public class DoctorController {
    
    @Autowired
    private WaitingQueueService waitingQueueService;
    
    @Autowired
    private AppointmentService appointmentService;
    
    /**
     * 医生叫号
     */
    @PutMapping("/status/call")
    public Result<CallPatientVO> callPatient(@Valid @RequestBody CallRequest request) {
        CallPatientVO data = waitingQueueService.callPatientVO(request.getScheduleId(), request.getAppointmentId());
        return Result.success(data);
    }
    
    /**
     * 完成问诊
     */
    @PutMapping("/status/finish")
    public Result<FinishVisitVO> finishConsultation(@RequestParam("appointmentId") Long appointmentId) {
        FinishVisitVO data = waitingQueueService.finishConsultationVO(appointmentId);
        return Result.success("问诊结束", data);
    }
    
    /**
     * 查看待诊列表
     */
    @GetMapping("/doctor/list")
    public Result<List<WaitingPatientVO>> listWaitingPatients(@RequestParam("doctorId") Long doctorId) {
        List<WaitingPatientVO> data = appointmentService.listWaitingPatientsVO(doctorId);
        return Result.success(data);
    }

    /**
     * 查看所有患者记录（所有状态）
     */
    @GetMapping("/doctor/list/all")
    public Result<List<Map<String, Object>>> listAllPatients(@RequestParam("doctorId") Long doctorId) {
        List<Map<String, Object>> data = appointmentService.listAllPatients(doctorId);
        return Result.success(data);
    }
    
//    /**
//     * 医生线下挂号
//     */
//    @PostMapping("/walk-in")
//    public Result<Map<String, Object>> walkInBooking(@Valid @RequestBody CallRequest request) {
//        // TODO: 需要转换为BookingRequest
//        throw new RuntimeException("该接口暂未实现");
//    }
}
