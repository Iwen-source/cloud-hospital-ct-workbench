package com.neusoft.api.feign;

import com.neusoft.api.dto.DepartmentDTO;
import com.neusoft.api.dto.DoctorDTO;
import com.neusoft.api.dto.PatientDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * auth-service 远程调用客户端
 * 通过 Nacos 服务发现，调用 auth-service 的内部接口
 */
@FeignClient(name = "auth-service", path = "/auth-service/internal")
public interface AuthServiceFeignClient {

    @GetMapping("/doctor/{doctorId}")
    DoctorDTO getDoctorById(@PathVariable("doctorId") Long doctorId);

    @GetMapping("/patient/{patientId}")
    PatientDTO getPatientById(@PathVariable("patientId") Long patientId);

    @GetMapping("/department/{deptId}")
    DepartmentDTO getDepartmentById(@PathVariable("deptId") Long deptId);

    @GetMapping("/doctor/batch/{doctorIds}")
    List<DoctorDTO> getDoctorsByIds(@PathVariable("doctorIds") String doctorIds);

    @GetMapping("/patient/batch/{patientIds}")
    List<PatientDTO> getPatientsByIds(@PathVariable("patientIds") String patientIds);

    @GetMapping("/doctor/list")
    List<DoctorDTO> listDoctors();

    @GetMapping("/doctor/list/{doctorType}")
    List<DoctorDTO> listDoctorsByType(@PathVariable("doctorType") String doctorType);

    @GetMapping("/dept/list")
    List<DepartmentDTO> listDepartments();

    @GetMapping("/patient/phone/{phone}")
    PatientDTO getPatientByPhone(@PathVariable("phone") String phone);

    @GetMapping("/patient/idcard/{idCardNo}")
    PatientDTO getPatientByIdCard(@PathVariable("idCardNo") String idCardNo);

    @PostMapping("/patient/find-or-create")
    PatientDTO findOrCreatePatient(@RequestBody java.util.Map<String, String> body);
}
