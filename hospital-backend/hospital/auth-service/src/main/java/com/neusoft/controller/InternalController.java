package com.neusoft.controller;

import com.neusoft.api.dto.DepartmentDTO;
import com.neusoft.api.dto.DoctorDTO;
import com.neusoft.api.dto.PatientDTO;
import com.neusoft.entity.Department;
import com.neusoft.entity.DoctorInfo;
import com.neusoft.entity.PatientInfo;
import com.neusoft.entity.User;
import com.neusoft.mapper.DepartmentMapper;
import com.neusoft.mapper.DoctorInfoMapper;
import com.neusoft.mapper.PatientInfoMapper;
import com.neusoft.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 内部调用接口（供其他微服务通过 OpenFeign 调用）
 * 不走 JWT 认证拦截器，仅限服务间内部通信
 * 注意：内部接口直接返回DTO，不包装Result，避免Feign反序列化的泛型擦除问题
 */
@RestController
@RequestMapping("/auth-service/internal")
public class InternalController {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private DoctorInfoMapper doctorInfoMapper;

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private PatientInfoMapper patientInfoMapper;

    /**
     * 根据医生ID查询医生信息
     */
    @GetMapping("/doctor/{doctorId}")
    public DoctorDTO getDoctorById(@PathVariable("doctorId") Long doctorId) {
        User user = userMapper.selectById(doctorId);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "医生不存在");
        }

        DoctorInfo doctorInfo = doctorInfoMapper.selectById(doctorId);

        DoctorDTO dto = new DoctorDTO();
        dto.setDoctorId(doctorId);
        dto.setDoctorName(user.getRealName());
        if (doctorInfo != null) {
            dto.setTitle(doctorInfo.getTitle());
            dto.setDeptId(doctorInfo.getDeptId());
            dto.setDeptName(doctorInfo.getDeptName());
            dto.setDoctorType(doctorInfo.getDoctorType());
        }

        return dto;
    }

    /**
     * 根据患者ID查询患者信息
     */
    @GetMapping("/patient/{patientId}")
    public PatientDTO getPatientById(@PathVariable("patientId") Long patientId) {
        User user = userMapper.selectById(patientId);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "患者不存在");
        }

        return buildPatientDTO(user, patientInfoMapper.selectById(patientId));
    }

    /**
     * 根据手机号查询患者信息
     */
    @GetMapping("/patient/phone/{phone}")
    public PatientDTO getPatientByPhone(@PathVariable("phone") String phone) {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User> wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wrapper.eq(User::getPhone, phone);
        wrapper.eq(User::getUserType, "PATIENT");
        User user = userMapper.selectOne(wrapper);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "患者不存在");
        }

        return buildPatientDTO(user, patientInfoMapper.selectById(user.getUserId()));
    }

    /**
     * 根据身份证号查询患者信息
     */
    @GetMapping("/patient/idcard/{idCardNo}")
    public PatientDTO getPatientByIdCard(@PathVariable("idCardNo") String idCardNo) {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User> wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wrapper.eq(User::getIdCardNo, idCardNo);
        wrapper.eq(User::getUserType, "PATIENT");
        User user = userMapper.selectOne(wrapper);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "患者不存在");
        }

        return buildPatientDTO(user, patientInfoMapper.selectById(user.getUserId()));
    }

    /**
     * 根据科室ID查询科室信息
     */
    @GetMapping("/department/{deptId}")
    public DepartmentDTO getDepartmentById(@PathVariable("deptId") Long deptId) {
        Department department = departmentMapper.selectById(deptId);
        if (department == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "科室不存在");
        }

        DepartmentDTO dto = new DepartmentDTO();
        dto.setDeptId(department.getDeptId());
        dto.setDeptName(department.getDeptName());
        dto.setDescription(department.getDescription());

        return dto;
    }

    /**
     * 批量查询医生信息
     *
     * @param doctorIds 医生ID列表，逗号分隔（如 "1,2,3"）
     */
    @GetMapping("/doctor/batch/{doctorIds}")
    public List<DoctorDTO> getDoctorsByIds(@PathVariable("doctorIds") String doctorIds) {
        List<Long> ids = Arrays.stream(doctorIds.split(","))
                .map(String::trim)
                .map(Long::parseLong)
                .collect(Collectors.toList());

        List<User> users = userMapper.selectBatchIds(ids);

        return users.stream().map(user -> {
            DoctorInfo doctorInfo = doctorInfoMapper.selectById(user.getUserId());

            DoctorDTO dto = new DoctorDTO();
            dto.setDoctorId(user.getUserId());
            dto.setDoctorName(user.getRealName());
            if (doctorInfo != null) {
                dto.setTitle(doctorInfo.getTitle());
                dto.setDeptId(doctorInfo.getDeptId());
                dto.setDeptName(doctorInfo.getDeptName());
                dto.setDoctorType(doctorInfo.getDoctorType());
            }
            return dto;
        }).collect(Collectors.toList());
    }

    /**
     * 批量查询患者信息
     *
     * @param patientIds 患者ID列表，逗号分隔（如 "1,2,3"）
     */
    @GetMapping("/patient/batch/{patientIds}")
    public List<PatientDTO> getPatientsByIds(@PathVariable("patientIds") String patientIds) {
        List<Long> ids = Arrays.stream(patientIds.split(","))
                .map(String::trim)
                .map(Long::parseLong)
                .collect(Collectors.toList());

        List<User> users = userMapper.selectBatchIds(ids);

        return users.stream()
                .map(user -> buildPatientDTO(user, patientInfoMapper.selectById(user.getUserId())))
                .collect(Collectors.toList());
    }

    /**
     * 查询全部医生列表
     */
    @GetMapping("/doctor/list")
    public List<DoctorDTO> listDoctors() {
        List<DoctorInfo> doctorInfos = doctorInfoMapper.selectList(null);

        return doctorInfos.stream().map(di -> {
            DoctorDTO dto = new DoctorDTO();
            dto.setDoctorId(di.getDoctorId());
            dto.setDoctorName(di.getDoctorName());
            dto.setTitle(di.getTitle());
            dto.setDeptId(di.getDeptId());
            dto.setDeptName(di.getDeptName());
            dto.setDoctorType(di.getDoctorType());
            return dto;
        }).collect(Collectors.toList());
    }

    /**
     * 按医生类型查询医生列表
     */
    @GetMapping("/doctor/list/{doctorType}")
    public List<DoctorDTO> listDoctorsByType(@PathVariable("doctorType") String doctorType) {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<DoctorInfo> wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wrapper.eq(DoctorInfo::getDoctorType, doctorType);
        List<DoctorInfo> doctorInfos = doctorInfoMapper.selectList(wrapper);

        return doctorInfos.stream().map(di -> {
            DoctorDTO dto = new DoctorDTO();
            dto.setDoctorId(di.getDoctorId());
            dto.setDoctorName(di.getDoctorName());
            dto.setTitle(di.getTitle());
            dto.setDeptId(di.getDeptId());
            dto.setDeptName(di.getDeptName());
            dto.setDoctorType(di.getDoctorType());
            return dto;
        }).collect(Collectors.toList());
    }

    /**
     * 查询全部科室列表
     */
    @GetMapping("/dept/list")
    public List<DepartmentDTO> listDepartments() {
        List<Department> departments = departmentMapper.selectList(null);

        return departments.stream().map(dept -> {
            DepartmentDTO dto = new DepartmentDTO();
            dto.setDeptId(dept.getDeptId());
            dto.setDeptName(dept.getDeptName());
            dto.setDescription(dept.getDescription());
            return dto;
        }).collect(Collectors.toList());
    }

    /**
     * 窗口挂号：通过身份证号查找或自动创建患者
     * 先按 idCardNo 查询，存在则直接返回；不存在则自动创建用户和患者扩展信息
     */
    @PostMapping("/patient/find-or-create")
    public PatientDTO findOrCreatePatient(@RequestBody Map<String, String> body) {
        String idCardNo = body.get("idCardNo");
        String patientName = body.get("patientName");

        if (idCardNo == null || idCardNo.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "身份证号不能为空");
        }

        // 1. 按身份证号查找已有患者
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User> wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wrapper.eq(User::getIdCardNo, idCardNo);
        wrapper.eq(User::getUserType, "PATIENT");
        User existingUser = userMapper.selectOne(wrapper);

        if (existingUser != null) {
            return buildPatientDTO(existingUser, patientInfoMapper.selectById(existingUser.getUserId()));
        }

        // 2. 不存在则自动创建
        String phone = "W" + idCardNo.substring(idCardNo.length() - 8);

        User newUser = new User();
        newUser.setPhone(phone);
        newUser.setPasswordHash("$2b$10$Wwy0sk3UlIIwzcQpJ2ISDeDlMss1xJRL2feKOyy8XIn3Eb8TWsZM6");
        newUser.setUserType("PATIENT");
        newUser.setRealName(patientName != null ? patientName : "患者");
        newUser.setIdCardNo(idCardNo);
        newUser.setStatus("ACTIVE");
        userMapper.insert(newUser);

        PatientInfo patientInfo = new PatientInfo();
        patientInfo.setPatientId(newUser.getUserId());
        patientInfo.setPatientName(patientName != null ? patientName : "患者");
        patientInfoMapper.insert(patientInfo);

        return buildPatientDTO(newUser, patientInfo);
    }

    private PatientDTO buildPatientDTO(User user, PatientInfo patientInfo) {
        PatientDTO dto = new PatientDTO();
        dto.setPatientId(user.getUserId());
        dto.setPatientName(patientInfo != null && patientInfo.getPatientName() != null && !patientInfo.getPatientName().isBlank()
                ? patientInfo.getPatientName()
                : user.getRealName());
        dto.setPhone(user.getPhone());
        dto.setIdCardNo(user.getIdCardNo());
        if (patientInfo != null) {
            LocalDate birthday = patientInfo.getBirthday();
            dto.setGender(normalizeGender(patientInfo.getGender()));
            dto.setBirthday(birthday != null ? birthday.format(DateTimeFormatter.ISO_LOCAL_DATE) : null);
            dto.setAge(calculateAge(birthday));
        }
        return dto;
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
}
