package com.neusoft.dto;

import lombok.Data;

@Data
public class AiDiagnosisRequest {
    
    private String symptoms;
    
    private String examResults;
}
