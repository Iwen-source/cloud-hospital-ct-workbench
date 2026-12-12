package com.bababoyi.ctrebuild.ai;

import java.util.List;
import java.util.Map;

public final class AiDtos {
    private AiDtos() {
    }

    public record ChatMessage(String role, String content) {
    }

    public record AiRequest(
        String caseId,
        String contextKey,
        Long recordId,
        Long studyId,
        Long sessionId,
        String model,
        String message,
        List<ChatMessage> messages,
        List<VisionImage> visionImages,
        Map<String, Object> pageContext,
        Map<String, Object> currentRecord
    ) {
    }

    public record VisionImage(
        String view,
        Integer sliceIndex,
        Integer sliceCount,
        String role,
        Integer windowWidth,
        Integer windowLevel,
        String windowPreset,
        String mimeType,
        String dataUrl,
        Boolean overlay,
        String note
    ) {
    }

    public record ModelOption(String id, String name) {
    }

    public record ModelListResponse(boolean success, List<ModelOption> models, String defaultModel, String message) {
    }

    public record AiConfigStatus(
        String provider,
        boolean enabled,
        String model,
        boolean apiKeyConfigured,
        String source,
        String baseUrl,
        Map<String, AiPurposeStatus> purposes,
        List<String> warnings
    ) {
    }

    public record AiPurposeStatus(
        String purpose,
        String label,
        boolean enabled,
        String provider,
        String model,
        String source,
        String baseUrl,
        String message
    ) {
    }

    public record ChatResponse(String role, String content, boolean mock, String disclaimer) {
    }

    public record Finding(String name, String basis, String confidence) {
    }

    public record AnalysisResponse(
        String contextKey,
        Long patientId,
        Long recordId,
        Long studyId,
        String seriesId,
        String analysisMode,
        List<Map<String, Object>> imagesAnalyzed,
        String imageQuality,
        String riskLevel,
        boolean hasAbnormality,
        String riskReason,
        String summary,
        List<Finding> findings,
        List<String> keyEvidence,
        List<String> limitations,
        List<String> suggestions,
        String disclaimer,
        boolean mock
    ) {
    }
}
