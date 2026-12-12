package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.dto.*;
import com.neusoft.entity.PatientInfo;
import com.neusoft.entity.User;
import com.neusoft.exception.ApiException;
import com.neusoft.mapper.PatientInfoMapper;
import com.neusoft.mapper.UserMapper;
import com.neusoft.util.JwtUtil;
import com.neusoft.vo.PatientInfoVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;

/**
 * 患者服务类
 */
@Slf4j
@Service
public class PatientService {
    
    @Autowired
    private UserMapper userMapper;
    
    @Autowired
    private PatientInfoMapper patientInfoMapper;
    
    @Autowired
    private JwtUtil jwtUtil;
    
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    
    /**
     * 患者注册
     */
    @Transactional
    public void register(PatientRegisterRequest request) {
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
        user.setUserType("PATIENT");
        user.setRealName(request.getRealName());
        user.setIdCardNo(request.getIdCardNo());
        user.setStatus("ACTIVE");
        userMapper.insert(user);
        
        // 创建患者扩展信息
        PatientInfo patientInfo = new PatientInfo();
        patientInfo.setPatientId(user.getUserId());
        patientInfo.setPatientName(request.getRealName());
        patientInfoMapper.insert(patientInfo);
    }
    
    /**
     * 患者登录
     */
    public LoginResponse login(LoginRequest request) {
        // 查询用户
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getPhone, request.getPhone());
        wrapper.eq(User::getUserType, "PATIENT");
        User user = userMapper.selectOne(wrapper);
        
        if (user == null) {
            log.warn("患者登录失败，账号不存在，phone={}", maskPhone(request.getPhone()));
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        
        // 验证密码
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            log.warn("患者登录失败，密码错误，phone={}", maskPhone(request.getPhone()));
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        
        // 检查账户状态
        if (!"ACTIVE".equals(user.getStatus())) {
            log.warn("患者登录失败，账户被锁定，phone={}, status={}", maskPhone(request.getPhone()), user.getStatus());
            throw new ApiException(HttpStatus.FORBIDDEN, "账户已被锁定");
        }
        
        // 生成Token
        String token = jwtUtil.generateToken(user.getUserId(), user.getUserType(), user.getRealName());
        log.info("患者登录成功，phone={}", maskPhone(request.getPhone()));
        
        return new LoginResponse(token, user.getRealName(), user.getUserType(), null);
    }
    
    /**
     * 更新患者信息
     */
    @Transactional
    public void updateInfo(Long userId, PatientUpdateRequest request) {
        User user = userMapper.selectById(userId);
        if (user == null || !"PATIENT".equals(user.getUserType())) {
            throw new RuntimeException("患者用户不存在");
        }

        // 查询患者信息
        PatientInfo patientInfo = patientInfoMapper.selectById(userId);
        if (patientInfo == null) {
            patientInfo = new PatientInfo();
            patientInfo.setPatientId(userId);
            patientInfo.setPatientName(user.getRealName());
            patientInfoMapper.insert(patientInfo);
        }
        
        // 更新信息（仅更新传入的非空字段）
        if (request.getPatientName() != null) {
            patientInfo.setPatientName(request.getPatientName());
            user.setRealName(request.getPatientName());
        }
        if (request.getPhone() != null && !request.getPhone().equals(user.getPhone())) {
            LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(User::getPhone, request.getPhone());
            if (userMapper.selectCount(wrapper) > 0) {
                throw new RuntimeException("手机号已被使用");
            }
            user.setPhone(request.getPhone());
        }
        if (request.getEmergencyContact() != null) {
            patientInfo.setEmergencyContact(request.getEmergencyContact());
        }
        if (request.getBirthday() != null) {
            patientInfo.setBirthday(request.getBirthday());
        }
        if (request.getGender() != null) {
            patientInfo.setGender(request.getGender());
        }
        if (request.getHeightCm() != null) {
            patientInfo.setHeightCm(request.getHeightCm());
        }
        if (request.getWeightKg() != null) {
            patientInfo.setWeightKg(request.getWeightKg());
        }
        if (request.getBloodType() != null) {
            patientInfo.setBloodType(request.getBloodType());
        }
        if (request.getAllergyHistory() != null) {
            patientInfo.setAllergyHistory(request.getAllergyHistory());
        }
        if (request.getPastHistory() != null) {
            patientInfo.setPastHistory(request.getPastHistory());
        }
        if (request.getFamilyHistory() != null) {
            patientInfo.setFamilyHistory(request.getFamilyHistory());
        }
        if (request.getCurrentMedication() != null) {
            patientInfo.setCurrentMedication(request.getCurrentMedication());
        }
        if (request.getChronicDisease() != null) {
            patientInfo.setChronicDisease(request.getChronicDisease());
        }
        if (request.getHomeAddress() != null) {
            patientInfo.setHomeAddress(request.getHomeAddress());
        }
        if (request.getRemark() != null) {
            patientInfo.setRemark(request.getRemark());
        }
        
        userMapper.updateById(user);
        patientInfoMapper.updateById(patientInfo);
    }
    
    /**
     * 查询患者信息
     */
    public PatientInfoVO getPatientInfo(Long userId) {
        // 查询用户基础信息
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }
        
        // 查询患者扩展信息
        PatientInfo patientInfo = patientInfoMapper.selectById(userId);
        if (patientInfo == null) {
            throw new RuntimeException("患者信息不存在");
        }

        return buildPatientInfoVO(user, patientInfo);
    }

    /**
     * 医生端按患者ID查询患者完整资料
     */
    public PatientInfoVO getPatientProfileById(Long patientId) {
        User user = userMapper.selectById(patientId);
        if (user == null || !"PATIENT".equals(user.getUserType())) {
            throw new RuntimeException("患者不存在");
        }

        PatientInfo patientInfo = patientInfoMapper.selectById(patientId);
        if (patientInfo == null) {
            throw new RuntimeException("患者信息不存在");
        }

        return buildPatientInfoVO(user, patientInfo);
    }

    /**
     * 组装VO对象
     */
    private PatientInfoVO buildPatientInfoVO(User user, PatientInfo patientInfo) {
        PatientInfoVO vo = new PatientInfoVO();
        vo.setPatientId(user.getUserId());
        vo.setPhone(user.getPhone());
        vo.setRealName(user.getRealName());
        // 身份证号脱敏处理
        vo.setIdCardNo(maskIdCard(user.getIdCardNo()));
        vo.setEmergencyContact(patientInfo.getEmergencyContact());
        vo.setAllergyHistory(patientInfo.getAllergyHistory());
        vo.setPastHistory(patientInfo.getPastHistory());
        vo.setFamilyHistory(patientInfo.getFamilyHistory());
        vo.setCurrentMedication(patientInfo.getCurrentMedication());
        vo.setChronicDisease(patientInfo.getChronicDisease());
        vo.setBirthday(patientInfo.getBirthday() != null ? 
                patientInfo.getBirthday().format(DateTimeFormatter.ISO_LOCAL_DATE) : null);
        vo.setAge(calculateAge(patientInfo.getBirthday()));
        vo.setGender(normalizeGender(patientInfo.getGender()));
        vo.setHeightCm(patientInfo.getHeightCm());
        vo.setWeightKg(patientInfo.getWeightKg());
        vo.setBloodType(patientInfo.getBloodType());
        vo.setHomeAddress(patientInfo.getHomeAddress());
        vo.setRemark(patientInfo.getRemark());
        vo.setStatus(user.getStatus());
        
        return vo;
    }

    private Integer calculateAge(LocalDate birthday) {
        if (birthday == null) {
            return null;
        }
        return Period.between(birthday, LocalDate.now()).getYears();
    }

    private String normalizeGender(String gender) {
        if (gender == null || gender.isBlank()) {
            return "未知";
        }
        String value = gender.trim();
        String normalized = value.toLowerCase();
        if ("男".equals(value) || "male".equals(normalized) || "m".equals(normalized) || "1".equals(normalized)) {
            return "男";
        }
        if ("女".equals(value) || "female".equals(normalized) || "f".equals(normalized) || "2".equals(normalized)) {
            return "女";
        }
        if ("0".equals(normalized)) {
            return "男";
        }
        return "未知";
    }
    
    /**
     * 身份证号脱敏
     */
    private String maskIdCard(String idCard) {
        if (idCard == null || idCard.length() < 10) {
            return idCard;
        }
        return idCard.substring(0, 4) + "**********" + idCard.substring(idCard.length() - 4);
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}
