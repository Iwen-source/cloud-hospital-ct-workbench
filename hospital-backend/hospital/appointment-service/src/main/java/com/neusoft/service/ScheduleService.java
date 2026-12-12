package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.api.dto.DepartmentDTO;
import com.neusoft.api.dto.DoctorDTO;
import com.neusoft.api.feign.AuthServiceFeignClient;
import com.neusoft.dto.ScheduleCreateRequest;
import com.neusoft.dto.ScheduleUpdateRequest;
import com.neusoft.entity.Schedule;
import com.neusoft.entity.RegistLevel;
import com.neusoft.mapper.RegistLevelMapper;
import com.neusoft.mapper.ScheduleMapper;
import com.neusoft.vo.ScheduleVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ScheduleService {
    
    @Autowired
    private ScheduleMapper scheduleMapper;
    
    @Autowired
    private AuthServiceFeignClient authServiceFeignClient;

    @Autowired
    private RegistLevelMapper registLevelMapper;
    
    @Autowired
    private QuotaService quotaService;
    
    /**
     * 批量创建排班（按日期范围 + 出诊星期生成）
     */
    @Transactional
    public Map<String, Object> createSchedule(ScheduleCreateRequest request) {
        LocalDate start = LocalDate.parse(request.getStartDate(), DateTimeFormatter.ISO_LOCAL_DATE);
        LocalDate end = LocalDate.parse(request.getEndDate(), DateTimeFormatter.ISO_LOCAL_DATE);

        if (start.isAfter(end)) {
            throw new RuntimeException("开始日期不能晚于结束日期");
        }

        Set<Integer> weekDaySet = parseWeekDays(request.getWeekDays());
        String timeSlot = request.getTimeSlot();
        int totalQuota = request.getTotalQuota();

        String doctorName;
        String deptName;
        try {
            log.info("发起Feign调用获取医生信息, doctorId={}", request.getDoctorId());
            DoctorDTO doctor = authServiceFeignClient.getDoctorById(request.getDoctorId());
            log.info("Feign返回结果: {}", doctor);

            doctorName = (doctor != null && doctor.getDoctorName() != null)
                    ? doctor.getDoctorName() : "医生" + request.getDoctorId();
            deptName = (doctor != null && doctor.getDeptName() != null)
                    ? doctor.getDeptName() : "科室" + request.getDeptId();
        } catch (Exception e) {
            log.error("Feign调用失败, doctorId={}, 异常: {}", request.getDoctorId(), e.toString());
            doctorName = "医生" + request.getDoctorId();
            deptName = "科室" + request.getDeptId();
        }
        log.info("最终doctorName={}, deptName={}", doctorName, deptName);
        int totalDays = 0;
        int createdCount = 0;
        int skippedCount = 0;
        List<Map<String, Object>> createdList = new ArrayList<>();

        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            DayOfWeek dow = date.getDayOfWeek();
            int dowValue = dow.getValue();

            if (!weekDaySet.contains(dowValue)) {
                continue;
            }

            totalDays++;

            boolean exists = scheduleMapper.selectCount(
                    new LambdaQueryWrapper<Schedule>()
                            .eq(Schedule::getDoctorId, request.getDoctorId())
                            .eq(Schedule::getWorkDate, date)
                            .eq(Schedule::getTimeSlot, timeSlot)
            ) > 0;

            if (exists) {
                skippedCount++;
                continue;
            }

            Schedule schedule = new Schedule();
            schedule.setDoctorId(request.getDoctorId());
            schedule.setDeptId(request.getDeptId());
            schedule.setDoctorName(doctorName);
            schedule.setDeptName(deptName);
            schedule.setWorkDate(date);
            schedule.setTimeSlot(timeSlot);
            schedule.setTotalQuota(totalQuota);
            schedule.setRemainQuota(totalQuota);
            schedule.setStatus("ACTIVE");
            schedule.setRegistLevelId(request.getRegistLevelId());
            scheduleMapper.insert(schedule);

            quotaService.initQuota(schedule.getScheduleId(), totalQuota);

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("scheduleId", schedule.getScheduleId());
            item.put("workDate", date.toString());
            item.put("weekDay", dow.getDisplayName(TextStyle.FULL, Locale.CHINESE));
            item.put("timeSlot", timeSlot);
            item.put("totalQuota", totalQuota);
            createdList.add(item);

            createdCount++;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalDays", totalDays);
        result.put("createdCount", createdCount);
        result.put("skippedCount", skippedCount);
        result.put("schedules", createdList);

        return result;
    }

    private Set<Integer> parseWeekDays(String weekDays) {
        if (weekDays == null || weekDays.isBlank()) {
            return new HashSet<>(Arrays.asList(1, 2, 3, 4, 5, 6, 7));
        }
        return Arrays.stream(weekDays.split(","))
                .map(String::trim)
                .map(Integer::parseInt)
                .collect(Collectors.toSet());
    }
    
    public List<ScheduleVO> listSchedulesVO() {
        LambdaQueryWrapper<Schedule> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(Schedule::getWorkDate);
        List<Schedule> schedules = scheduleMapper.selectList(wrapper);
        
        return schedules.stream().map(this::convertToVO).collect(Collectors.toList());
    }
    
    private ScheduleVO convertToVO(Schedule schedule) {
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
        try {
            DoctorDTO doctor = authServiceFeignClient.getDoctorById(schedule.getDoctorId());
            if (doctor != null) {
                vo.setDoctorTitle(doctor.getTitle());
            } else {
                vo.setDoctorTitle("医师");
            }
        } catch (Exception e) {
            log.warn("获取医生职称失败, doctorId={}, 使用默认值", schedule.getDoctorId(), e);
            vo.setDoctorTitle("医师");
        }
        vo.setDeptId(schedule.getDeptId());
        vo.setDeptName(schedule.getDeptName());
        vo.setRegistLevelId(schedule.getRegistLevelId());

        if (schedule.getRegistLevelId() != null) {
            RegistLevel level = registLevelMapper.selectById(schedule.getRegistLevelId());
            if (level != null) {
                vo.setRegistName(level.getRegistName());
                vo.setRegistFee(level.getRegistFee());
            }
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
        return vo;
    }
    
    private String getTimeSlotDesc(String timeSlot) {
        return switch (timeSlot) {
            case "MORNING" -> "上午";
            case "AFTERNOON" -> "下午";
            case "EVENING" -> "晚上";
            default -> timeSlot;
        };
    }
    
    @Transactional
    public void deleteSchedule(Long scheduleId) {
        Schedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null) {
            throw new RuntimeException("排班不存在");
        }
        scheduleMapper.deleteById(scheduleId);
    }
    
    @Transactional
    public void updateSchedule(Long scheduleId, ScheduleUpdateRequest request) {
        Schedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null) {
            throw new RuntimeException("排班不存在");
        }
        
        if (request.getDoctorId() != null) {
            schedule.setDoctorId(request.getDoctorId());
        }
        if (request.getDeptId() != null) {
            schedule.setDeptId(request.getDeptId());
        }
        if (request.getWorkDate() != null) {
            schedule.setWorkDate(LocalDate.parse(request.getWorkDate(), DateTimeFormatter.ISO_LOCAL_DATE));
        }
        if (request.getTimeSlot() != null) {
            schedule.setTimeSlot(request.getTimeSlot());
        }
        if (request.getStatus() != null) {
            schedule.setStatus(request.getStatus());
        }
        if (request.getTotalQuota() != null) {
            schedule.setTotalQuota(request.getTotalQuota());
        }
        
        scheduleMapper.updateById(schedule);
    }

    public List<DoctorDTO> listDoctors() {
        try {
            return authServiceFeignClient.listDoctors();
        } catch (Exception e) {
            log.warn("获取医生列表失败, 使用空列表", e);
            return Collections.emptyList();
        }
    }

    public List<DepartmentDTO> listDepartments() {
        try {
            return authServiceFeignClient.listDepartments();
        } catch (Exception e) {
            log.warn("获取科室列表失败, 使用空列表", e);
            return Collections.emptyList();
        }
    }
}
