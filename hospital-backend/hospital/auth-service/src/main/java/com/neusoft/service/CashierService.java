package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.dto.CashierLoginRequest;
import com.neusoft.dto.LoginResponse;
import com.neusoft.entity.User;
import com.neusoft.exception.ApiException;
import com.neusoft.mapper.UserMapper;
import com.neusoft.util.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class CashierService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private JwtUtil jwtUtil;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public LoginResponse login(CashierLoginRequest request) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getPhone, request.getPhone());
        wrapper.eq(User::getUserType, "CASHIER");
        User user = userMapper.selectOne(wrapper);

        if (user == null) {
            log.warn("收费员登录失败，账号不存在，phone={}", maskPhone(request.getPhone()));
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            log.warn("收费员登录失败，密码错误，phone={}", maskPhone(request.getPhone()));
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            log.warn("收费员登录失败，账户被锁定，phone={}, status={}", maskPhone(request.getPhone()), user.getStatus());
            throw new ApiException(HttpStatus.FORBIDDEN, "账户已被锁定");
        }

        String token = jwtUtil.generateToken(user.getUserId(), user.getUserType(), user.getRealName());
        log.info("收费员登录成功，phone={}", maskPhone(request.getPhone()));
        return new LoginResponse(token, user.getRealName(), user.getUserType(), null);
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}
