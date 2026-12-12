package com.neusoft.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 取消挂号响应VO - 用于前端展示
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CancelAppointmentVO implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 挂号ID
     */
    private Long appointmentId;
    
    /**
     * 状态：CANCELLED
     */
    private String status;
    
    /**
     * 取消时间
     */
    private String cancelledAt;
    
    /**
     * 退款金额
     */
    private Integer refundAmount;
    
    /**
     * 退款状态
     */
    private String refundStatus;
    
    /**
     * 取消原因
     */
    private String cancelReason;
}
