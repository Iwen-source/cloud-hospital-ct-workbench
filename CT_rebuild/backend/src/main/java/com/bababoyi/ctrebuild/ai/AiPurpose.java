package com.bababoyi.ctrebuild.ai;

import java.util.Locale;
import java.util.Set;

public enum AiPurpose {
    DIAGNOSIS("diagnosis", "AI诊疗"),
    MEDICAL_RECORD("record", "病历"),
    REPORT("report", "报告"),
    CHAT("chat", "问答"),
    TRIAGE("triage", "患者 AI 导诊", "patient_triage", "ai_guide"),
    SCHEDULING("schedule", "管理员 AI 智能排班", "scheduling", "ai_schedule"),
    PRESCRIPTION("prescription", "医生 AI 辅助开药", "ai_prescription"),
    HOSPITAL_MEDICAL_RECORD("hospital_record", "医生 AI 辅助写病历", "ai_medical_record", "medical_record_writer");

    private final String scope;
    private final String label;
    private final Set<String> aliases;

    AiPurpose(String scope, String label, String... aliases) {
        this.scope = scope;
        this.label = label;
        this.aliases = Set.of(aliases);
    }

    public String scope() {
        return scope;
    }

    public String label() {
        return label;
    }

    public static AiPurpose fromScope(String scope) {
        if (scope == null || scope.isBlank()) {
            throw new IllegalArgumentException("AI 用途不能为空。");
        }
        String normalized = scope.trim().toLowerCase(Locale.ROOT);
        for (AiPurpose purpose : values()) {
            if (purpose.scope.equals(normalized)
                || purpose.name().equalsIgnoreCase(normalized)
                || purpose.aliases.contains(normalized)) {
                return purpose;
            }
        }
        throw new IllegalArgumentException("未知 AI 用途：" + scope);
    }
}
