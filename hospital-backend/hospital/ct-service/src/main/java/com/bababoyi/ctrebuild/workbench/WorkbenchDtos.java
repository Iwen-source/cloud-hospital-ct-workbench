package com.bababoyi.ctrebuild.workbench;

import com.bababoyi.ctrebuild.ai.AiDtos;

import java.util.Map;

public final class WorkbenchDtos {
    private WorkbenchDtos() {
    }

    public record RecordSearchQuery(Long recordId, Long appointmentId, Long patientId, String patientName, Long doctorId, Long studyId, Long examOrderId, String keyword, String status, int page, int size) {
    }

    public record PatientSearchQuery(String keyword, Long patientId, String bodyPart, String modality, String sourceType, String dateFrom, String dateTo, int page, int size) {
    }

    public record ReportSaveRequest(String chiefComplaint, String presentIllness, String pastHistory, String diagnosis, String aiSuggestion, String status, Long studyId, Long examOrderId, String findings, String impression, String maskSummary, String reportUrl) {
    }

    public record WorkbenchChatRequest(Long recordId, Long studyId, Long sessionId, String model, String message, Map<String, Object> pageContext, Map<String, Object> currentRecord) {
        public AiDtos.AiRequest toAiRequest() {
            return new AiDtos.AiRequest(
                recordId == null ? "" : String.valueOf(recordId),
                pageContext == null ? "" : String.valueOf(pageContext.getOrDefault("contextKey", "")),
                recordId,
                studyId,
                sessionId,
                model,
                message,
                message == null || message.isBlank() ? null : java.util.List.of(new AiDtos.ChatMessage("user", message)),
                null,
                pageContext,
                currentRecord
            );
        }
    }
}
