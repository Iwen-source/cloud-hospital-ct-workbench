package com.bababoyi.ctrebuild.workbench;

import com.bababoyi.ctrebuild.ai.AiDtos;
import com.bababoyi.ctrebuild.ai.AiService;
import com.bababoyi.ctrebuild.model.ApiResponse;
import com.bababoyi.ctrebuild.model.PageResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/workbench")
public class WorkbenchController {
    private final WorkbenchService workbenchService;
    private final AiService aiService;

    public WorkbenchController(WorkbenchService workbenchService, AiService aiService) {
        this.workbenchService = workbenchService;
        this.aiService = aiService;
    }

    @GetMapping("/records/search")
    public ApiResponse<PageResponse<Map<String, Object>>> searchRecords(
        @RequestParam(required = false) Long recordId,
        @RequestParam(required = false) Long appointmentId,
        @RequestParam(required = false) Long patientId,
        @RequestParam(required = false) String patientName,
        @RequestParam(required = false) Long doctorId,
        @RequestParam(required = false) Long studyId,
        @RequestParam(required = false) Long examOrderId,
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(workbenchService.searchRecords(new WorkbenchDtos.RecordSearchQuery(
            recordId, appointmentId, patientId, patientName, doctorId, studyId, examOrderId, keyword, status, page, size
        )));
    }

    @GetMapping("/records/{recordId}")
    public ApiResponse<Map<String, Object>> recordContext(@PathVariable long recordId) {
        return ApiResponse.ok(workbenchService.recordContext(recordId));
    }

    @GetMapping("/patients/{patientId}/imaging")
    public ApiResponse<Map<String, Object>> latestPatientImaging(@PathVariable long patientId) {
        return ApiResponse.ok(workbenchService.latestPatientImaging(patientId));
    }

    @GetMapping("/imaging-availability")
    public ApiResponse<Map<String, Object>> imagingAvailability(
        @RequestParam long patientId,
        @RequestParam(required = false) Long appointmentId,
        @RequestParam(required = false) Long recordId
    ) {
        return ApiResponse.ok(workbenchService.imagingAvailability(patientId, appointmentId, recordId));
    }

    @GetMapping("/entry-context")
    public ApiResponse<Map<String, Object>> entryContext(
        @RequestParam long patientId,
        @RequestParam(required = false) Long appointmentId,
        @RequestParam(required = false) Long recordId,
        @RequestParam(required = false) Long examOrderId,
        @RequestParam(required = false) Long studyId,
        @RequestParam(required = false) String seriesId,
        @RequestParam(required = false) String caseId
    ) {
        return ApiResponse.ok(workbenchService.entryContext(patientId, appointmentId, recordId, examOrderId, studyId, seriesId, caseId));
    }

    @GetMapping("/patients")
    public ApiResponse<PageResponse<Map<String, Object>>> searchPatients(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) Long patientId,
        @RequestParam(required = false) String bodyPart,
        @RequestParam(required = false) String modality,
        @RequestParam(required = false) String sourceType,
        @RequestParam(required = false) String dateFrom,
        @RequestParam(required = false) String dateTo,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(workbenchService.searchPatients(new WorkbenchDtos.PatientSearchQuery(
            keyword, patientId, bodyPart, modality, sourceType, dateFrom, dateTo, page, size
        )));
    }

    @GetMapping("/patients/{patientId}")
    public ApiResponse<Map<String, Object>> patientDetail(@PathVariable long patientId) {
        return ApiResponse.ok(workbenchService.patientDetail(patientId));
    }

    @GetMapping("/patients/{patientId}/records")
    public ApiResponse<List<Map<String, Object>>> patientRecords(@PathVariable long patientId) {
        return ApiResponse.ok(workbenchService.patientRecords(patientId));
    }

    @GetMapping("/patients/{patientId}/imaging-studies")
    public ApiResponse<List<Map<String, Object>>> patientImagingStudies(@PathVariable long patientId) {
        return ApiResponse.ok(workbenchService.patientImagingStudies(patientId, true));
    }

    @GetMapping("/imaging-studies/{studyId}/series")
    public ApiResponse<List<Map<String, Object>>> imagingStudySeries(@PathVariable long studyId) {
        return ApiResponse.ok(workbenchService.studySeries(studyId));
    }

    @PostMapping("/records/{recordId}/report")
    public ApiResponse<Map<String, Object>> createReport(@PathVariable long recordId, @RequestBody WorkbenchDtos.ReportSaveRequest request) {
        return ApiResponse.ok(workbenchService.saveReport(recordId, request));
    }

    @PutMapping("/records/{recordId}/report")
    public ApiResponse<Map<String, Object>> updateReport(@PathVariable long recordId, @RequestBody WorkbenchDtos.ReportSaveRequest request) {
        return ApiResponse.ok(workbenchService.saveReport(recordId, request));
    }

    @PostMapping("/ai/chat")
    public ApiResponse<Map<String, Object>> chat(@RequestBody WorkbenchDtos.WorkbenchChatRequest request) {
        long sessionId = workbenchService.ensureSession(request.recordId(), request.studyId(), request.sessionId());
        AiDtos.ChatResponse response = aiService.chat(request.toAiRequest());
        return ApiResponse.ok(workbenchService.saveAiExchange(sessionId, request, response));
    }
}
