package com.neusoft.controller;

import com.neusoft.common.Result;
import com.neusoft.dto.LoginRequest;
import com.neusoft.dto.LoginResponse;
import com.neusoft.dto.PatientRegisterRequest;
import com.neusoft.dto.PatientUpdateRequest;
import com.neusoft.exception.ApiException;
import com.neusoft.service.PatientService;
import com.neusoft.vo.PatientInfoVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * 患者控制器
 */
@RestController
@RequestMapping("/auth-service/patient")
public class PatientController {
    
    @Autowired
    private PatientService patientService;
    
    /**
     * 患者注册
     */
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody PatientRegisterRequest request) {
        patientService.register(request);
        return Result.success();
    }
    
    /**
     * 患者登录
     */
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = patientService.login(request);
        return Result.success(response);
    }
    
    /**
     * 患者更新信息
     */
    @PutMapping("/update-info")
    public Result<Void> updateInfo(HttpServletRequest request, @Valid @RequestBody PatientUpdateRequest updateRequest) {
        Long userId = (Long) request.getAttribute("userId");
        patientService.updateInfo(userId, updateRequest);
        return Result.success();
    }
    
    /**
     * 查询患者信息
     */
    @GetMapping("/info")
    public Result<PatientInfoVO> getInfo(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        PatientInfoVO vo = patientService.getPatientInfo(userId);
        return Result.success(vo);
    }

    /**
     * 医生端按患者ID查询患者完整资料
     */
    @GetMapping("/profile/{patientId}")
    public Result<PatientInfoVO> getProfileByPatientId(HttpServletRequest request, @PathVariable Long patientId) {
        Long currentUserId = (Long) request.getAttribute("userId");
        String userType = (String) request.getAttribute("userType");
        if ("PATIENT".equals(userType) && !patientId.equals(currentUserId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "无权查看其他患者资料");
        }
        PatientInfoVO vo = patientService.getPatientProfileById(patientId);
        return Result.success(vo);
    }
}
