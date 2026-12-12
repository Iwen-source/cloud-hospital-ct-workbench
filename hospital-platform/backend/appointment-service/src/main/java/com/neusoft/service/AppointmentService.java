package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.neusoft.api.dto.DepartmentDTO;
import com.neusoft.api.dto.DoctorDTO;
import com.neusoft.api.dto.PatientDTO;
import com.neusoft.api.feign.AuthServiceFeignClient;
import com.neusoft.dto.AvailableScheduleQuery;
import com.neusoft.dto.BookingRequest;
import com.neusoft.entity.Appointment;
import com.neusoft.entity.RegistLevel;
import com.neusoft.entity.Schedule;
import com.neusoft.entity.Settlement;
import com.neusoft.entity.WaitingQueue;
import com.neusoft.mapper.AppointmentMapper;
import com.neusoft.mapper.RegistLevelMapper;
import com.neusoft.mapper.ScheduleMapper;
import com.neusoft.mapper.SettlementMapper;
import com.neusoft.mapper.WaitingQueueMapper;
import com.neusoft.vo.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AppointmentService {
    
    @Autowired
    private AppointmentMapper appointmentMapper;
    
    @Autowired
    private ScheduleMapper scheduleMapper;

    @Autowired
    private RegistLevelMapper registLevelMapper;
    
    @Autowired
    private WaitingQueueMapper waitingQueueMapper;
    
    @Autowired
    private AuthServiceFeignClient authServiceFeignClient;
    
    @Autowired
    private QuotaService quotaService;

    @Autowired
    private SettlementMapper settlementMapper;

    @Value("${booking.advance-days:7}")
    private int advanceDays;
    
    /**
     * 患者挂号
     */
    @Transactional
    public Map<String, Object> bookAppointment(BookingRequest request) {
        // 查询排班
        Schedule schedule = scheduleMapper.selectById(request.getScheduleId());
        if (schedule == null) {
            throw new RuntimeException("排班不存在");
        }
        
        // 检查排班状态
        if ("CANCELLED".equals(schedule.getStatus())) {
            throw new RuntimeException("排班已取消");
        }
        
        // 以数据库剩余号源为准做原子扣减，避免页面展示值与缓存值不一致
        schedule = deductScheduleQuota(schedule.getScheduleId());
        
        // 生成挂号单号
        String appointmentNo = generateAppointmentNo();
        
        // 计算就诊序号
        Integer visitNumber = calculateVisitNumber(request.getScheduleId());
        
        // 创建挂号记录
        Appointment appointment = new Appointment();
        appointment.setPatientId(request.getPatientId());
        // 通过 OpenFeign 从 auth-service 获取患者姓名
        appointment.setPatientName(getPatientName(request.getPatientId()));
        appointment.setScheduleId(request.getScheduleId());
        appointment.setDoctorName(schedule.getDoctorName());
        appointment.setDeptName(schedule.getDeptName());
        appointment.setAppointmentNo(appointmentNo);
        appointment.setVisitNumber(visitNumber);
        appointment.setStatus("WAITING");
        appointment.setSourceType("ONLINE");
        appointment.setWorkDate(schedule.getWorkDate());
        appointment.setCaseNumber(generateCaseNumber(request.getPatientId()));
        appointment.setRegistLevelId(request.getRegistLevelId());
        appointment.setSettleCategoryId(request.getSettleCategoryId());
        appointment.setIsBook(request.getIsBook());
        appointment.setRegistMethod(request.getRegistMethod());
        appointmentMapper.insert(appointment);
        
        syncQuotaQuietly(schedule);
        
        // 创建叫号队列记录
        WaitingQueue queue = new WaitingQueue();
        queue.setAppointmentId(appointment.getAppointmentId());
        queue.setPatientId(request.getPatientId());
        queue.setPatientName(appointment.getPatientName());
        queue.setScheduleId(request.getScheduleId());
        queue.setQueueNumber(visitNumber);
        queue.setStatus("WAITING");
        queue.setWorkDate(schedule.getWorkDate());
        waitingQueueMapper.insert(queue);

        // 自动创建挂号费结算记录
        if (schedule.getRegistLevelId() != null) {
            RegistLevel level = registLevelMapper.selectById(schedule.getRegistLevelId());
            if (level != null && level.getRegistFee() != null && level.getRegistFee().compareTo(java.math.BigDecimal.ZERO) > 0) {
                Settlement settlement = new Settlement();
                settlement.setAppointmentId(appointment.getAppointmentId());
                settlement.setPatientId(appointment.getPatientId());
                settlement.setSettlementType("REGISTRATION");
                settlement.setAmount(level.getRegistFee());
                settlement.setStatus("PAID");
                settlement.setSettlementTime(java.time.LocalDateTime.now());
                settlementMapper.insert(settlement);

                appointment.setRegistMoney(level.getRegistFee());
                appointmentMapper.updateById(appointment);
            }
        }
        
        // 返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("appointment_id", appointment.getAppointmentId());
        result.put("patient_name", appointment.getPatientName());
        result.put("doctor_name", schedule.getDoctorName());
        result.put("dept_name", schedule.getDeptName());
        result.put("schedule_date", schedule.getWorkDate().toString());
        result.put("time_period", getTimeSlotDesc(schedule.getTimeSlot()));
        if (schedule.getRegistLevelId() != null) {
            RegistLevel level = registLevelMapper.selectById(schedule.getRegistLevelId());
            if (level != null) {
                result.put("registLevelName", level.getRegistName());
                result.put("registMoney", level.getRegistFee());
            }
        }
        
        return result;
    }
    
    /**
     * 查询患者挂号记录
     */
    public List<Appointment> listAppointments(Long patientId) {
        LambdaQueryWrapper<Appointment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Appointment::getPatientId, patientId);
        wrapper.orderByDesc(Appointment::getBookedAt);
        return appointmentMapper.selectList(wrapper);
    }
    
    /**
     * 查询可挂号的排班列表（今天 ~ 今天+advanceDays），只显示门诊医生
     */
    public List<ScheduleVO> listAvailableSchedules() {
        LocalDate today = LocalDate.now();
        LocalDate maxDate = today.plusDays(advanceDays);

        // 获取门诊医生ID列表
        List<Long> outpatientDoctorIds = getOutpatientDoctorIds();

        LambdaQueryWrapper<Schedule> wrapper = new LambdaQueryWrapper<>();
        wrapper.between(Schedule::getWorkDate, today, maxDate);
        wrapper.in(Schedule::getStatus, "ACTIVE", "FULL");
        wrapper.gt(Schedule::getRemainQuota, 0);
        if (!outpatientDoctorIds.isEmpty()) {
            wrapper.in(Schedule::getDoctorId, outpatientDoctorIds);
        }
        wrapper.orderByAsc(Schedule::getWorkDate);
        List<Schedule> schedules = scheduleMapper.selectList(wrapper);

        return schedules.stream().map(this::convertScheduleToVO).collect(Collectors.toList());
    }

    /**
     * 查询可挂号排班分页。筛选、排序、分页均在数据库侧完成。
     */
    public Map<String, Object> listAvailableSchedulesPage(AvailableScheduleQuery query) {
        AvailableScheduleQuery safeQuery = normalizeAvailableScheduleQuery(query);
        LocalDate today = LocalDate.now();
        LocalDate maxDate = today.plusDays(advanceDays);
        LocalDate scheduleDate = parseScheduleDate(safeQuery.getScheduleDate());
        List<DoctorDTO> outpatientDoctors = getOutpatientDoctors();
        List<Long> outpatientDoctorIds = outpatientDoctors.stream()
            .map(DoctorDTO::getDoctorId)
            .filter(Objects::nonNull)
            .collect(Collectors.toList());

        long total = scheduleMapper.countAvailableSchedules(
            today,
            maxDate,
            outpatientDoctorIds,
            safeQuery.getDepartmentId(),
            safeQuery.getDoctorId(),
            scheduleDate
        );
        int totalPages = total == 0 ? 0 : (int) Math.ceil(total / (double) safeQuery.getSize());
        if (totalPages > 0 && safeQuery.getPage() > totalPages) {
            safeQuery.setPage(totalPages);
        }
        long offset = (long) (safeQuery.getPage() - 1) * safeQuery.getSize();
        String orderBy = resolveScheduleOrderBy(safeQuery.getSortBy(), safeQuery.getSortOrder());

        List<ScheduleVO> content = total == 0
            ? List.of()
            : scheduleMapper.selectAvailableSchedulesPage(
                today,
                maxDate,
                outpatientDoctorIds,
                safeQuery.getDepartmentId(),
                safeQuery.getDoctorId(),
                scheduleDate,
                orderBy,
                safeQuery.getSize(),
                offset
            );
        fillDoctorTitles(content, outpatientDoctors);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("content", content);
        result.put("total", total);
        result.put("page", safeQuery.getPage());
        result.put("size", safeQuery.getSize());
        result.put("totalPages", totalPages);
        result.put("sortBy", normalizeSortBy(safeQuery.getSortBy()));
        result.put("sortOrder", normalizeSortOrder(safeQuery.getSortOrder()));
        result.put("departments", buildAvailableDepartments(today, maxDate, outpatientDoctorIds));
        result.put("doctors", buildAvailableDoctors(today, maxDate, outpatientDoctorIds, outpatientDoctors));
        return result;
    }

    private AvailableScheduleQuery normalizeAvailableScheduleQuery(AvailableScheduleQuery query) {
        AvailableScheduleQuery safe = query == null ? new AvailableScheduleQuery() : query;
        int page = safe.getPage() == null ? 1 : safe.getPage();
        int size = safe.getSize() == null ? 20 : safe.getSize();
        safe.setPage(Math.max(1, page));
        safe.setSize(Math.min(100, Math.max(1, size)));
        safe.setSortBy(normalizeSortBy(safe.getSortBy()));
        safe.setSortOrder(normalizeSortOrder(safe.getSortOrder()));
        return safe;
    }

    private String normalizeSortBy(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "date";
        }
        return switch (sortBy) {
            case "date", "fee", "level", "remainingQuota" -> sortBy;
            default -> "date";
        };
    }

    private String normalizeSortOrder(String sortOrder) {
        return "desc".equalsIgnoreCase(sortOrder) ? "desc" : "asc";
    }

    private String resolveScheduleOrderBy(String sortBy, String sortOrder) {
        String direction = "desc".equalsIgnoreCase(sortOrder) ? "DESC" : "ASC";
        return switch (normalizeSortBy(sortBy)) {
            case "fee" -> "rl.regist_fee " + direction + " NULLS LAST, s.work_date ASC, " + timeSlotOrder("ASC") + ", s.schedule_id ASC";
            case "level" -> "COALESCE(rl.sequence_no, 9999) " + direction + ", s.work_date ASC, " + timeSlotOrder("ASC") + ", s.schedule_id ASC";
            case "remainingQuota" -> "s.remain_quota " + direction + ", s.work_date ASC, " + timeSlotOrder("ASC") + ", s.schedule_id ASC";
            default -> "s.work_date " + direction + ", " + timeSlotOrder("ASC") + ", s.schedule_id ASC";
        };
    }

    private String timeSlotOrder(String direction) {
        return "CASE s.time_slot WHEN 'MORNING' THEN 1 WHEN 'AFTERNOON' THEN 2 WHEN 'EVENING' THEN 3 ELSE 9 END " + direction;
    }

    private LocalDate parseScheduleDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private List<DoctorDTO> getOutpatientDoctors() {
        try {
            List<DoctorDTO> doctors = authServiceFeignClient.listDoctorsByType("OUTPATIENT");
            return doctors == null ? List.of() : doctors;
        } catch (Exception e) {
            log.warn("获取门诊医生列表失败", e);
            return List.of();
        }
    }

    private void fillDoctorTitles(List<ScheduleVO> schedules, List<DoctorDTO> outpatientDoctors) {
        Map<Long, String> titleMap = outpatientDoctors.stream()
            .filter(item -> item.getDoctorId() != null)
            .collect(Collectors.toMap(DoctorDTO::getDoctorId, doctor -> {
                String title = doctor.getTitle();
                return title == null || title.isBlank() ? "医师" : title;
            }, (left, right) -> left));
        for (ScheduleVO schedule : schedules) {
            schedule.setDoctorTitle(titleMap.getOrDefault(schedule.getDoctorId(), "医师"));
            if (schedule.getDeptParentName() == null || schedule.getDeptParentName().isBlank()) {
                schedule.setDeptParentName(schedule.getDeptName());
            }
        }
    }

    private List<Map<String, Object>> buildAvailableDepartments(LocalDate startDate, LocalDate endDate, List<Long> outpatientDoctorIds) {
        LambdaQueryWrapper<Schedule> wrapper = baseAvailableScheduleWrapper(startDate, endDate, outpatientDoctorIds);
        wrapper.select(Schedule::getDeptId, Schedule::getDeptName);
        wrapper.orderByAsc(Schedule::getDeptName).orderByAsc(Schedule::getDeptId);
        Map<Long, Map<String, Object>> departments = new LinkedHashMap<>();
        for (Schedule schedule : scheduleMapper.selectList(wrapper)) {
            departments.computeIfAbsent(schedule.getDeptId(), deptId -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("deptId", String.valueOf(deptId));
                item.put("deptName", schedule.getDeptName());
                item.put("children", List.of());
                return item;
            });
        }
        return new ArrayList<>(departments.values());
    }

    private List<Map<String, Object>> buildAvailableDoctors(
        LocalDate startDate,
        LocalDate endDate,
        List<Long> outpatientDoctorIds,
        List<DoctorDTO> outpatientDoctors
    ) {
        LambdaQueryWrapper<Schedule> wrapper = baseAvailableScheduleWrapper(startDate, endDate, outpatientDoctorIds);
        wrapper.select(Schedule::getDoctorId, Schedule::getDoctorName, Schedule::getDeptId);
        wrapper.orderByAsc(Schedule::getDoctorName).orderByAsc(Schedule::getDoctorId);
        Map<Long, String> titleMap = outpatientDoctors.stream()
            .filter(item -> item.getDoctorId() != null)
            .collect(Collectors.toMap(DoctorDTO::getDoctorId, doctor -> {
                String title = doctor.getTitle();
                return title == null || title.isBlank() ? "医师" : title;
            }, (left, right) -> left));
        Map<Long, Map<String, Object>> doctors = new LinkedHashMap<>();
        for (Schedule schedule : scheduleMapper.selectList(wrapper)) {
            doctors.computeIfAbsent(schedule.getDoctorId(), doctorId -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("doctorId", String.valueOf(doctorId));
                item.put("doctorName", schedule.getDoctorName());
                item.put("title", titleMap.getOrDefault(doctorId, "医师"));
                item.put("deptId", String.valueOf(schedule.getDeptId()));
                return item;
            });
        }
        return new ArrayList<>(doctors.values());
    }

    private LambdaQueryWrapper<Schedule> baseAvailableScheduleWrapper(LocalDate startDate, LocalDate endDate, List<Long> outpatientDoctorIds) {
        LambdaQueryWrapper<Schedule> wrapper = new LambdaQueryWrapper<>();
        wrapper.between(Schedule::getWorkDate, startDate, endDate);
        wrapper.in(Schedule::getStatus, "ACTIVE", "FULL");
        wrapper.gt(Schedule::getRemainQuota, 0);
        if (!outpatientDoctorIds.isEmpty()) {
            wrapper.in(Schedule::getDoctorId, outpatientDoctorIds);
        }
        return wrapper;
    }

    /**
     * 获取门诊医生ID列表
     */
    private List<Long> getOutpatientDoctorIds() {
        return getOutpatientDoctors().stream()
            .map(DoctorDTO::getDoctorId)
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
    }

    /**
     * 将Schedule转换为ScheduleVO（含远程调用获取医生职称、科室信息）
     */
    private ScheduleVO convertScheduleToVO(Schedule schedule) {
        ScheduleVO vo = new ScheduleVO();
        vo.setScheduleId(schedule.getScheduleId());
        vo.setWorkDate(schedule.getWorkDate().toString());
        vo.setTimeSlot(schedule.getTimeSlot());
        vo.setTimeSlotDesc(getTimeSlotDesc(schedule.getTimeSlot()));
        vo.setTotalQuota(schedule.getTotalQuota());
        vo.setRemainQuota(schedule.getRemainQuota());
        vo.setStatus(schedule.getStatus());
        vo.setDoctorId(schedule.getDoctorId());
        vo.setDoctorName(schedule.getDoctorName());
        vo.setDeptId(schedule.getDeptId());
        vo.setDeptName(schedule.getDeptName());

        try {
            DoctorDTO doctor = authServiceFeignClient.getDoctorById(schedule.getDoctorId());
            if (doctor != null) {
                vo.setDoctorTitle(doctor.getTitle());
            } else {
                vo.setDoctorTitle("医师");
            }
        } catch (Exception e) {
            log.warn("获取医生职称失败, doctorId={}", schedule.getDoctorId(), e);
            vo.setDoctorTitle("医师");
        }

        try {
            DepartmentDTO dept = authServiceFeignClient.getDepartmentById(schedule.getDeptId());
            if (dept != null) {
                vo.setDeptParentName(dept.getDeptName());
            } else {
                vo.setDeptParentName(schedule.getDeptName());
            }
        } catch (Exception e) {
            log.warn("获取科室信息失败, deptId={}, 使用默认值", schedule.getDeptId(), e);
            vo.setDeptParentName(schedule.getDeptName());
        }

        // 查询挂号级别信息
        vo.setRegistLevelId(schedule.getRegistLevelId());
        if (schedule.getRegistLevelId() != null) {
            RegistLevel level = registLevelMapper.selectById(schedule.getRegistLevelId());
            if (level != null) {
                vo.setRegistName(level.getRegistName());
                vo.setRegistFee(level.getRegistFee());
            }
        }

        return vo;
    }
    
    /**
     * 取消挂号
     */
    @Transactional
    public Map<String, Object> cancelAppointment(Long appointmentId) {
        Appointment appointment = appointmentMapper.selectById(appointmentId);
        if (appointment == null) {
            throw new RuntimeException("挂号记录不存在");
        }
        
        if ("CANCELLED".equals(appointment.getStatus())) {
            throw new RuntimeException("挂号已取消");
        }
        
        // 更新挂号状态
        appointment.setStatus("CANCELLED");
        appointment.setCancelledAt(LocalDateTime.now());
        appointmentMapper.updateById(appointment);
        
        // 恢复排班号源（Redis + 数据库）
        Schedule schedule = scheduleMapper.selectById(appointment.getScheduleId());
        if (schedule != null) {
            restoreScheduleQuota(schedule.getScheduleId());
            schedule = scheduleMapper.selectById(appointment.getScheduleId());
            syncQuotaQuietly(schedule);
        }
        
        // 更新叫号队列状态
        LambdaQueryWrapper<WaitingQueue> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WaitingQueue::getAppointmentId, appointmentId);
        WaitingQueue queue = waitingQueueMapper.selectOne(wrapper);
        if (queue != null) {
            queue.setStatus("SKIP");
            waitingQueueMapper.updateById(queue);
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("appointmentId", appointmentId);
        result.put("status", "CANCELLED");
        result.put("cancelledAt", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        
        return result;
    }
    
    /**
     * 医生查看待诊列表
     */
    public List<Map<String, Object>> listWaitingPatients(Long doctorId) {
        // 查询该医生的待诊患者
        LambdaQueryWrapper<Appointment> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(Appointment::getStatus, "WAITING", "DOCTORING");
        // TODO: 需要通过schedule表关联查询医生ID
        wrapper.orderByAsc(Appointment::getVisitNumber);
        
        List<Appointment> appointments = appointmentMapper.selectList(wrapper);
        
        // 转换为返回格式
        return appointments.stream().map(appointment -> {
            Map<String, Object> map = new HashMap<>();
            map.put("appointmentId", appointment.getAppointmentId());
            map.put("patientId", appointment.getPatientId());
            map.put("scheduleId", appointment.getScheduleId());
            map.put("workDate", appointment.getWorkDate() != null ? appointment.getWorkDate().toString() : null);
            map.put("patientName", appointment.getPatientName());
            enrichPatientMap(map, appointment.getPatientId());
            map.put("visitNumber", appointment.getVisitNumber());
            map.put("status", appointment.getStatus());
            map.put("sourceType", appointment.getSourceType());
            return map;
        }).toList();
    }

    /**
     * 医生查看所有患者记录（所有状态）
     */
    public List<Map<String, Object>> listAllPatients(Long doctorId) {
        LambdaQueryWrapper<Schedule> scheduleWrapper = new LambdaQueryWrapper<>();
        scheduleWrapper.eq(Schedule::getDoctorId, doctorId);
        List<Long> scheduleIds = scheduleMapper.selectList(scheduleWrapper)
                .stream()
                .map(Schedule::getScheduleId)
                .collect(Collectors.toList());

        if (scheduleIds.isEmpty()) {
            return List.of();
        }

        LambdaQueryWrapper<Appointment> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(Appointment::getScheduleId, scheduleIds);
        wrapper.orderByDesc(Appointment::getBookedAt);
        List<Appointment> appointments = appointmentMapper.selectList(wrapper);

        return appointments.stream().map(appointment -> {
            Map<String, Object> map = new HashMap<>();
            map.put("appointmentId", appointment.getAppointmentId());
            map.put("patientId", appointment.getPatientId());
            map.put("patientName", appointment.getPatientName());
            enrichPatientMap(map, appointment.getPatientId());
            map.put("scheduleId", appointment.getScheduleId());
            map.put("workDate", appointment.getWorkDate() != null ? appointment.getWorkDate().toString() : null);
            map.put("visitNumber", appointment.getVisitNumber());
            map.put("status", appointment.getStatus());
            map.put("sourceType", appointment.getSourceType());
            map.put("bookedAt", appointment.getBookedAt() != null ?
                    appointment.getBookedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
            return map;
        }).toList();
    }
    
    /**
     * 医生线下挂号（简化窗口流程：身份证+姓名，无需patientId）
     */
    @Transactional
    public Map<String, Object> walkInBooking(BookingRequest request) {
        // 1. 通过身份证号查找已有患者
        Long patientId;
        String patientName;

        if (request.getPatientId() != null) {
            // 优先使用传入的 patientId（兼容旧逻辑）
            patientId = request.getPatientId();
            patientName = getPatientName(patientId);
        } else if (request.getIdCardNo() != null && !request.getIdCardNo().isBlank()) {
            // 通过身份证号查找或自动创建患者
            java.util.Map<String, String> body = new java.util.HashMap<>();
            body.put("idCardNo", request.getIdCardNo());
            body.put("patientName", request.getPatientName());
            PatientDTO patient = authServiceFeignClient.findOrCreatePatient(body);
            patientId = patient.getPatientId();
            patientName = patient.getPatientName();
        } else {
            throw new RuntimeException("请提供患者ID或身份证号");
        }

        Schedule schedule = scheduleMapper.selectById(request.getScheduleId());
        if (schedule == null) {
            throw new RuntimeException("排班不存在");
        }

        if ("CANCELLED".equals(schedule.getStatus())) {
            throw new RuntimeException("排班已取消");
        }

        schedule = deductScheduleQuota(schedule.getScheduleId());

        String appointmentNo = generateAppointmentNo();
        Integer visitNumber = calculateVisitNumber(request.getScheduleId());

        Appointment appointment = new Appointment();
        appointment.setPatientId(patientId);
        appointment.setPatientName(patientName);
        appointment.setScheduleId(request.getScheduleId());
        appointment.setDoctorName(schedule.getDoctorName());
        appointment.setDeptName(schedule.getDeptName());
        appointment.setAppointmentNo(appointmentNo);
        appointment.setVisitNumber(visitNumber);
        appointment.setStatus("WAITING");
        appointment.setSourceType("WALK_IN");
        appointment.setWorkDate(schedule.getWorkDate());
        appointment.setCaseNumber(generateCaseNumber(patientId));
        appointment.setRegistLevelId(request.getRegistLevelId());
        appointment.setSettleCategoryId(request.getSettleCategoryId());
        appointment.setIsBook(request.getIsBook());
        appointment.setRegistMethod(request.getRegistMethod());
        appointmentMapper.insert(appointment);

        syncQuotaQuietly(schedule);

        WaitingQueue queue = new WaitingQueue();
        queue.setAppointmentId(appointment.getAppointmentId());
        queue.setPatientId(patientId);
        queue.setPatientName(patientName);
        queue.setScheduleId(request.getScheduleId());
        queue.setQueueNumber(visitNumber);
        queue.setStatus("WAITING");
        queue.setWorkDate(schedule.getWorkDate());
        waitingQueueMapper.insert(queue);

        // 自动创建挂号费结算记录
        if (schedule.getRegistLevelId() != null) {
            RegistLevel level = registLevelMapper.selectById(schedule.getRegistLevelId());
            if (level != null && level.getRegistFee() != null && level.getRegistFee().compareTo(java.math.BigDecimal.ZERO) > 0) {
                Settlement settlement = new Settlement();
                settlement.setAppointmentId(appointment.getAppointmentId());
                settlement.setPatientId(patientId);
                settlement.setSettlementType("REGISTRATION");
                settlement.setAmount(level.getRegistFee());
                settlement.setStatus("PAID");
                settlement.setSettlementTime(java.time.LocalDateTime.now());
                settlementMapper.insert(settlement);

                appointment.setRegistMoney(level.getRegistFee());
                appointmentMapper.updateById(appointment);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("appointmentId", appointment.getAppointmentId());
        result.put("patientName", patientName);
        result.put("doctorName", schedule.getDoctorName());
        result.put("deptName", schedule.getDeptName());
        result.put("queueNo", visitNumber);
        result.put("scheduleDate", schedule.getWorkDate().toString());

        return result;
    }
    
    /**
     * 生成挂号单号
     */
    private String generateAppointmentNo() {
        String dateStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long timestamp = System.currentTimeMillis() % 10000;
        return dateStr + String.format("%04d", timestamp);
    }
    
    /**
     * 计算就诊序号
     */
    private Integer calculateVisitNumber(Long scheduleId) {
        LambdaQueryWrapper<Appointment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Appointment::getScheduleId, scheduleId);
        wrapper.ne(Appointment::getStatus, "CANCELLED");
        Long count = appointmentMapper.selectCount(wrapper);
        return count.intValue() + 1;
    }
    
    /**
     * 时段描述转换
     */
    private String getTimeSlotDesc(String timeSlot) {
        return switch (timeSlot) {
            case "MORNING" -> "上午";
            case "AFTERNOON" -> "下午";
            case "EVENING" -> "晚上";
            default -> timeSlot;
        };
    }

    private String generateCaseNumber(Long patientId) {
        String dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        return "C" + dateStr + String.format("%04d", patientId % 10000);
    }

    
    /**
     * 通过 OpenFeign 获取患者姓名（带降级处理）
     */
    private String getPatientName(Long patientId) {
        try {
            PatientDTO patient = authServiceFeignClient.getPatientById(patientId);
            if (patient != null) {
                return patient.getPatientName();
            }
        } catch (Exception e) {
            log.warn("获取患者姓名失败, patientId={}, 使用默认值", patientId, e);
        }
        return "患者" + patientId;
    }
    
    /**
     * 患者挂号（返回VO）
     */
    @Transactional
    public BookingResponseVO bookAppointmentVO(BookingRequest request) {
        Map<String, Object> result = bookAppointment(request);
        
        BookingResponseVO vo = new BookingResponseVO();
        vo.setAppointmentId((Long) result.get("appointment_id"));
        vo.setPatientName((String) result.get("patient_name"));
        vo.setDoctorName((String) result.get("doctor_name"));
        vo.setDeptName((String) result.get("dept_name"));
        vo.setScheduleDate((String) result.get("schedule_date"));
        vo.setTimePeriod((String) result.get("time_period"));
        
        return vo;
    }
    
    /**
     * 查询患者挂号记录（返回VO）
     */
    public List<AppointmentVO> listAppointmentsVO(Long patientId) {
        List<Appointment> appointments = listAppointments(patientId);
        return appointments.stream().map(this::convertToAppointmentVO).collect(Collectors.toList());
    }
    
    /**
     * 将Appointment实体转换为AppointmentVO
     */
    private AppointmentVO convertToAppointmentVO(Appointment appointment) {
        AppointmentVO vo = new AppointmentVO();
        vo.setAppointmentId(appointment.getAppointmentId());
        vo.setAppointmentNo(appointment.getAppointmentNo());
        vo.setDoctorName(appointment.getDoctorName());
        vo.setDeptName(appointment.getDeptName());
        vo.setWorkDate(appointment.getWorkDate() != null ? appointment.getWorkDate().toString() : null);
        vo.setStatus(appointment.getStatus());
        vo.setVisitNumber(appointment.getVisitNumber());
        vo.setCaseNumber(appointment.getCaseNumber());
        vo.setRegistMethod(appointment.getRegistMethod());
        vo.setRegistMoney(appointment.getRegistMoney());
        vo.setBookedAt(appointment.getBookedAt() != null ? 
                appointment.getBookedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
        vo.setCancelledAt(appointment.getCancelledAt() != null ? 
                appointment.getCancelledAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
        vo.setSourceType(appointment.getSourceType());

        // 查询挂号级别名称
        if (appointment.getRegistLevelId() != null) {
            RegistLevel level = registLevelMapper.selectById(appointment.getRegistLevelId());
            if (level != null) {
                vo.setRegistLevelName(level.getRegistName());
            }
        }

        return vo;
    }
    
    /**
     * 取消挂号（返回VO）
     */
    @Transactional
    public CancelAppointmentVO cancelAppointmentVO(Long appointmentId) {
        Map<String, Object> result = cancelAppointment(appointmentId);
        
        CancelAppointmentVO vo = new CancelAppointmentVO();
        vo.setAppointmentId((Long) result.get("appointmentId"));
        vo.setStatus((String) result.get("status"));
        vo.setCancelledAt((String) result.get("cancelledAt"));
        // TODO: 退款信息需要后续完善
        vo.setRefundAmount(0);
        vo.setRefundStatus("PENDING");
        vo.setCancelReason("用户主动取消");
        
        return vo;
    }
    
    /**
     * 医生查看待诊列表（返回VO）
     */
    public List<WaitingPatientVO> listWaitingPatientsVO(Long doctorId) {
        List<Map<String, Object>> patients = listWaitingPatients(doctorId);
        return patients.stream().map(map -> {
            WaitingPatientVO vo = new WaitingPatientVO();
            vo.setAppointmentId((Long) map.get("appointmentId"));
            vo.setPatientId((Long) map.get("patientId"));
            vo.setScheduleId((Long) map.get("scheduleId"));
            vo.setPatientName((String) map.get("patientName"));
            vo.setGender((String) map.get("gender"));
            vo.setBirthday((String) map.get("birthday"));
            vo.setAge((Integer) map.get("age"));
            vo.setVisitNumber((Integer) map.get("visitNumber"));
            vo.setStatus((String) map.get("status"));
            vo.setSourceType((String) map.get("sourceType"));
            vo.setWorkDate((String) map.get("workDate"));
            vo.setBookedAt((String) map.get("bookedAt"));
            return vo;
        }).collect(Collectors.toList());
    }

    private void enrichPatientMap(Map<String, Object> map, Long patientId) {
        if (patientId == null) {
            return;
        }
        try {
            PatientDTO patient = authServiceFeignClient.getPatientById(patientId);
            if (patient == null) {
                return;
            }
            map.put("patientName", patient.getPatientName());
            map.put("gender", patient.getGender());
            map.put("birthday", patient.getBirthday());
            map.put("age", patient.getAge());
        } catch (Exception e) {
            log.warn("获取患者档案失败, patientId={}", patientId, e);
        }
    }
    
    /**
     * 医生线下挂号（返回VO）
     */
    @Transactional
    public WalkInResponseVO walkInBookingVO(BookingRequest request) {
        Map<String, Object> result = walkInBooking(request);
        
        WalkInResponseVO vo = new WalkInResponseVO();
        vo.setAppointmentId((Long) result.get("appointmentId"));
        vo.setPatientName((String) result.get("patientName"));
        vo.setDoctorName((String) result.get("doctorName"));
        vo.setDeptName((String) result.get("deptName"));
        vo.setQueueNo((Integer) result.get("queueNo"));
        vo.setScheduleDate((String) result.get("scheduleDate"));
        
        return vo;
    }

    private Schedule deductScheduleQuota(Long scheduleId) {
        LambdaUpdateWrapper<Schedule> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Schedule::getScheduleId, scheduleId)
                .eq(Schedule::getStatus, "ACTIVE")
                .gt(Schedule::getRemainQuota, 0)
                .setSql("remain_quota = remain_quota - 1, status = CASE WHEN remain_quota - 1 <= 0 THEN 'FULL' ELSE 'ACTIVE' END");

        int updated = scheduleMapper.update(null, updateWrapper);
        if (updated <= 0) {
            throw new RuntimeException("号源已满");
        }

        return scheduleMapper.selectById(scheduleId);
    }

    private void restoreScheduleQuota(Long scheduleId) {
        LambdaUpdateWrapper<Schedule> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Schedule::getScheduleId, scheduleId)
                .setSql("remain_quota = remain_quota + 1, status = 'ACTIVE'");
        scheduleMapper.update(null, updateWrapper);
    }

    private void syncQuotaQuietly(Schedule schedule) {
        if (schedule == null) {
            return;
        }
        try {
            quotaService.syncQuota(schedule.getScheduleId(), schedule.getRemainQuota());
        } catch (Exception e) {
            log.warn("同步号源缓存失败, scheduleId={}", schedule.getScheduleId(), e);
        }
    }
}
