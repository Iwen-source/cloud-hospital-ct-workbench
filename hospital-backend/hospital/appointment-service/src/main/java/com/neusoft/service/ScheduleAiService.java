package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.api.dto.DepartmentDTO;
import com.neusoft.api.dto.DoctorDTO;
import com.neusoft.api.feign.AuthServiceFeignClient;
import com.neusoft.api.feign.CtAiFeignClient;
import com.neusoft.entity.RegistLevel;
import com.neusoft.entity.Schedule;
import com.neusoft.mapper.RegistLevelMapper;
import com.neusoft.mapper.ScheduleMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ScheduleAiService {
    private final ScheduleMapper scheduleMapper;
    private final RegistLevelMapper registLevelMapper;
    private final AuthServiceFeignClient authServiceFeignClient;
    private final CtAiFeignClient ctAiFeignClient;
    private final QuotaService quotaService;

    public ScheduleAiService(
        ScheduleMapper scheduleMapper,
        RegistLevelMapper registLevelMapper,
        AuthServiceFeignClient authServiceFeignClient,
        CtAiFeignClient ctAiFeignClient,
        QuotaService quotaService
    ) {
        this.scheduleMapper = scheduleMapper;
        this.registLevelMapper = registLevelMapper;
        this.authServiceFeignClient = authServiceFeignClient;
        this.ctAiFeignClient = ctAiFeignClient;
        this.quotaService = quotaService;
    }

    public Map<String, Object> buildDraft(Map<String, Object> request) {
        LocalDate startDate = parseDate(request.get("startDate"), "开始日期不能为空");
        LocalDate endDate = parseDate(request.get("endDate"), "结束日期不能为空");
        if (endDate.isBefore(startDate)) {
            throw new RuntimeException("结束日期不能早于开始日期");
        }
        List<String> requestedDeptIds = stringList(request.get("deptIds"));
        int minDoctorsPerSlot = parseInt(request.get("minDoctorsPerSlot"), 1);

        List<DoctorDTO> doctors = authServiceFeignClient.listDoctors();
        if (!requestedDeptIds.isEmpty()) {
            Set<Long> deptIdSet = requestedDeptIds.stream().map(Long::parseLong).collect(Collectors.toSet());
            doctors = doctors.stream().filter(doctor -> deptIdSet.contains(doctor.getDeptId())).toList();
        }
        List<Schedule> existingSchedules = scheduleMapper.selectList(new LambdaQueryWrapper<Schedule>()
            .between(Schedule::getWorkDate, startDate, endDate)
            .orderByAsc(Schedule::getWorkDate));

        Map<Long, List<DoctorDTO>> doctorsByDept = doctors.stream().collect(Collectors.groupingBy(DoctorDTO::getDeptId));
        Map<Long, Long> workload = new LinkedHashMap<>();
        existingSchedules.forEach(item -> workload.merge(item.getDoctorId(), 1L, Long::sum));

        List<Map<String, Object>> draftSchedules = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<String> unmetDemands = new ArrayList<>();

        for (Map.Entry<Long, List<DoctorDTO>> entry : doctorsByDept.entrySet()) {
            Long deptId = entry.getKey();
            List<DoctorDTO> deptDoctors = entry.getValue();
            String deptName = deptDoctors.isEmpty() ? "" : deptDoctors.get(0).getDeptName();
            for (LocalDate current = startDate; !current.isAfter(endDate); current = current.plusDays(1)) {
                for (String timeSlot : List.of("MORNING", "AFTERNOON")) {
                    LocalDate workDate = current;
                    String slot = timeSlot;
                    long existingCount = existingSchedules.stream()
                        .filter(schedule -> schedule.getDeptId().equals(deptId))
                        .filter(schedule -> schedule.getWorkDate().equals(workDate))
                        .filter(schedule -> slot.equals(schedule.getTimeSlot()))
                        .count();
                    int needed = Math.max(0, minDoctorsPerSlot - (int) existingCount);
                    if (needed == 0) {
                        continue;
                    }

                    List<DoctorDTO> candidates = deptDoctors.stream()
                        .filter(doctor -> existingSchedules.stream().noneMatch(schedule ->
                            schedule.getDoctorId().equals(doctor.getDoctorId())
                                && schedule.getWorkDate().equals(workDate)
                                && schedule.getTimeSlot().equals(slot)))
                        .sorted(Comparator
                            .comparingLong((DoctorDTO doctor) -> workload.getOrDefault(doctor.getDoctorId(), 0L))
                            .thenComparing(DoctorDTO::getDoctorId))
                        .toList();

                    if (candidates.isEmpty()) {
                        unmetDemands.add(deptName + " " + workDate + " " + timeSlotLabel(slot) + " 无可用医生。");
                        continue;
                    }

                    int assigned = 0;
                    for (DoctorDTO candidate : candidates) {
                        if (assigned >= needed) {
                            break;
                        }
                        workload.merge(candidate.getDoctorId(), 1L, Long::sum);
                        draftSchedules.add(buildDraftItem(candidate, workDate, slot));
                        assigned++;
                    }
                    if (assigned < needed) {
                        unmetDemands.add(deptName + " " + workDate + " " + timeSlotLabel(slot) + " 仍缺少 " + (needed - assigned) + " 名医生。");
                    }
                }
            }
        }

        if (ChronoUnit.DAYS.between(startDate, endDate) >= 6) {
            warnings.add("当前周期超过 7 天时，建议管理员重点复核连续排班和晚班安排。");
        }
        if (draftSchedules.isEmpty()) {
            warnings.add("未生成新的排班草案，请检查科室筛选、医生数量或现有排班是否已覆盖。");
        }

        List<DepartmentDTO> departments = authServiceFeignClient.listDepartments();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("startDate", startDate.toString());
        payload.put("endDate", endDate.toString());
        payload.put("departments", departments);
        payload.put("draftSchedules", draftSchedules);
        payload.put("warnings", warnings);
        payload.put("unmetDemands", unmetDemands);
        payload.put("existingSchedules", existingSchedules.stream().map(this::toScheduleMap).toList());

        return enrichWithAiSummary(payload, draftSchedules, warnings, unmetDemands);
    }

    @Transactional
    public Map<String, Object> saveDraft(Map<String, Object> request) {
        List<Map<String, Object>> draftSchedules = mapList(request.get("draftSchedules"));
        String mergeMode = String.valueOf(request.getOrDefault("mergeMode", "KEEP_EXISTING")).toUpperCase(Locale.ROOT);
        int savedCount = 0;
        int skippedCount = 0;

        for (Map<String, Object> item : draftSchedules) {
            Long doctorId = Long.parseLong(String.valueOf(item.get("doctorId")));
            LocalDate workDate = LocalDate.parse(String.valueOf(item.get("workDate")));
            String timeSlot = String.valueOf(item.get("timeSlot"));
            Schedule existing = scheduleMapper.selectOne(new LambdaQueryWrapper<Schedule>()
                .eq(Schedule::getDoctorId, doctorId)
                .eq(Schedule::getWorkDate, workDate)
                .eq(Schedule::getTimeSlot, timeSlot)
                .last("LIMIT 1"));

            if (existing != null) {
                skippedCount++;
                continue;
            }

            Schedule schedule = new Schedule();
            schedule.setDoctorId(doctorId);
            schedule.setDoctorName(String.valueOf(item.get("doctorName")));
            schedule.setDeptId(Long.parseLong(String.valueOf(item.get("deptId"))));
            schedule.setDeptName(String.valueOf(item.get("deptName")));
            schedule.setWorkDate(workDate);
            schedule.setTimeSlot(timeSlot);
            int totalQuota = parseInt(item.get("totalQuota"), 20);
            schedule.setTotalQuota(totalQuota);
            schedule.setRemainQuota(totalQuota);
            schedule.setRegistLevelId(parseInteger(item.get("registLevelId")));
            schedule.setStatus("ACTIVE");
            scheduleMapper.insert(schedule);
            quotaService.initQuota(schedule.getScheduleId(), totalQuota);
            savedCount++;
        }

        return Map.of(
            "savedCount", savedCount,
            "skippedCount", skippedCount,
            "mergeMode", mergeMode
        );
    }

    private Map<String, Object> buildDraftItem(DoctorDTO doctor, LocalDate workDate, String timeSlot) {
        Integer registLevelId = null;
        int totalQuota = "OUTPATIENT".equals(doctor.getDoctorType()) ? 20 : 1;
        for (RegistLevel level : registLevelMapper.selectList(null)) {
            if (doctor.getTitle() != null && level.getTitle() != null && level.getTitle().contains(doctor.getTitle())) {
                registLevelId = level.getId();
                totalQuota = level.getRegistQuota() == null ? totalQuota : level.getRegistQuota();
                break;
            }
        }

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("doctorId", doctor.getDoctorId());
        item.put("doctorName", doctor.getDoctorName());
        item.put("doctorTitle", doctor.getTitle());
        item.put("doctorType", doctor.getDoctorType());
        item.put("deptId", doctor.getDeptId());
        item.put("deptName", doctor.getDeptName());
        item.put("workDate", workDate.toString());
        item.put("timeSlot", timeSlot);
        item.put("timeSlotDesc", timeSlotLabel(timeSlot));
        item.put("totalQuota", totalQuota);
        item.put("registLevelId", registLevelId);
        item.put("reason", "按科室归属、当前时段缺口和工作量均衡自动生成。");
        return item;
    }

    private Map<String, Object> enrichWithAiSummary(
        Map<String, Object> payload,
        List<Map<String, Object>> draftSchedules,
        List<String> warnings,
        List<String> unmetDemands
    ) {
        Map<String, Object> fallback = new LinkedHashMap<>();
        fallback.put("summary", "已使用本地规则生成 " + draftSchedules.size() + " 条排班草案，请管理员确认后保存。");
        fallback.put("warnings", warnings);
        fallback.put("unmetDemands", unmetDemands);
        fallback.put("draftSchedules", draftSchedules);
        fallback.put("existingSchedules", payload.getOrDefault("existingSchedules", List.of()));
        fallback.put("disclaimer", "AI 智能排班仅生成草案，正式排班需由管理员确认后保存。");
        fallback.put("available", false);
        fallback.put("mock", true);
        fallback.put("message", "已使用本地规则生成排班建议。");

        try {
            Map<String, Object> aiSummary = ctAiFeignClient.schedulePlan(payload);
            if (aiSummary == null) {
                log.warn("schedulePlan returned null, fallback to local draft");
                return fallback;
            }
            Map<String, Object> result = new LinkedHashMap<>(aiSummary);
            result.put("draftSchedules", draftSchedules);
            result.put("existingSchedules", payload.getOrDefault("existingSchedules", List.of()));
            result.putIfAbsent("warnings", warnings);
            result.putIfAbsent("unmetDemands", unmetDemands);
            result.putIfAbsent("disclaimer", fallback.get("disclaimer"));
            result.putIfAbsent("message", Boolean.TRUE.equals(result.get("available")) ? "" : "已使用本地规则生成排班建议。");
            result.putIfAbsent("mock", !Boolean.TRUE.equals(result.get("available")));
            return result;
        } catch (Exception ex) {
            log.warn("schedulePlan failed, fallback to local draft: {}", ex.getMessage());
            fallback.put("message", resolveAiFailureMessage(ex));
            return fallback;
        }
    }

    private Map<String, Object> toScheduleMap(Schedule item) {
        return Map.of(
            "scheduleId", item.getScheduleId(),
            "doctorId", item.getDoctorId(),
            "doctorName", item.getDoctorName(),
            "deptId", item.getDeptId(),
            "deptName", item.getDeptName(),
            "workDate", item.getWorkDate().toString(),
            "timeSlot", item.getTimeSlot(),
            "totalQuota", item.getTotalQuota(),
            "remainQuota", item.getRemainQuota(),
            "status", item.getStatus()
        );
    }

    private List<String> stringList(Object raw) {
        if (raw instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    private List<Map<String, Object>> mapList(Object raw) {
        if (raw instanceof List<?> list) {
            return list.stream()
                .filter(Map.class::isInstance)
                .map(item -> (Map<String, Object>) item)
                .toList();
        }
        return List.of();
    }

    private int parseInt(Object value, int fallback) {
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private Integer parseInteger(Object value) {
        try {
            return value == null ? null : Integer.parseInt(String.valueOf(value));
        } catch (Exception ignored) {
            return null;
        }
    }

    private LocalDate parseDate(Object value, String emptyMessage) {
        String text = value == null ? "" : String.valueOf(value).trim();
        if (text.isEmpty() || "null".equalsIgnoreCase(text)) {
            throw new RuntimeException(emptyMessage);
        }
        try {
            return LocalDate.parse(text);
        } catch (Exception ex) {
            throw new RuntimeException("日期格式错误，应为 YYYY-MM-DD");
        }
    }

    private String resolveAiFailureMessage(Exception ex) {
        String message = ex.getMessage() == null ? "" : ex.getMessage();
        String normalized = message.toLowerCase(Locale.ROOT);
        if (normalized.contains("timeout")) {
            return "AI 服务响应超时，已使用本地规则生成排班建议。";
        }
        if (normalized.contains("api key") || normalized.contains("provider") || normalized.contains("配置")) {
            return "AI 排班服务未正确配置，已使用本地规则生成排班建议。";
        }
        return "AI 排班服务暂不可用，已使用本地规则生成排班建议。";
    }

    private String timeSlotLabel(String timeSlot) {
        return switch (timeSlot) {
            case "MORNING" -> "上午";
            case "AFTERNOON" -> "下午";
            case "EVENING" -> "晚上";
            default -> timeSlot;
        };
    }
}
