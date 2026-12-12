package com.neusoft.dto;

import lombok.Data;
import java.util.List;

@Data
public class MedicalRecordRequest {

    private Long appointmentId;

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

    private Long doctorId;

    private String doctorName;

    private Long patientId;

    private String patientName;

    private List<Integer> diseaseIds;
}
