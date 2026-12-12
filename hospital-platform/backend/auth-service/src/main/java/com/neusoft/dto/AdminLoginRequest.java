package com.neusoft.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 管理员登录请求DTO
 */
@Data
public class AdminLoginRequest {
    
    @NotBlank(message = "电话不能为空")
    private String phone;
    
    @NotBlank(message = "密码不能为空")
    private String password;
}
