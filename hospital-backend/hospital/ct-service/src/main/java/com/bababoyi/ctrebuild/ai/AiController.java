package com.bababoyi.ctrebuild.ai;

import com.bababoyi.ctrebuild.model.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/api/ai")
public class AiController {
    private final AiService aiService;

    public AiController(AiService aiService) {
        this.aiService = aiService;
    }

    @GetMapping("/config/status")
    public ApiResponse<AiDtos.AiConfigStatus> status(@RequestParam(defaultValue = "ct") String scope) {
        return ApiResponse.ok(aiService.status(AiConfigScope.fromKey(scope)));
    }

    @GetMapping("/models")
    public AiDtos.ModelListResponse models() {
        return aiService.models();
    }

    @PostMapping("/chat")
    public ApiResponse<AiDtos.ChatResponse> chat(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.chat(request));
    }

    @PostMapping("/analyze-case")
    public ApiResponse<AiDtos.AnalysisResponse> analyzeCase(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.imagingAnalyze(request));
    }

    @PostMapping("/medical-record-draft")
    public ApiResponse<MapBackedMedicalRecord> medicalRecordDraft(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.recordDraft(request));
    }

    @PostMapping("/imaging/analyze")
    public ApiResponse<AiDtos.AnalysisResponse> imagingAnalyze(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.imagingAnalyze(request));
    }

    @PostMapping("/imaging/chat")
    public ApiResponse<AiDtos.ChatResponse> imagingChat(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.imagingChat(request));
    }

    @PostMapping("/imaging/review-suggestion")
    public ApiResponse<AiDtos.ChatResponse> imagingReviewSuggestion(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.imagingReviewSuggestion(request));
    }

    @PostMapping("/imaging/explain-evidence")
    public ApiResponse<AiDtos.ChatResponse> imagingExplainEvidence(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.imagingExplainEvidence(request));
    }

    @PostMapping("/diagnosis/analyze")
    public ApiResponse<AiDtos.AnalysisResponse> diagnosisAnalyze(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.imagingAnalyze(request));
    }

    @PostMapping("/diagnosis/chat")
    public ApiResponse<AiDtos.ChatResponse> diagnosisChat(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.imagingChat(request));
    }

    @PostMapping("/diagnosis/explain")
    public ApiResponse<AiDtos.ChatResponse> diagnosisExplain(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.imagingExplainEvidence(request));
    }

    @PostMapping("/diagnosis/review-suggestion")
    public ApiResponse<AiDtos.ChatResponse> diagnosisReviewSuggestion(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.imagingReviewSuggestion(request));
    }

    @PostMapping("/record/draft")
    public ApiResponse<MapBackedMedicalRecord> recordDraft(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.recordDraft(request));
    }

    @PostMapping("/record/complete")
    public ApiResponse<AiDtos.ChatResponse> recordComplete(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.recordWritingReply(request, "请根据医生现有内容和当前病例上下文，补全病历文本。"));
    }

    @PostMapping("/record/polish")
    public ApiResponse<AiDtos.ChatResponse> recordPolish(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.recordWritingReply(request, "请将医生现有病历内容优化为规范、克制、可审核的医学表达。"));
    }

    @PostMapping("/record/template-suggest")
    public ApiResponse<AiDtos.ChatResponse> recordTemplateSuggest(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.recordWritingReply(request, "请根据当前病例上下文推荐适合插入的病历模板。"));
    }

    @PostMapping("/record/history-summary")
    public ApiResponse<AiDtos.ChatResponse> recordHistorySummary(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.recordWritingReply(request, "请总结已有历史病历信息；如果上下文未提供历史病历，请说明暂无数据。"));
    }

    @PostMapping("/report/draft")
    public ApiResponse<AiDtos.ChatResponse> reportDraft(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.reportReply(request, "请根据当前 CT 页面数据、结构化标注和预测概率生成影像报告草稿，包含检查方式、影像所见、影像诊断和建议。"));
    }

    @PostMapping("/report/polish")
    public ApiResponse<AiDtos.ChatResponse> reportPolish(@RequestBody AiDtos.AiRequest request) {
        return ApiResponse.ok(aiService.reportReply(request, "请将当前报告草稿优化为规范、克制、可审核的影像报告表达。"));
    }
}
