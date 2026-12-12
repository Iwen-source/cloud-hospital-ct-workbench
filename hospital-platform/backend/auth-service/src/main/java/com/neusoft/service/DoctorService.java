package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.dto.*;
import com.neusoft.entity.Department;
import com.neusoft.entity.DoctorInfo;
import com.neusoft.entity.User;
import com.neusoft.exception.ApiException;
import com.neusoft.mapper.DepartmentMapper;
import com.neusoft.mapper.DoctorInfoMapper;
import com.neusoft.mapper.UserMapper;
import com.neusoft.util.JwtUtil;
import com.neusoft.vo.DoctorInfoVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 医生服务类
 */
@Slf4j
@Service
public class DoctorService {
    
    @Autowired
    private UserMapper userMapper;
    
    @Autowired
    private DoctorInfoMapper doctorInfoMapper;
    
    @Autowired
    private DepartmentMapper departmentMapper;
    
    @Autowired
    private JwtUtil jwtUtil;
    
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    
    /**
     * 医生注册
     */
    @Transactional
    public void register(DoctorRegisterRequest request) {
        // 检查手机号是否已存在
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getPhone, request.getPhone());
        if (userMapper.selectCount(wrapper) > 0) {
            throw new RuntimeException("手机号已注册");
        }
        
        // 检查身份证号是否已存在
        wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getIdCardNo, request.getIdCardNo());
        if (userMapper.selectCount(wrapper) > 0) {
            throw new RuntimeException("身份证号已注册");
        }
        
        // 创建用户
        User user = new User();
        user.setPhone(request.getPhone());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setUserType("DOCTOR");
        user.setRealName(request.getRealName());
        user.setIdCardNo(request.getIdCardNo());
        user.setStatus("ACTIVE");
        userMapper.insert(user);
        
        // 创建医生扩展信息
        DoctorInfo doctorInfo = new DoctorInfo();
        doctorInfo.setDoctorId(user.getUserId());
        doctorInfo.setDoctorName(request.getRealName());
        doctorInfo.setDeptId(request.getDeptId());
        
        // 查询科室名称
        Department department = departmentMapper.selectById(request.getDeptId());
        if (department != null) {
            doctorInfo.setDeptName(department.getDeptName());
        }
        
        doctorInfo.setTitle(request.getTitle());
        doctorInfo.setDoctorType(request.getDoctorType() != null ? request.getDoctorType() : "OUTPATIENT");
        doctorInfoMapper.insert(doctorInfo);
    }
    
    /**
     * 医生登录
     */
    public DoctorLoginResponse login(LoginRequest request) {
        // 查询用户
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getPhone, request.getPhone());
        wrapper.eq(User::getUserType, "DOCTOR");
        User user = userMapper.selectOne(wrapper);
        
        if (user == null) {
            log.warn("医生登录失败，账号不存在，phone={}", maskPhone(request.getPhone()));
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        
        // 验证密码
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            log.warn("医生登录失败，密码错误，phone={}", maskPhone(request.getPhone()));
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        
        // 检查账户状态
        if (!"ACTIVE".equals(user.getStatus())) {
            log.warn("医生登录失败，账户被锁定，phone={}, status={}", maskPhone(request.getPhone()), user.getStatus());
            throw new ApiException(HttpStatus.FORBIDDEN, "账户已被锁定");
        }
        
        // 生成Token
        String token = jwtUtil.generateToken(user.getUserId(), user.getUserType(), user.getRealName());

        // 查询医生子类型
        String doctorType = null;
        DoctorInfo doctorInfo = doctorInfoMapper.selectById(user.getUserId());
        if (doctorInfo != null) {
            doctorType = doctorInfo.getDoctorType();
        }

        log.info("医生登录成功，phone={}, doctorType={}", maskPhone(request.getPhone()), doctorType);

        return new DoctorLoginResponse(token, user.getRealName(), user.getUserType(), doctorType);
    }
    
    /**
     * 查询医生信息
     */
    public DoctorInfoVO getDoctorInfo(Long userId) {
        // 查询用户基础信息
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }
        
        // 查询医生扩展信息
        DoctorInfo doctorInfo = doctorInfoMapper.selectById(userId);
        if (doctorInfo == null) {
            throw new RuntimeException("医生信息不存在");
        }
        
        // 组装VO对象
        DoctorInfoVO vo = new DoctorInfoVO();
        vo.setDoctorId(userId);
        vo.setPhone(user.getPhone());
        vo.setRealName(user.getRealName());
        vo.setDeptId(doctorInfo.getDeptId());
        vo.setDeptName(doctorInfo.getDeptName());
        vo.setTitle(doctorInfo.getTitle());
        vo.setIntro(doctorInfo.getIntro());
        vo.setAvatarUrl(doctorInfo.getAvatarUrl());
        vo.setCertificateNo(doctorInfo.getCertificateNo());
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
