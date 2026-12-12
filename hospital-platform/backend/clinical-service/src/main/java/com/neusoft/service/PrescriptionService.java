package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.dto.PrescriptionRequest;
import com.neusoft.entity.DrugItem;
import com.neusoft.entity.MedicalRecord;
import com.neusoft.entity.Prescription;
import com.neusoft.mapper.DrugItemMapper;
import com.neusoft.mapper.MedicalRecordMapper;
import com.neusoft.mapper.PrescriptionMapper;
import com.neusoft.vo.PrescriptionVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PrescriptionService {
    
    @Autowired
    private PrescriptionMapper prescriptionMapper;
    
    @Autowired
    private MedicalRecordMapper medicalRecordMapper;
    
    @Autowired
    private DrugItemMapper drugItemMapper;
    
    /**
     * 添加药品处方
     */
    @Transactional
    public Map<String, Object> addPrescription(PrescriptionRequest request) {
        // 验证病历是否存在
        MedicalRecord record = medicalRecordMapper.selectById(request.getRecordId());
        if (record == null) {
            throw new RuntimeException("病历不存在");
        }
        
        // TODO: 需要调用auth-service验证医生权限
        
        // 查询药品信息
        DrugItem drugItem = drugItemMapper.selectById(request.getDrugId());
        if (drugItem == null) {
            throw new RuntimeException("药品不存在");
        }
        
        // 检查库存
        if (drugItem.getDrugStock() < request.getQuantity()) {
            throw new RuntimeException("药品库存不足");
        }
        
        // 创建处方记录
        Prescription prescription = new Prescription();
        prescription.setRecordId(request.getRecordId());
        prescription.setDrugId(request.getDrugId());
        prescription.setDrugName(drugItem.getDrugName());
        prescription.setDosage(request.getDosage());
        prescription.setFrequency(request.getFrequency());
        prescription.setUsageInstruction(request.getUsageInstruction());
        prescription.setDaysSupply(request.getDaysSupply());
        prescription.setQuantity(request.getQuantity());
        prescription.setDrugState("UNDISPENSED");
        
        prescriptionMapper.insert(prescription);
        
        // 扣减库存
        drugItem.setDrugStock(drugItem.getDrugStock() - request.getQuantity());
        drugItemMapper.updateById(drugItem);
        
        Map<String, Object> result = new HashMap<>();
        result.put("prescriptionId", prescription.getPrescriptionId());
        
        return result;
    }
    
    /**
     * 查询处方列表（VO）
     */
    public List<PrescriptionVO> listByRecordIdVO(Long recordId) {
        LambdaQueryWrapper<Prescription> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Prescription::getRecordId, recordId);
        List<Prescription> prescriptions = prescriptionMapper.selectList(wrapper);
        return prescriptions.stream()
                .map(prescription -> convertToVO(prescription, drugItemMapper.selectById(prescription.getDrugId())))
                .collect(Collectors.toList());
    }

    public List<PrescriptionVO> listPendingDispense() {
        LambdaQueryWrapper<Prescription> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Prescription::getDrugState, "UNDISPENSED");
        List<Prescription> prescriptions = prescriptionMapper.selectList(wrapper);
        return prescriptions.stream()
                .map(prescription -> {
                    PrescriptionVO vo = convertToVO(prescription, drugItemMapper.selectById(prescription.getDrugId()));
                    MedicalRecord record = medicalRecordMapper.selectById(prescription.getRecordId());
                    if (record != null) {
                        vo.setPatientName(record.getPatientName());
                        vo.setDoctorName(record.getDoctorName());
                    }
                    return vo;
                })
                .collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> dispense(Long prescriptionId, Long dispensedBy) {
        Prescription prescription = prescriptionMapper.selectById(prescriptionId);
        if (prescription == null) {
            throw new RuntimeException("处方不存在");
        }
        if ("DISPENSED".equals(prescription.getDrugState())) {
            throw new RuntimeException("处方已发药");
        }
        prescription.setDrugState("DISPENSED");
        prescription.setDispensedAt(LocalDateTime.now());
        prescription.setDispensedBy(dispensedBy);
        prescriptionMapper.updateById(prescription);

        Map<String, Object> result = new HashMap<>();
        result.put("prescriptionId", prescriptionId);
        result.put("drugState", "DISPENSED");
        return result;
    }
    
    /**
     * 将Entity转换为VO
     */
    private PrescriptionVO convertToVO(Prescription prescription, DrugItem drugItem) {
        PrescriptionVO vo = new PrescriptionVO();
        BeanUtils.copyProperties(prescription, vo);
        if (drugItem != null) {
            vo.setPrice(drugItem.getPrice());
            vo.setSpecification(drugItem.getSpecification());
            vo.setUnit(drugItem.getUnit());
            // 计算小计金额
            if (drugItem.getPrice() != null && prescription.getQuantity() != null) {
                vo.setTotalAmount(drugItem.getPrice().multiply(new BigDecimal(prescription.getQuantity())));
            }
        }
        return vo;
    }

    /**
     * 查询病历的药品总费用
     */
    public BigDecimal getTotalFeeByRecordId(Long recordId) {
        LambdaQueryWrapper<Prescription> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Prescription::getRecordId, recordId);
        List<Prescription> prescriptions = prescriptionMapper.selectList(wrapper);

        return prescriptions.stream()
                .map(prescription -> {
                    DrugItem drugItem = drugItemMapper.selectById(prescription.getDrugId());
                    if (drugItem != null && drugItem.getPrice() != null && prescription.getQuantity() != null) {
                        return drugItem.getPrice().multiply(new BigDecimal(prescription.getQuantity()));
                    }
                    return BigDecimal.ZERO;
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
