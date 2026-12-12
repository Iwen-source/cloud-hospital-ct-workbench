package com.neusoft.controller;

import com.neusoft.common.Result;
import com.neusoft.dto.AdminLoginRequest;
import com.neusoft.dto.LoginResponse;
import com.neusoft.service.AdminService;
import com.neusoft.vo.AdminInfoVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 管理员控制器
 */
@Slf4j
@RestController
@RequestMapping("/auth-service/admin")
public class AdminController {
    
    @Autowired
    private AdminService adminService;
    
    /**
     * 管理员登录
     */
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody AdminLoginRequest request) {
        log.info("管理员登录请求，phone={}", maskPhone(request.getPhone()));
        LoginResponse response = adminService.login(request);
        return Result.success(response);
    }
    
    /**
     * 查询管理员信息
     */
    @GetMapping("/info")
    public Result<AdminInfoVO> getInfo(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        AdminInfoVO vo = adminService.getAdminInfo(userId);
        return Result.success(vo);
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}
