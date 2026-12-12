package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.dto.RefundRequest;
import com.neusoft.dto.SettlementRequest;
import com.neusoft.entity.Appointment;
import com.neusoft.entity.Settlement;
import com.neusoft.mapper.AppointmentMapper;
import com.neusoft.mapper.SettlementMapper;
import com.neusoft.vo.SettlementVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class SettlementService {
    
    @Autowired
    private SettlementMapper settlementMapper;
    
    @Autowired
    private AppointmentMapper appointmentMapper;
    
    /**
     * 收费
     */
    @Transactional
    public Map<String, Object> pay(SettlementRequest request) {
        Appointment appointment = appointmentMapper.selectById(request.getAppointmentId());
        if (appointment == null) {
            throw new RuntimeException("挂号记录不存在");
        }
        
        Settlement settlement = new Settlement();
        settlement.setAppointmentId(request.getAppointmentId());
        settlement.setPatientId(appointment.getPatientId());
        settlement.setSettlementType(request.getSettlementType());
        settlement.setAmount(request.getAmount());
        settlement.setSettlementMethod(request.getSettlementMethod());
        settlement.setSettlementTime(LocalDateTime.now());
        settlement.setOperatorId(request.getOperatorId());
        settlement.setStatus("PAID");
        settlementMapper.insert(settlement);
        
        Map<String, Object> result = new HashMap<>();
        result.put("settlementId", settlement.getSettlementId());
        result.put("appointmentId", settlement.getAppointmentId());
        result.put("settlementType", settlement.getSettlementType());
        result.put("amount", settlement.getAmount());
        result.put("status", settlement.getStatus());
        result.put("settlementTime", settlement.getSettlementTime());
        
        return result;
    }
    
    /**
     * 退费
     */
    @Transactional
    public Map<String, Object> refund(RefundRequest request) {
        Settlement settlement = settlementMapper.selectById(request.getSettlementId());
        if (settlement == null) {
            throw new RuntimeException("结算记录不存在");
        }
        
        if ("REFUNDED".equals(settlement.getStatus())) {
            throw new RuntimeException("该记录已退费");
        }
        
        settlement.setStatus("REFUNDED");
        settlement.setRefundTime(LocalDateTime.now());
        settlement.setRefundReason(request.getRefundReason());
        settlementMapper.updateById(settlement);
        
        Settlement refundRecord = new Settlement();
        refundRecord.setAppointmentId(settlement.getAppointmentId());
        refundRecord.setPatientId(settlement.getPatientId());
        refundRecord.setSettlementType(settlement.getSettlementType());
        refundRecord.setAmount(settlement.getAmount().negate());
        refundRecord.setSettlementMethod(settlement.getSettlementMethod());
        refundRecord.setSettlementTime(LocalDateTime.now());
        refundRecord.setOperatorId(request.getOperatorId());
        refundRecord.setStatus("PAID");
        settlementMapper.insert(refundRecord);
        
        Map<String, Object> result = new HashMap<>();
        result.put("settlementId", settlement.getSettlementId());
        result.put("status", "REFUNDED");
        result.put("refundTime", settlement.getRefundTime());
        result.put("refundAmount", settlement.getAmount().negate());
        
        return result;
    }
    
    /**
     * 查询某次挂号的费用明细
     */
    public List<SettlementVO> listByAppointmentId(Long appointmentId) {
        LambdaQueryWrapper<Settlement> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Settlement::getAppointmentId, appointmentId);
        wrapper.orderByAsc(Settlement::getCreatedAt);
        List<Settlement> settlements = settlementMapper.selectList(wrapper);
        Map<Long, Appointment> appointmentMap = appointmentMapByIds(List.of(appointmentId));
        return settlements.stream().map(item -> convertToVO(item, appointmentMap)).collect(Collectors.toList());
    }
    
    /**
     * 查询患者历史费用记录
     */
    public List<SettlementVO> listByPatientId(Long patientId) {
        LambdaQueryWrapper<Settlement> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Settlement::getPatientId, patientId);
        wrapper.orderByDesc(Settlement::getSettlementTime);
        List<Settlement> settlements = settlementMapper.selectList(wrapper);
        Map<Long, Appointment> appointmentMap = appointmentMapByIds(
                settlements.stream().map(Settlement::getAppointmentId).filter(Objects::nonNull).distinct().collect(Collectors.toList())
        );
        return settlements.stream().map(item -> convertToVO(item, appointmentMap)).collect(Collectors.toList());
    }

    /**
     * 聚合查询真实费用记录。患者姓名只用于定位患者/挂号范围，费用最终按patientId/appointmentId关联。
     */
    public Map<String, Object> queryFeeRecords(String patientName, Long patientId, Integer page, Integer size) {
        int safePage = Math.max(page == null ? 1 : page, 1);
        int safeSize = Math.min(Math.max(size == null ? 20 : size, 1), 100);
        String keyword = patientName == null ? "" : patientName.trim();

        LambdaQueryWrapper<Appointment> appointmentWrapper = new LambdaQueryWrapper<>();
        if (patientId != null) {
            appointmentWrapper.eq(Appointment::getPatientId, patientId);
        }
        if (!keyword.isBlank()) {
            appointmentWrapper.like(Appointment::getPatientName, keyword);
        }
        List<Appointment> matchedAppointments = appointmentMapper.selectList(appointmentWrapper);

        if ((patientId != null || !keyword.isBlank()) && matchedAppointments.isEmpty()) {
            return pageResult(Collections.emptyList(), 0, safePage, safeSize);
        }

        Set<Long> matchedPatientIds = matchedAppointments.stream()
                .map(Appointment::getPatientId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
        Set<Long> matchedAppointmentIds = matchedAppointments.stream()
                .map(Appointment::getAppointmentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));

        LambdaQueryWrapper<Settlement> settlementWrapper = new LambdaQueryWrapper<>();
        if (patientId != null || !keyword.isBlank()) {
            settlementWrapper.and(wrapper -> {
                boolean hasPatientIds = !matchedPatientIds.isEmpty();
                boolean hasAppointmentIds = !matchedAppointmentIds.isEmpty();
                if (hasPatientIds) {
                    wrapper.in(Settlement::getPatientId, matchedPatientIds);
                }
                if (hasAppointmentIds) {
                    if (hasPatientIds) {
                        wrapper.or();
                    }
                    wrapper.in(Settlement::getAppointmentId, matchedAppointmentIds);
                }
            });
        }
        settlementWrapper.orderByDesc(Settlement::getSettlementTime).orderByDesc(Settlement::getCreatedAt);
        List<Settlement> settlements = settlementMapper.selectList(settlementWrapper);

        Set<Long> appointmentIds = settlements.stream()
                .map(Settlement::getAppointmentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
        appointmentIds.addAll(matchedAppointmentIds);

        Map<Long, Appointment> appointmentMap = appointmentMapByIds(new ArrayList<>(appointmentIds));
        Map<Long, Appointment> latestAppointmentByPatient = latestAppointmentByPatient(appointmentMap.values().stream().toList());

        List<SettlementVO> records = new ArrayList<>();
        for (Settlement settlement : settlements) {
            records.add(convertToVO(settlement, appointmentMap, latestAppointmentByPatient));
        }

        // 补充尚未生成结算记录的挂号费，避免待支付费用因settlement_time为空而完全消失。
        Set<String> existingSourceKeys = settlements.stream()
                .map(item -> item.getAppointmentId() + "::" + item.getSettlementType())
                .collect(Collectors.toSet());
        List<Appointment> pendingSource = (patientId != null || !keyword.isBlank())
                ? matchedAppointments
                : appointmentMapper.selectList(new LambdaQueryWrapper<Appointment>().orderByDesc(Appointment::getBookedAt));
        for (Appointment appointment : pendingSource) {
            if (appointment.getAppointmentId() == null || appointment.getRegistMoney() == null) continue;
            if (appointment.getRegistMoney().compareTo(BigDecimal.ZERO) <= 0) continue;
            if ("CANCELLED".equalsIgnoreCase(String.valueOf(appointment.getStatus()))) continue;
            String key = appointment.getAppointmentId() + "::REGISTRATION";
            if (existingSourceKeys.contains(key)) continue;
            SettlementVO unpaid = new SettlementVO();
            unpaid.setAppointmentId(appointment.getAppointmentId());
            unpaid.setPatientId(appointment.getPatientId());
            unpaid.setPatientName(appointment.getPatientName());
            unpaid.setSettlementType("REGISTRATION");
            unpaid.setSettlementTypeName(getTypeName("REGISTRATION"));
            unpaid.setFeeItemName("挂号费");
            unpaid.setAmount(appointment.getRegistMoney());
            unpaid.setSettlementMethod(null);
            unpaid.setSettlementMethodName("未支付");
            unpaid.setSettlementTime(null);
            unpaid.setStatus("UNPAID");
            unpaid.setCreatedAt(appointment.getBookedAt());
            records.add(unpaid);
        }

        records.sort(Comparator
                .comparing((SettlementVO item) -> firstTime(item.getSettlementTime(), item.getCreatedAt()), Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(SettlementVO::getSettlementId, Comparator.nullsLast(Comparator.reverseOrder())));

        int total = records.size();
        int from = Math.min((safePage - 1) * safeSize, total);
        int to = Math.min(from + safeSize, total);
        return pageResult(records.subList(from, to), total, safePage, safeSize);
    }

    /**
     * 查询所有已完成问诊患者的消费记录
     */
    public List<Map<String, Object>> listCompletedPatientSettlements() {
        LambdaQueryWrapper<Appointment> appointmentWrapper = new LambdaQueryWrapper<>();
        appointmentWrapper.eq(Appointment::getStatus, "FINISHED");
        appointmentWrapper.orderByDesc(Appointment::getBookedAt);
        List<Appointment> appointments = appointmentMapper.selectList(appointmentWrapper);

        return appointments.stream().map(appointment -> {
            Map<String, Object> map = new HashMap<>();
            map.put("appointmentId", appointment.getAppointmentId());
            map.put("patientId", appointment.getPatientId());
            map.put("patientName", appointment.getPatientName());
            map.put("doctorName", appointment.getDoctorName());
            map.put("deptName", appointment.getDeptName());
            map.put("workDate", appointment.getWorkDate());
            map.put("registMoney", appointment.getRegistMoney());

            boolean hasRegPaid = hasSettlementType(appointment.getAppointmentId(), "REGISTRATION");
            boolean hasExamPaid = hasSettlementType(appointment.getAppointmentId(), "EXAMINATION");
            boolean hasDrugPaid = hasSettlementType(appointment.getAppointmentId(), "DRUG");

            map.put("registrationPaid", hasRegPaid);
            map.put("examinationPaid", hasExamPaid);
            map.put("drugPaid", hasDrugPaid);

            BigDecimal totalPaid = getTotalPaid(appointment.getAppointmentId());
            map.put("totalPaid", totalPaid);

            return map;
        }).collect(Collectors.toList());
    }

    private BigDecimal getTotalPaid(Long appointmentId) {
        LambdaQueryWrapper<Settlement> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Settlement::getAppointmentId, appointmentId);
        wrapper.eq(Settlement::getStatus, "PAID");
        List<Settlement> settlements = settlementMapper.selectList(wrapper);
        return settlements.stream()
                .map(Settlement::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    
    /**
     * 查询待收费列表（挂号状态为WAITING且无REGISTRATION类型结算记录）
     */
    public List<Map<String, Object>> listPendingSettlement() {
        LambdaQueryWrapper<Appointment> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(Appointment::getStatus, "WAITING", "DOCTORING", "FINISHED");
        wrapper.orderByDesc(Appointment::getBookedAt);
        List<Appointment> appointments = appointmentMapper.selectList(wrapper);
        
        return appointments.stream().map(appointment -> {
            Map<String, Object> map = new HashMap<>();
            map.put("appointmentId", appointment.getAppointmentId());
            map.put("patientId", appointment.getPatientId());
            map.put("patientName", appointment.getPatientName());
            map.put("doctorName", appointment.getDoctorName());
            map.put("deptName", appointment.getDeptName());
            map.put("workDate", appointment.getWorkDate());
            map.put("registMoney", appointment.getRegistMoney());
            map.put("registMethod", appointment.getRegistMethod());
            
            boolean hasRegPaid = hasSettlementType(appointment.getAppointmentId(), "REGISTRATION");
            boolean hasExamPaid = hasSettlementType(appointment.getAppointmentId(), "EXAMINATION");
            boolean hasDrugPaid = hasSettlementType(appointment.getAppointmentId(), "DRUG");
            
            map.put("registrationPaid", hasRegPaid);
            map.put("examinationPaid", hasExamPaid);
            map.put("drugPaid", hasDrugPaid);
            
            return map;
        }).collect(Collectors.toList());
    }
    
    private boolean hasSettlementType(Long appointmentId, String type) {
        LambdaQueryWrapper<Settlement> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Settlement::getAppointmentId, appointmentId);
        wrapper.eq(Settlement::getSettlementType, type);
        wrapper.eq(Settlement::getStatus, "PAID");
        return settlementMapper.selectCount(wrapper) > 0;
    }
    
    private SettlementVO convertToVO(Settlement settlement) {
        return convertToVO(settlement, Collections.emptyMap());
    }

    private SettlementVO convertToVO(Settlement settlement, Map<Long, Appointment> appointmentMap) {
        return convertToVO(settlement, appointmentMap, latestAppointmentByPatient(appointmentMap.values().stream().toList()));
    }

    private SettlementVO convertToVO(Settlement settlement, Map<Long, Appointment> appointmentMap, Map<Long, Appointment> latestAppointmentByPatient) {
        SettlementVO vo = new SettlementVO();
        vo.setSettlementId(settlement.getSettlementId());
        vo.setAppointmentId(settlement.getAppointmentId());
        vo.setPatientId(settlement.getPatientId());
        Appointment appointment = appointmentMap.get(settlement.getAppointmentId());
        if (appointment == null && settlement.getPatientId() != null) {
            appointment = latestAppointmentByPatient.get(settlement.getPatientId());
        }
        vo.setPatientName(appointment == null ? "" : appointment.getPatientName());
        vo.setSettlementType(settlement.getSettlementType());
        vo.setSettlementTypeName(getTypeName(settlement.getSettlementType()));
        vo.setFeeItemName(getTypeName(settlement.getSettlementType()));
        vo.setAmount(settlement.getAmount());
        vo.setSettlementMethod(settlement.getSettlementMethod());
        vo.setSettlementMethodName(getMethodName(settlement.getSettlementMethod()));
        vo.setSettlementTime(settlement.getSettlementTime());
        vo.setOperatorId(settlement.getOperatorId());
        vo.setStatus(settlement.getAmount() != null && settlement.getAmount().compareTo(BigDecimal.ZERO) < 0
                ? "REFUNDED"
                : settlement.getStatus());
        vo.setRefundTime(settlement.getRefundTime());
        vo.setRefundReason(settlement.getRefundReason());
        vo.setCreatedAt(settlement.getCreatedAt());
        return vo;
    }

    private Map<String, Object> pageResult(List<SettlementVO> content, int total, int page, int size) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("content", content);
        data.put("total", total);
        data.put("page", page);
        data.put("size", size);
        data.put("totalPages", size <= 0 ? 0 : (int) Math.ceil(total * 1.0 / size));
        return data;
    }

    private Map<Long, Appointment> appointmentMapByIds(List<Long> appointmentIds) {
        if (appointmentIds == null || appointmentIds.isEmpty()) {
            return Collections.emptyMap();
        }
        LambdaQueryWrapper<Appointment> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(Appointment::getAppointmentId, appointmentIds);
        return appointmentMapper.selectList(wrapper).stream()
                .collect(Collectors.toMap(Appointment::getAppointmentId, item -> item, (first, second) -> first));
    }

    private Map<Long, Appointment> latestAppointmentByPatient(List<Appointment> appointments) {
        if (appointments == null || appointments.isEmpty()) {
            return Collections.emptyMap();
        }
        return appointments.stream()
                .filter(item -> item.getPatientId() != null)
                .sorted(Comparator.comparing(Appointment::getBookedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toMap(Appointment::getPatientId, item -> item, (first, second) -> first));
    }

    private LocalDateTime firstTime(LocalDateTime primary, LocalDateTime fallback) {
        return primary != null ? primary : fallback;
    }
    
    private String getTypeName(String type) {
        return switch (type) {
            case "REGISTRATION" -> "挂号费";
            case "EXAMINATION" -> "检查检验费";
            case "DRUG" -> "药品费";
            default -> type;
        };
    }
    
    private String getMethodName(String method) {
        if (method == null) return "";
        return switch (method) {
            case "CASH" -> "现金";
            case "CARD" -> "银行卡";
            case "WECHAT" -> "微信";
            case "ALIPAY" -> "支付宝";
            case "MEDICAL" -> "医保卡";
            default -> method;
        };
    }

}
