package com.bababoyi.ctrebuild.ai;

import java.util.List;

public enum AiConfigScope {
    CT_WORKBENCH(
        "ct",
        "CT 工作台",
        List.of(
            AiPurpose.DIAGNOSIS,
            AiPurpose.MEDICAL_RECORD,
            AiPurpose.REPORT,
            AiPurpose.CHAT
        )
    ),
    HOSPITAL_ADMIN(
        "hospital",
        "云医院",
        List.of(
            AiPurpose.TRIAGE,
            AiPurpose.SCHEDULING,
            AiPurpose.PRESCRIPTION,
            AiPurpose.HOSPITAL_MEDICAL_RECORD
        )
    );

    private final String key;
    private final String label;
    private final List<AiPurpose> purposes;

    AiConfigScope(String key, String label, List<AiPurpose> purposes) {
        this.key = key;
        this.label = label;
        this.purposes = purposes;
    }

    public String key() {
        return key;
    }

    public String label() {
        return label;
    }

    public List<AiPurpose> purposes() {
        return purposes;
    }

    public boolean supports(AiPurpose purpose) {
        return purposes.contains(purpose);
    }

    public static AiConfigScope fromKey(String value) {
        if (value == null || value.isBlank() || "ct".equalsIgnoreCase(value.trim())) {
            return CT_WORKBENCH;
        }
        if ("hospital".equalsIgnoreCase(value.trim()) || "admin".equalsIgnoreCase(value.trim())) {
            return HOSPITAL_ADMIN;
        }
        throw new IllegalArgumentException("未知 AI 配置作用域：" + value);
    }

    public static AiConfigScope forPurpose(AiPurpose purpose) {
        return purpose == AiPurpose.TRIAGE
            || purpose == AiPurpose.SCHEDULING
            || purpose == AiPurpose.PRESCRIPTION
            || purpose == AiPurpose.HOSPITAL_MEDICAL_RECORD
            ? HOSPITAL_ADMIN
            : CT_WORKBENCH;
    }
}
