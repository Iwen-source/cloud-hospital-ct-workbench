package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.entity.Appointment;
import com.neusoft.entity.WaitingQueue;
import com.neusoft.mapper.AppointmentMapper;
import com.neusoft.mapper.WaitingQueueMapper;
import com.neusoft.vo.CallPatientVO;
import com.neusoft.vo.FinishVisitVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

@Service
public class WaitingQueueService {
    
    @Autowired
    private WaitingQueueMapper waitingQueueMapper;
    
    @Autowired
    private AppointmentMapper appointmentMapper;
    
    /**
     * 医生叫号
     */
    @Transactional
    public Map<String, Object> callPatient(Long scheduleId, Long appointmentId) {
        // 查询挂号记录
        Appointment appointment = appointmentMapper.selectById(appointmentId);
        if (appointment == null) {
            throw new RuntimeException("挂号记录不存在");
        }
        
        // 更新挂号状态为就诊中
        appointment.setStatus("DOCTORING");
        appointmentMapper.updateById(appointment);
        
        // 更新叫号队列状态
        LambdaQueryWrapper<WaitingQueue> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WaitingQueue::getAppointmentId, appointmentId);
        WaitingQueue queue = waitingQueueMapper.selectOne(wrapper);
        if (queue != null) {
            queue.setStatus("CALLED");
            queue.setCallTime(LocalDateTime.now());
            waitingQueueMapper.updateById(queue);
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("appointmentId", appointmentId.toString());
        result.put("status", "DOCTORING");
        result.put("callTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        
        return result;
    }
    
    /**
     * 医生叫号（返回VO）
     */
    @Transactional
    public CallPatientVO callPatientVO(Long scheduleId, Long appointmentId) {
        Map<String, Object> result = callPatient(scheduleId, appointmentId);
        
        CallPatientVO vo = new CallPatientVO();
        vo.setAppointmentId((String) result.get("appointmentId"));
        vo.setStatus((String) result.get("status"));
        vo.setCallTime((String) result.get("callTime"));
        
        return vo;
    }
    
    /**
     * 完成问诊
     */
    @Transactional
    public Map<String, Object> finishConsultation(Long appointmentId) {
        Appointment appointment = appointmentMapper.selectById(appointmentId);
        if (appointment == null) {
            throw new RuntimeException("挂号记录不存在");
        }
        
        // 更新挂号状态为已完成
        appointment.setStatus("FINISHED");
        appointmentMapper.updateById(appointment);
        
        // 更新叫号队列状态
        LambdaQueryWrapper<WaitingQueue> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WaitingQueue::getAppointmentId, appointmentId);
        WaitingQueue queue = waitingQueueMapper.selectOne(wrapper);
        if (queue != null) {
            queue.setStatus("FINISHED");
            queue.setFinishTime(LocalDateTime.now());
            waitingQueueMapper.updateById(queue);
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("appointmentId", appointmentId);
        result.put("status", "FINISHED");
        result.put("finish_time", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        
        return result;
    }
    
    /**
     * 完成问诊（返回VO）
     */
    @Transactional
    public FinishVisitVO finishConsultationVO(Long appointmentId) {
        Map<String, Object> result = finishConsultation(appointmentId);
        
        FinishVisitVO vo = new FinishVisitVO();
        vo.setAppointmentId((Long) result.get("appointmentId"));
        vo.setStatus((String) result.get("status"));
        vo.setFinishTime((String) result.get("finish_time"));
        
        return vo;
    }
}
