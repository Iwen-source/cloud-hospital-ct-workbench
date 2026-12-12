package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("medical_record")
public class MedicalRecord implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    @TableId(type = IdType.ASSIGN_ID)
    private Long recordId;
    
    private Long appointmentId;
    
    private Long patientId;
    
    private String patientName;
    
    private Long doctorId;
    
    private String doctorName;
    
    private String chiefComplaint;
    
    private String presentIllness;
    
    private String pastHistory;
    
    private String diagnosis;
    
    private String aiSuggestion;

    private String presentTreat;

    private String allergy;

    private String physique;

    private String proposal;

    private String careful;

    private String cure;

    private String status;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
