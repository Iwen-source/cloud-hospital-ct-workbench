package com.neusoft.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 叫号响应VO - 用于前端展示（医生叫号返回）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CallPatientVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 挂号ID
     */
    private String appointmentId;
    
    /**
     * 状态：CALLED
     */
    private String status;
    
    /**
     * 叫号时间
     */
    private String callTime;
}
