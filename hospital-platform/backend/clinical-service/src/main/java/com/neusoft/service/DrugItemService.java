package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.dto.DrugItemRequest;
import com.neusoft.entity.DrugItem;
import com.neusoft.mapper.DrugItemMapper;
import com.neusoft.vo.DrugInfoVO;
import com.neusoft.vo.DrugStockVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DrugItemService {
    
    @Autowired
    private DrugItemMapper drugItemMapper;
    
    /**
     * 查询药品库存列表（VO）
     */
    public List<DrugStockVO> listDrugStocksVO() {
        LambdaQueryWrapper<DrugItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DrugItem::getEnabled, true).or().isNull(DrugItem::getEnabled);
        wrapper.orderByAsc(DrugItem::getDrugId);
        List<DrugItem> drugs = drugItemMapper.selectList(wrapper);
        return drugs.stream()
                .map(this::convertToStockVO)
                .collect(Collectors.toList());
    }
    
    /**
     * 将Entity转换为库存VO
     */
    private DrugStockVO convertToStockVO(DrugItem drugItem) {
        DrugStockVO vo = new DrugStockVO();
        BeanUtils.copyProperties(drugItem, vo);
        
        // 计算库存总金额
        if (drugItem.getPrice() != null && drugItem.getDrugStock() != null) {
            vo.setTotalValue(drugItem.getPrice().multiply(new BigDecimal(drugItem.getDrugStock())));
        }
        
        // 设置库存状态
        if (drugItem.getDrugStock() != null) {
            long warning = drugItem.getStockWarningThreshold() == null ? 20L : drugItem.getStockWarningThreshold();
            if (drugItem.getDrugStock() <= 0) {
                vo.setStockStatus("缺货");
            } else if (drugItem.getDrugStock() <= warning) {
                vo.setStockStatus("库存不足");
            } else {
                vo.setStockStatus("充足");
            }
        }
        
        return vo;
    }
    
    /**
     * 将Entity转换为信息VO
     */
    private DrugInfoVO convertToInfoVO(DrugItem drugItem) {
        DrugInfoVO vo = new DrugInfoVO();
        BeanUtils.copyProperties(drugItem, vo);
        return vo;
    }
    
    /**
     * 管理药品库存（更新）
     */
    @Transactional
    public void updateDrugStock(DrugItemRequest request) {
        DrugItem drugItem = drugItemMapper.selectById(request.getDrugId());
        if (drugItem == null) {
            throw new RuntimeException("药品不存在");
        }
        
        if (request.getDrugName() != null) {
            drugItem.setDrugName(request.getDrugName());
        }
        if (request.getSpecification() != null) {
            drugItem.setSpecification(request.getSpecification());
        }
        if (request.getUnit() != null) {
            drugItem.setUnit(request.getUnit());
        }
        if (request.getDrugStock() != null) {
            drugItem.setDrugStock(request.getDrugStock());
        }
        if (request.getPrice() != null) {
            drugItem.setPrice(request.getPrice());
        }
        if (request.getManufacturer() != null) {
            drugItem.setManufacturer(request.getManufacturer());
        }
        if (request.getDrugType() != null) {
            drugItem.setDrugType(request.getDrugType());
        }
        if (request.getDrugDosage() != null) {
            drugItem.setDrugDosage(request.getDrugDosage());
        }
        if (request.getIsPrescription() != null) {
            drugItem.setIsPrescription(request.getIsPrescription());
        }
        if (request.getIsAntibiotic() != null) {
            drugItem.setIsAntibiotic(request.getIsAntibiotic());
        }
        if (request.getEnabled() != null) {
            drugItem.setEnabled(request.getEnabled());
        }
        if (request.getGenericName() != null) {
            drugItem.setGenericName(request.getGenericName());
        }
        if (request.getApprovalNumber() != null) {
            drugItem.setApprovalNumber(request.getApprovalNumber());
        }
        if (request.getIndication() != null) {
            drugItem.setIndication(request.getIndication());
        }
        if (request.getUsageInstructionDefault() != null) {
            drugItem.setUsageInstructionDefault(request.getUsageInstructionDefault());
        }
        if (request.getContraindication() != null) {
            drugItem.setContraindication(request.getContraindication());
        }
        if (request.getAllergyRisk() != null) {
            drugItem.setAllergyRisk(request.getAllergyRisk());
        }
        if (request.getPrecautions() != null) {
            drugItem.setPrecautions(request.getPrecautions());
        }
        if (request.getStockWarningThreshold() != null) {
            drugItem.setStockWarningThreshold(request.getStockWarningThreshold());
        }
        
        drugItemMapper.updateById(drugItem);
    }
    
    /**
     * 添加药品
     */
    @Transactional
    public void addDrug(DrugItemRequest request) {
        DrugItem drugItem = new DrugItem();
        drugItem.setDrugName(request.getDrugName());
        drugItem.setSpecification(request.getSpecification());
        drugItem.setUnit(request.getUnit());
        drugItem.setDrugStock(request.getDrugStock());
        drugItem.setPrice(request.getPrice());
        drugItem.setManufacturer(request.getManufacturer());
        drugItem.setDrugCode(request.getDrugCode());
        drugItem.setDrugType(request.getDrugType());
        drugItem.setDrugDosage(request.getDrugDosage());
        drugItem.setIsPrescription(request.getIsPrescription() == null ? Boolean.TRUE : request.getIsPrescription());
        drugItem.setIsAntibiotic(request.getIsAntibiotic() == null ? Boolean.FALSE : request.getIsAntibiotic());
        drugItem.setEnabled(request.getEnabled() == null ? Boolean.TRUE : request.getEnabled());
        drugItem.setGenericName(request.getGenericName());
        drugItem.setApprovalNumber(request.getApprovalNumber());
        drugItem.setIndication(request.getIndication());
        drugItem.setUsageInstructionDefault(request.getUsageInstructionDefault());
        drugItem.setContraindication(request.getContraindication());
        drugItem.setAllergyRisk(request.getAllergyRisk());
        drugItem.setPrecautions(request.getPrecautions());
        drugItem.setStockWarningThreshold(request.getStockWarningThreshold());
        
        drugItemMapper.insert(drugItem);
    }
    
    /**
     * 删除药品
     */
    @Transactional
    public void deleteDrug(Long drugId) {
        DrugItem drugItem = drugItemMapper.selectById(drugId);
        if (drugItem == null) {
            throw new RuntimeException("药品不存在");
        }
        drugItemMapper.deleteById(drugId);
    }
}
