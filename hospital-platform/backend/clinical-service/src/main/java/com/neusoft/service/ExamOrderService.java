package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.dto.ExamOrderRequest;
import com.neusoft.dto.ExamOrderResultRequest;
import com.neusoft.dto.ExamOrderStatusRequest;
import com.neusoft.entity.ExamItem;
import com.neusoft.entity.ExamOrder;
import com.neusoft.entity.MedicalRecord;
import com.neusoft.mapper.ExamItemMapper;
import com.neusoft.mapper.ExamOrderMapper;
import com.neusoft.mapper.MedicalRecordMapper;
import com.neusoft.vo.ExamItemVO;
import com.neusoft.vo.ExamOrderVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ExamOrderService {
    
    @Autowired
    private ExamOrderMapper examOrderMapper;
    
    @Autowired
    private MedicalRecordMapper medicalRecordMapper;
    
    @Autowired
    private ExamItemMapper examItemMapper;
    
    /**
     * 开具检查申请
     */
    @Transactional
    public Map<String, Object> addExamOrder(ExamOrderRequest request) {
        // 验证病历是否存在
        MedicalRecord record = medicalRecordMapper.selectById(request.getRecordId());
        if (record == null) {
            throw new RuntimeException("病历不存在");
        }
        
        // TODO: 需要调用auth-service验证医生权限
        
        // 查询检查项目信息
        ExamItem examItem = examItemMapper.selectById(request.getExamItemId());
        if (examItem == null) {
            throw new RuntimeException("检查项目不存在");
        }
        
        // 创建检查申请单
        ExamOrder examOrder = new ExamOrder();
        examOrder.setRecordId(request.getRecordId());
        examOrder.setExamItemId(request.getExamItemId());
        examOrder.setItemName(examItem.getExamName());
        examOrder.setExamNotes(request.getExamNotes());
        examOrder.setStatus("ORDERED");
        
        examOrderMapper.insert(examOrder);
        
        Map<String, Object> result = new HashMap<>();
        result.put("examOrderId", examOrder.getExamOrderId());
        result.put("status", "ORDERED");
        
        return result;
    }
    
    /**
     * 查询检查申请列表（VO）
     */
    public List<ExamOrderVO> listByRecordIdVO(Long recordId) {
        LambdaQueryWrapper<ExamOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ExamOrder::getRecordId, recordId);
        List<ExamOrder> examOrders = examOrderMapper.selectList(wrapper);
        return examOrders.stream()
                .map(examOrder -> convertToVO(examOrder, examItemMapper.selectById(examOrder.getExamItemId())))
                .collect(Collectors.toList());
    }
    
    /**
     * 将Entity转换为VO
     */
    private ExamOrderVO convertToVO(ExamOrder examOrder, ExamItem examItem) {
        ExamOrderVO vo = new ExamOrderVO();
        BeanUtils.copyProperties(examOrder, vo);
        if (examItem != null) {
            vo.setBodyPart(examItem.getBodyPart());
            vo.setPrice(examItem.getPrice());
            vo.setPreparation(examItem.getPreparation());
            vo.setExamType(examItem.getExamType());
        }
        return vo;
    }

    public List<ExamItemVO> listExamItems() {
        return examItemMapper.selectList(null)
                .stream()
                .map(item -> {
                    ExamItemVO vo = new ExamItemVO();
                    BeanUtils.copyProperties(item, vo);
                    return vo;
                })
                .collect(Collectors.toList());
    }

    public List<ExamItemVO> listExamItemsByType(String examType) {
        LambdaQueryWrapper<ExamItem> wrapper = new LambdaQueryWrapper<>();
        if (examType != null && !examType.isBlank()) {
            wrapper.eq(ExamItem::getExamType, examType);
        }
        return examItemMapper.selectList(wrapper)
                .stream()
                .map(item -> {
                    ExamItemVO vo = new ExamItemVO();
                    BeanUtils.copyProperties(item, vo);
                    return vo;
                })
                .collect(Collectors.toList());
    }

    /**
     * 查询病历的检查检验总费用
     */
    public java.math.BigDecimal getTotalFeeByRecordId(Long recordId) {
        LambdaQueryWrapper<ExamOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ExamOrder::getRecordId, recordId);
        wrapper.ne(ExamOrder::getStatus, "CANCELLED");
        List<ExamOrder> orders = examOrderMapper.selectList(wrapper);

        return orders.stream()
                .map(order -> {
                    ExamItem item = examItemMapper.selectById(order.getExamItemId());
                    return item != null && item.getPrice() != null ? item.getPrice() : java.math.BigDecimal.ZERO;
                })
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
    }

    public List<ExamOrderVO> listPendingByType(String examType) {
        LambdaQueryWrapper<ExamOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ExamOrder::getStatus, "ORDERED");

        List<ExamOrder> orders = examOrderMapper.selectList(wrapper);

        return orders.stream()
                .filter(order -> {
                    ExamItem item = examItemMapper.selectById(order.getExamItemId());
                    return item != null && item.getExamType().equals(examType);
                })
                .map(order -> {
                    ExamItem item = examItemMapper.selectById(order.getExamItemId());
                    MedicalRecord record = medicalRecordMapper.selectById(order.getRecordId());
                    ExamOrderVO vo = convertToVO(order, item);
                    if (record != null) {
                        vo.setPatientName(record.getPatientName());
                        vo.setRequestDoctorName(record.getDoctorName());
                    }
                    if (item != null) {
                        vo.setExamType(item.getExamType());
                    }
                    return vo;
                })
                .collect(Collectors.toList());
    }

    public List<ExamOrderVO> listByDoctorType(String examType, String status) {
        LambdaQueryWrapper<ExamOrder> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            wrapper.eq(ExamOrder::getStatus, status);
        }
        wrapper.orderByDesc(ExamOrder::getOrderedAt);

        List<ExamOrder> orders = examOrderMapper.selectList(wrapper);

        return orders.stream()
                .filter(order -> {
                    ExamItem item = examItemMapper.selectById(order.getExamItemId());
                    return item != null && item.getExamType().equals(examType);
                })
                .map(order -> {
                    ExamItem item = examItemMapper.selectById(order.getExamItemId());
                    MedicalRecord record = medicalRecordMapper.selectById(order.getRecordId());
                    ExamOrderVO vo = convertToVO(order, item);
                    if (record != null) {
                        vo.setPatientName(record.getPatientName());
                        vo.setRequestDoctorName(record.getDoctorName());
                    }
                    if (item != null) {
                        vo.setExamType(item.getExamType());
                    }
                    return vo;
                })
                .collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> enterResult(ExamOrderResultRequest request) {
        ExamOrder examOrder = examOrderMapper.selectById(request.getExamOrderId());
        if (examOrder == null) {
            throw new RuntimeException("检查申请不存在");
        }
        examOrder.setResultSummary(request.getResult());
        examOrder.setResultEmployeeId(request.getResultEmployeeId());
        examOrder.setResultTime(LocalDateTime.now());
        examOrder.setStatus("COMPLETED");

        if (request.getExamPosition() != null) {
            examOrder.setExamPosition(request.getExamPosition());
        }
        if (request.getRemark() != null) {
            examOrder.setRemark(request.getRemark());
        }

        examOrderMapper.updateById(examOrder);

        Map<String, Object> result = new HashMap<>();
        result.put("examOrderId", request.getExamOrderId());
        result.put("status", "COMPLETED");
        return result;
    }

    @Transactional
    public Map<String, Object> updateStatus(ExamOrderStatusRequest request) {
        ExamOrder examOrder = examOrderMapper.selectById(request.getExamOrderId());
        if (examOrder == null) {
            throw new RuntimeException("检查申请不存在");
        }

        String newStatus = request.getStatus();
        if (!"ORDERED".equals(newStatus) && !"IN_PROGRESS".equals(newStatus) && !"COMPLETED".equals(newStatus) && !"CANCELLED".equals(newStatus)) {
            throw new RuntimeException("状态值不合法");
        }

        examOrder.setStatus(newStatus);
        if (request.getRemark() != null) {
            examOrder.setRemark(request.getRemark());
        }
        examOrderMapper.updateById(examOrder);

        Map<String, Object> result = new HashMap<>();
        result.put("examOrderId", request.getExamOrderId());
        result.put("status", newStatus);
        return result;
    }
}
