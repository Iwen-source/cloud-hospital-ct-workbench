package com.neusoft.controller;

import com.neusoft.common.Result;
import com.neusoft.dto.RefundRequest;
import com.neusoft.dto.SettlementRequest;
import com.neusoft.service.SettlementService;
import com.neusoft.vo.SettlementVO;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/appointment-service/settlement")
public class SettlementController {
    
    @Autowired
    private SettlementService settlementService;
    
    /**
     * 收费
     */
    @PostMapping("/pay")
    public Result<Map<String, Object>> pay(@Valid @RequestBody SettlementRequest request) {
        Map<String, Object> data = settlementService.pay(request);
        return Result.success("收费成功", data);
    }
    
    /**
     * 退费
     */
    @PostMapping("/refund")
    public Result<Map<String, Object>> refund(@Valid @RequestBody RefundRequest request) {
        Map<String, Object> data = settlementService.refund(request);
        return Result.success("退费成功", data);
    }
    
    /**
     * 查询某次挂号的费用明细
     */
    @GetMapping("/record/{appointmentId}")
    public Result<List<SettlementVO>> listByAppointment(@PathVariable("appointmentId") Long appointmentId) {
        List<SettlementVO> data = settlementService.listByAppointmentId(appointmentId);
        return Result.success(data);
    }
    
    /**
     * 查询患者历史费用记录
     */
    @GetMapping("/patient/{patientId}")
    public Result<List<SettlementVO>> listByPatient(@PathVariable("patientId") Long patientId) {
        List<SettlementVO> data = settlementService.listByPatientId(patientId);
        return Result.success(data);
    }

    /**
     * 医生端/收费端费用聚合查询，支持患者姓名模糊查询、patientId和分页。
     */
    @GetMapping("/query")
    public Result<Map<String, Object>> querySettlements(
            @RequestParam(value = "patientName", required = false) String patientName,
            @RequestParam(value = "patientId", required = false) Long patientId,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "20") Integer size) {
        Map<String, Object> data = settlementService.queryFeeRecords(patientName, patientId, page, size);
        return Result.success(data);
    }
    
    /**
     * 待收费列表
     */
    @GetMapping("/pending")
    public Result<List<Map<String, Object>>> listPending() {
        List<Map<String, Object>> data = settlementService.listPendingSettlement();
        return Result.success(data);
    }

    /**
     * 查询所有已完成问诊患者的消费记录
     */
    @GetMapping("/completed")
    public Result<List<Map<String, Object>>> listCompleted() {
        List<Map<String, Object>> data = settlementService.listCompletedPatientSettlements();
        return Result.success(data);
    }
}
