package com.neusoft.entity;

import lombok.Data;

import java.io.Serializable;

@Data
public class MedicalRecordDisease implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long medicalRecordId;

    private Integer diseaseId;
}
