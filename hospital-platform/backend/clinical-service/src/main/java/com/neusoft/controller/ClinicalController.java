package com.neusoft.controller;

import com.neusoft.common.Result;
import com.neusoft.dto.*;
import com.neusoft.entity.ExamOrder;
import com.neusoft.dto.PrescriptionRequest;
import com.neusoft.entity.ExamOrder;
import com.neusoft.entity.MedicalRecord;
import com.neusoft.entity.Prescription;
import com.neusoft.service.AiDiagnosisService;
import com.neusoft.service.ClinicalAiService;
import com.neusoft.service.DiseaseService;
import com.neusoft.service.ExamOrderService;
import com.neusoft.service.MedicalRecordService;
import com.neusoft.service.PrescriptionService;
import com.neusoft.vo.*;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/clinical-service")
public class ClinicalController {
    
    @Autowired
    private MedicalRecordService medicalRecordService;
    
    @Autowired
    private PrescriptionService prescriptionService;
    
    @Autowired
    private ExamOrderService examOrderService;

    @Autowired
    private AiDiagnosisService aiDiagnosisService;

    @Autowired
    private DiseaseService diseaseService;

    @Autowired
    private ClinicalAiService clinicalAiService;
    
    /**
     * 创建电子病历
     */
    @PostMapping("/record/save")
    public Result<Map<String, Object>> createRecord(@Valid @RequestBody MedicalRecordRequest request) {
        Map<String, Object> data = medicalRecordService.createRecord(request);
        log.info("创建成功, data={}", data);
        return Result.success("创建成功", data);
    }
    
    /**
     * 更新电子病历
     */
    @PutMapping("/record/update")
    public Result<Map<String, Object>> updateRecord(@Valid @RequestBody MedicalRecordRequest request) {
        Map<String, Object> data = medicalRecordService.updateRecord(request);
        log.info("更新成功, data={}", data);
        return Result.success("更新成功", data);
    }
    
    /**
     * 查询患者病历列表
     */
    @GetMapping("/record/{patientId}")
    public Result<List<MedicalRecordVO>> listRecords(@PathVariable("patientId") Long patientId) {
        List<MedicalRecordVO> records = medicalRecordService.listByPatientIdVO(patientId);
        return Result.success(records);
    }
    
    /**
     * 根据挂号ID查询病历
     */
    @GetMapping("/record/appointment/{appointmentId}")
    public Result<MedicalRecordVO> getRecordByAppointmentId(@PathVariable("appointmentId") Long appointmentId) {
        MedicalRecordVO record = medicalRecordService.getByAppointmentIdVO(appointmentId);
        return Result.success(record);
    }
    
    /**
     * 添加药品处方
     */
    @PostMapping("/prescription/add")
    public Result<Map<String, Object>> addPrescription(@Valid @RequestBody PrescriptionRequest request) {
        Map<String, Object> data = prescriptionService.addPrescription(request);
        return Result.success(data);
    }
    
    /**
     * 查询处方列表
     */
    @GetMapping("/prescription/list/{recordId}")
    public Result<List<PrescriptionVO>> listPrescriptions(@PathVariable("recordId") Long recordId) {
        List<PrescriptionVO> prescriptions = prescriptionService.listByRecordIdVO(recordId);
        return Result.success(prescriptions);
    }
    
    /**
     * 开具检查申请
     */
    @PostMapping("/exam-order/add")
    public Result<Map<String, Object>> addExamOrder(@Valid @RequestBody ExamOrderRequest request) {
        Map<String, Object> data = examOrderService.addExamOrder(request);
        return Result.success("检查申请成功", data);
    }
    
    /**
     * 查询检查申请列表
     */
    @GetMapping("/exam-orders/{recordId}")
    public Result<PageResultVO<ExamOrderVO>> listExamOrders(@PathVariable("recordId") Long recordId) {
        List<ExamOrderVO> examOrders = examOrderService.listByRecordIdVO(recordId);
        PageResultVO<ExamOrderVO> result = new PageResultVO<>(examOrders, 1, examOrders.size(), (long) examOrders.size());
        return Result.success(result);
    }

    /**
     * 查询检查项目列表（供医生选择）
     */
    @GetMapping("/exam-items/list")
    public Result<List<ExamItemVO>> listExamItems() {
        List<ExamItemVO> items = examOrderService.listExamItems();
        return Result.success(items);
    }

    @GetMapping("/exam-items/list/by-type")
    public Result<List<ExamItemVO>> listExamItemsByType(@RequestParam("examType") String examType) {
        List<ExamItemVO> items = examOrderService.listExamItemsByType(examType);
        return Result.success(items);
    }

    @GetMapping("/exam-orders/pending")
    public Result<List<ExamOrderVO>> listPendingExamOrders(@RequestParam("doctorType") String doctorType) {
        return Result.success(examOrderService.listPendingByType(doctorType));
    }

    @GetMapping("/exam-orders/list")
    public Result<List<ExamOrderVO>> listExamOrders(
            @RequestParam("doctorType") String doctorType,
            @RequestParam(value = "status", required = false) String status) {
        return Result.success(examOrderService.listByDoctorType(doctorType, status));
    }

    @PutMapping("/exam-order/result")
    public Result<Map<String, Object>> enterExamResult(@Valid @RequestBody ExamOrderResultRequest request) {
        Map<String, Object> data = examOrderService.enterResult(request);
        return Result.success(data);
    }

    @PutMapping("/exam-order/status")
    public Result<Map<String, Object>> updateExamOrderStatus(@Valid @RequestBody ExamOrderStatusRequest request) {
        Map<String, Object> data = examOrderService.updateStatus(request);
        return Result.success(data);
    }

    @GetMapping("/prescription/pending-dispense")
    public Result<List<PrescriptionVO>> listPendingDispense() {
        return Result.success(prescriptionService.listPendingDispense());
    }

    @PutMapping("/prescription/dispense")
    public Result<Map<String, Object>> dispense(@Valid @RequestBody com.neusoft.dto.DispenseRequest request) {
        Map<String, Object> data = prescriptionService.dispense(request.getPrescriptionId(), request.getDispensedBy());
        return Result.success(data);
    }

    @GetMapping("/disease/list")
    public Result<List<com.neusoft.entity.Disease>> listDiseases() {
        return Result.success(diseaseService.listAll());
    }

    @GetMapping("/exam-orders/total/{recordId}")
    public Result<java.math.BigDecimal> getExamTotalFee(@PathVariable("recordId") Long recordId) {
        return Result.success(examOrderService.getTotalFeeByRecordId(recordId));
    }

    @GetMapping("/prescription/total/{recordId}")
    public Result<java.math.BigDecimal> getPrescriptionTotalFee(@PathVariable("recordId") Long recordId) {
        return Result.success(prescriptionService.getTotalFeeByRecordId(recordId));
    }
    
    /**
     * 获取AI诊断建议
     */
    @PostMapping("/ai/diagnosis-suggest")
    public Result<Map<String, Object>> getAiSuggestion(@Valid @RequestBody AiDiagnosisRequest request) {
        Map<String, Object> data = aiDiagnosisService.getDiagnosisSuggestion(request);
        return Result.success(data);
    }

    @PostMapping("/ai/triage/respond")
    public Result<Map<String, Object>> triage(@RequestBody Map<String, Object> request) {
        return Result.success(clinicalAiService.triage(request));
    }

    @GetMapping("/ai/triage/status")
    public Result<Map<String, Object>> triageStatus() {
        return Result.success(clinicalAiService.triageStatus());
    }

    @GetMapping("/ai/clinical-assist/{appointmentId}")
    public Result<Map<String, Object>> clinicalAssist(@PathVariable("appointmentId") Long appointmentId) {
        return Result.success(clinicalAiService.clinicalAssist(appointmentId));
    }

    @GetMapping("/records/{recordId}/imaging-context")
    public Result<Map<String, Object>> imagingContext(@PathVariable("recordId") Long recordId) {
        return Result.success(clinicalAiService.imagingContext(recordId));
    }

    @PostMapping("/ai/clinical-assist")
    public Result<Map<String, Object>> clinicalAssistWithContext(@RequestBody Map<String, Object> request) {
        return Result.success(clinicalAiService.clinicalAssist(request));
    }

    @PostMapping("/ai/prescription/generate")
    public Result<Map<String, Object>> generatePrescriptionAi(@RequestBody Map<String, Object> request) {
        return Result.success(clinicalAiService.prescriptionGenerate(request));
    }

    @PostMapping("/ai/prescription/check-stock")
    public Result<Map<String, Object>> checkPrescriptionStock(@RequestBody Map<String, Object> request) {
        return Result.success(clinicalAiService.prescriptionCheckStock(request));
    }

    @PostMapping("/ai/prescription/check-risk")
    public Result<Map<String, Object>> checkPrescriptionRisk(@RequestBody Map<String, Object> request) {
        return Result.success(clinicalAiService.prescriptionCheckRisk(request));
    }
}
