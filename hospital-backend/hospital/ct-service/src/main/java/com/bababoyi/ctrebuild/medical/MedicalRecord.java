package com.bababoyi.ctrebuild.medical;

public record MedicalRecord(
    String caseId,
    String chiefComplaint,
    String presentIllness,
    String imagingFindings,
    String imagingImpression,
    String recommendation,
    String note,
    boolean aiGenerated
) {
    public MedicalRecord withCaseId(String value) {
        return new MedicalRecord(value, chiefComplaint, presentIllness, imagingFindings, imagingImpression, recommendation, note, aiGenerated);
    }

    public static MedicalRecord empty(String caseId) {
        return new MedicalRecord(caseId, "", "", "", "", "", "", false);
    }
}
