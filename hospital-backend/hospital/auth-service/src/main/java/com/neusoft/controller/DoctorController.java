package com.neusoft.controller;

import com.neusoft.common.Result;
import com.neusoft.dto.DoctorLoginResponse;
import com.neusoft.dto.DoctorRegisterRequest;
import com.neusoft.dto.LoginRequest;
import com.neusoft.service.DoctorService;
import com.neusoft.vo.DoctorInfoVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 医生控制器
 */
@RestController
@RequestMapping("/auth-service/doctor")
public class DoctorController {
    
    @Autowired
    private DoctorService doctorService;
    
    /**
     * 医生注册
     */
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody DoctorRegisterRequest request) {
        doctorService.register(request);
        return Result.success();
    }
    
    /**
     * 医生登录
     */
    @PostMapping("/login")
    public Result<DoctorLoginResponse> login(@Valid @RequestBody LoginRequest request) {
        DoctorLoginResponse response = doctorService.login(request);
        return Result.success(response);
    }
    
    /**
     * 查询医生信息
     */
    @GetMapping("/info")
    public Result<DoctorInfoVO> getInfo(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        DoctorInfoVO vo = doctorService.getDoctorInfo(userId);
        return Result.success(vo);
    }
}
