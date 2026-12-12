package com.neusoft.vo;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class MedicalRecordVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long recordId;

    private Long appointmentId;

    private Long patientId;

    private String patientName;

    private String gender;

    private String birthday;

    private Integer age;

    private Long doctorId;

    private String doctorName;

    private String chiefComplaint;

    private String presentIllness;

    private String pastHistory;

    private String diagnosis;

    private Object aiSuggestion;

    private String presentTreat;

    private String allergy;

    private String physique;

    private String proposal;

    private String careful;

    private String cure;

    private String status;

    private List<Map<String, Object>> diseases;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
