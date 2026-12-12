package com.bababoyi.ctrebuild.ai;

public record MapBackedMedicalRecord(
    String caseId,
    String chiefComplaint,
    String presentIllness,
    String imagingFindings,
    String imagingImpression,
    String recommendation,
    String note,
    boolean aiGenerated
) {
}
