package com.neusoft.controller;

import com.neusoft.common.Result;
import com.neusoft.api.dto.DepartmentDTO;
import com.neusoft.api.dto.DoctorDTO;
import com.neusoft.dto.ScheduleCreateRequest;
import com.neusoft.dto.ScheduleUpdateRequest;
import com.neusoft.service.ScheduleService;
import com.neusoft.service.ScheduleAiService;
import com.neusoft.vo.ScheduleVO;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
@Slf4j
@RestController
@RequestMapping("/appointment-service/admin")
public class AdminScheduleController {
    
    @Autowired
    private ScheduleService scheduleService;

    @Autowired
    private ScheduleAiService scheduleAiService;
    
    /**
     * 批量创建排班（按日期范围 + 出诊星期生成）
     */
    @PostMapping("/schedule/create")
    public Result<Map<String, Object>> createSchedule(@Valid @RequestBody ScheduleCreateRequest request) {
        Map<String, Object> data = scheduleService.createSchedule(request);
        return Result.success("排班创建成功", data);
    }

    @PostMapping("/schedule/ai-draft")
    public Result<Map<String, Object>> createAiDraft(@RequestBody Map<String, Object> request) {
        return Result.success(scheduleAiService.buildDraft(request));
    }

    @PostMapping("/schedule/ai-save")
    public Result<Map<String, Object>> saveAiDraft(@RequestBody Map<String, Object> request) {
        return Result.success(scheduleAiService.saveDraft(request));
    }
    
    /**
     * 查询排班列表
     */
    @GetMapping("/schedule/list")
    public Result<Map<String, Object>> listSchedules() {
        List<ScheduleVO> schedules = scheduleService.listSchedulesVO();
        log.info("查询排班列表，{}", schedules.stream().findFirst());
        Map<String, Object> result = new HashMap<>();
        result.put("content", schedules);
        
        return Result.success(result);
    }
    
    /**
     * 删除排班
     */
    @DeleteMapping("/schedule/{scheduleId}")
    public Result<Void> deleteSchedule(@PathVariable("scheduleId") Long scheduleId) {
        scheduleService.deleteSchedule(scheduleId);
        return Result.success();
    }
    
    /**
     * 修改排班
     */
    @PutMapping("/schedule/{scheduleId}")
    public Result<Void> updateSchedule(@PathVariable("scheduleId") Long scheduleId, 
                                        @Valid @RequestBody ScheduleUpdateRequest request) {
        scheduleService.updateSchedule(scheduleId, request);
        return Result.success();
    }

    /**
     * 查询医生列表（供管理员创建排班时选择）
     */
    @GetMapping("/doctor/list")
    public Result<List<DoctorDTO>> listDoctors() {
        List<DoctorDTO> doctors = scheduleService.listDoctors();
        log.info("查询医生列表，{}", doctors.stream().findFirst());
        return Result.success(doctors);
    }

    /**
     * 查询科室列表（供管理员创建排班时选择）
     */
    @GetMapping("/dept/list")
    public Result<List<DepartmentDTO>> listDepartments() {
        List<DepartmentDTO> departments = scheduleService.listDepartments();
        return Result.success(departments);
    }
}
