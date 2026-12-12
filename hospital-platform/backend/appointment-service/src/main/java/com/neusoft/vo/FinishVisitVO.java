package com.neusoft.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 完成问诊响应VO - 用于前端展示
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FinishVisitVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 挂号ID
     */
    private Long appointmentId;
    
    /**
     * 状态：FINISHED
     */
    private String status;
    
    /**
     * 完成时间
     */
    private String finishTime;
}
