package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 叫号队列表实体类
 */
@Data
@TableName("waiting_queue")
public class WaitingQueue implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    @TableId(type = IdType.ASSIGN_ID)
    private Long queueId;
    
    private Long appointmentId;
    
    private Long patientId;
    
    private String patientName;
    
    private Long scheduleId;
    
    private Integer queueNumber;
    
    private String status;

    private LocalDate workDate;

    private LocalDateTime callTime;
    
    private LocalDateTime finishTime;
}
