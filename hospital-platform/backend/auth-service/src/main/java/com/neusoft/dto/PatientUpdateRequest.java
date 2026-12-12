package com.neusoft.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 患者信息更新请求DTO
 */
@Data
public class PatientUpdateRequest {

    private String patientName;

    private String phone;

    private String emergencyContact;

    private LocalDate birthday;

    private String gender;

    private BigDecimal heightCm;

    private BigDecimal weightKg;

    private String bloodType;

    private String allergyHistory;

    private String pastHistory;

    private String familyHistory;

    private String currentMedication;

    private String chronicDisease;

    private String homeAddress;

    private String remark;
}
