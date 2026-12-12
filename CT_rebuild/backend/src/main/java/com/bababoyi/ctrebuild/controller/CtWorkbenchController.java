package com.bababoyi.ctrebuild.controller;

import com.bababoyi.ctrebuild.ai.AiDtos;
import com.bababoyi.ctrebuild.ai.AiService;
import com.bababoyi.ctrebuild.auth.CurrentUserContextHolder;
import com.bababoyi.ctrebuild.medical.MedicalRecord;
import com.bababoyi.ctrebuild.medical.MedicalRecordService;
import com.bababoyi.ctrebuild.model.CaseDetail;
import com.bababoyi.ctrebuild.model.CaseSummary;
import com.bababoyi.ctrebuild.model.HospitalResult;
import com.bababoyi.ctrebuild.model.PageResponse;
import com.bababoyi.ctrebuild.service.Cq500CatalogService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping("/api/ct")
public class CtWorkbenchController {
    private static final String DISCLAIMER = "AI 分析仅供医生参考，不能作为最终诊断依据。";

    private final Cq500CatalogService catalogService;
    private final MedicalRecordService medicalRecordService;
    private final AiService aiService;
    private final Map<Long, Map<String, Object>> reports = new ConcurrentHashMap<>();
    private final AtomicLong reportId = new AtomicLong(1000);

    public CtWorkbenchController(
        Cq500CatalogService catalogService,
        MedicalRecordService medicalRecordService,
        AiService aiService
    ) {
        this.catalogService = catalogService;
        this.medicalRecordService = medicalRecordService;
        this.aiService = aiService;
    }

    @GetMapping("/studies")
    public HospitalResult<PageResponse<CaseSummary>> listStudies(
        @RequestParam(defaultValue = "") String keyword,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "30") int size
    ) {
        return HospitalResult.success(catalogService.listCases(keyword, page, size));
    }

    @GetMapping("/studies/{studyId}")
    public HospitalResult<CaseDetail> getStudy(@PathVariable String studyId) {
        return HospitalResult.success(resolveStudy(studyId));
    }

    @GetMapping("/studies/{studyId}/series")
    public HospitalResult<Map<String, Object>> listSeries(@PathVariable String studyId) {
        CaseDetail study = resolveStudy(studyId);
        return HospitalResult.success(Map.of(
            "studyId", study.id(),
            "series", study.sequences()
        ));
    }

    @GetMapping("/series/{seriesId}/images")
    public HospitalResult<Map<String, Object>> listImages(@PathVariable String seriesId) {
        return HospitalResult.success(Map.of(
            "seriesId", seriesId,
            "source", "filesystem",
            "message", "当前版本影像切片由 Python 影像服务按序列路径动态读取。"
        ));
    }

    @GetMapping("/images/{imageId}")
    public HospitalResult<Map<String, Object>> getImage(@PathVariable String imageId) {
        return HospitalResult.success(Map.of(
            "imageId", imageId,
            "source", "python-service",
            "message", "请通过 CT Python 服务的 /api/slice/* 接口获取影像像素。"
        ));
    }

    @PostMapping("/ai/analyze")
    public HospitalResult<AiDtos.AnalysisResponse> analyze(@RequestBody AiDtos.AiRequest request) {
        AiDtos.AnalysisResponse response = aiService.imagingAnalyze(request);
        return HospitalResult.success(new AiDtos.AnalysisResponse(
            response.contextKey(),
            response.patientId(),
            response.recordId(),
            response.studyId(),
            response.seriesId(),
            response.analysisMode(),
            response.imagesAnalyzed(),
            response.imageQuality(),
            response.riskLevel(),
            response.hasAbnormality(),
            response.riskReason(),
            response.summary(),
            response.findings(),
            response.keyEvidence(),
            response.limitations(),
            response.suggestions(),
            response.disclaimer() == null || response.disclaimer().isBlank() ? DISCLAIMER : response.disclaimer(),
            response.mock()
        ));
    }

    @PostMapping("/ai/chat")
    public HospitalResult<AiDtos.ChatResponse> chat(@RequestBody AiDtos.AiRequest request) {
        AiDtos.ChatResponse response = aiService.imagingChat(request);
        return HospitalResult.success(new AiDtos.ChatResponse(
            response.role(),
            response.content(),
            response.mock(),
            response.disclaimer() == null || response.disclaimer().isBlank() ? DISCLAIMER : response.disclaimer()
        ));
    }

    @GetMapping("/reports/{studyId}")
    public HospitalResult<Map<String, Object>> getReport(@PathVariable String studyId) {
        return HospitalResult.success(reports.values().stream()
            .filter(item -> studyId.equals(item.get("studyId")))
            .findFirst()
            .orElseGet(() -> emptyReport(studyId)));
    }

    @PostMapping("/reports")
    public HospitalResult<Map<String, Object>> createReport(@RequestBody Map<String, Object> request) {
        long id = reportId.incrementAndGet();
        Map<String, Object> report = normalizeReport(id, request);
        reports.put(id, report);
        return HospitalResult.success("创建成功", report);
    }

    @PutMapping("/reports/{id}")
    public HospitalResult<Map<String, Object>> updateReport(@PathVariable long id, @RequestBody Map<String, Object> request) {
        Map<String, Object> report = normalizeReport(id, request);
        reports.put(id, report);
        return HospitalResult.success("更新成功", report);
    }

    @GetMapping("/medical-records/{studyId}")
    public HospitalResult<MedicalRecord> getMedicalRecord(@PathVariable String studyId) {
        return HospitalResult.success(medicalRecordService.get(studyId));
    }

    @PostMapping("/medical-records")
    public HospitalResult<MedicalRecord> createMedicalRecord(@RequestBody MedicalRecord record) {
        return HospitalResult.success("创建成功", medicalRecordService.save(record.caseId(), record));
    }

    @PutMapping("/medical-records/{recordId}")
    public HospitalResult<MedicalRecord> updateMedicalRecord(@PathVariable String recordId, @RequestBody MedicalRecord record) {
        return HospitalResult.success("更新成功", medicalRecordService.save(recordId, record));
    }

    private CaseDetail resolveStudy(String studyId) {
        return catalogService.getCase(studyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "study not found: " + studyId));
    }

    private Map<String, Object> emptyReport(String studyId) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("reportId", null);
        report.put("studyId", studyId);
        report.put("status", "DRAFT");
        report.put("disclaimer", DISCLAIMER);
        return report;
    }

    private Map<String, Object> normalizeReport(long id, Map<String, Object> request) {
        Map<String, Object> report = new LinkedHashMap<>(request);
        report.put("reportId", id);
        report.putIfAbsent("status", "DRAFT");
        report.putIfAbsent("createdAt", Instant.now().toString());
        report.put("updatedAt", Instant.now().toString());
        report.putIfAbsent("doctorId", CurrentUserContextHolder.get().currentDoctorId());
        report.putIfAbsent("disclaimer", DISCLAIMER);
        return report;
    }
}
