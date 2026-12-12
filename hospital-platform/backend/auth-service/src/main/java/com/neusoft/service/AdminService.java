package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.dto.AdminLoginRequest;
import com.neusoft.dto.LoginResponse;
import com.neusoft.entity.User;
import com.neusoft.exception.ApiException;
import com.neusoft.mapper.UserMapper;
import com.neusoft.util.JwtUtil;
import com.neusoft.vo.AdminInfoVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 管理员服务类
 */
@Slf4j
@Service
public class AdminService {
    
    @Autowired
    private UserMapper userMapper;
    
    @Autowired
    private JwtUtil jwtUtil;
    
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    
    /**
     * 管理员登录
     */
    public LoginResponse login(AdminLoginRequest request) {
        // 查询管理员用户
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getPhone, request.getPhone());
        wrapper.eq(User::getUserType, "ADMIN");
        User user = userMapper.selectOne(wrapper);
        
        if (user == null) {
            log.warn("管理员登录失败，账号不存在，phone={}", maskPhone(request.getPhone()));
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        
        // 验证密码
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            log.warn("管理员登录失败，密码错误，phone={}", maskPhone(request.getPhone()));
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        
        // 检查账户状态
        if (!"ACTIVE".equals(user.getStatus())) {
            log.warn("管理员登录失败，账户被锁定，phone={}, status={}", maskPhone(request.getPhone()), user.getStatus());
            throw new ApiException(HttpStatus.FORBIDDEN, "账户已被锁定");
        }
        
        // 生成Token
        String token = jwtUtil.generateToken(user.getUserId(), user.getUserType(), user.getRealName());
        log.info("管理员登录成功，phone={}", maskPhone(request.getPhone()));
        
        return new LoginResponse(token, user.getRealName(), user.getUserType(), null);
    }
    
    /**
     * 查询管理员信息
     */
    public AdminInfoVO getAdminInfo(Long userId) {
        // 查询用户基础信息
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }
        
        // 组装VO对象
        AdminInfoVO vo = new AdminInfoVO();
        vo.setAdminId(userId);
        vo.setUsername(user.getPhone());
        vo.setRealName(user.getRealName());
        vo.setStatus(user.getStatus());
        
        return vo;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}
