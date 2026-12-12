package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neusoft.api.dto.PatientDTO;
import com.neusoft.api.feign.AppointmentServiceFeignClient;
import com.neusoft.api.feign.AuthServiceFeignClient;
import com.neusoft.dto.MedicalRecordRequest;
import com.neusoft.entity.Disease;
import com.neusoft.entity.MedicalRecord;
import com.neusoft.entity.MedicalRecordDisease;
import com.neusoft.mapper.DiseaseMapper;
import com.neusoft.mapper.MedicalRecordDiseaseMapper;
import com.neusoft.mapper.MedicalRecordMapper;
import com.neusoft.vo.MedicalRecordVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class MedicalRecordService {

    @Autowired
    private MedicalRecordMapper medicalRecordMapper;

    @Autowired
    private MedicalRecordDiseaseMapper medicalRecordDiseaseMapper;

    @Autowired
    private DiseaseMapper diseaseMapper;

    @Autowired
    private AppointmentServiceFeignClient appointmentServiceFeignClient;

    @Autowired
    private AuthServiceFeignClient authServiceFeignClient;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Transactional
    public Map<String, Object> createRecord(MedicalRecordRequest request) {
        try {
            appointmentServiceFeignClient.getAppointmentById(request.getAppointmentId());
        } catch (Exception e) {
            log.warn("验证挂号记录失败, appointmentId={}", request.getAppointmentId(), e);
            throw new RuntimeException("挂号记录不存在或无法验证");
        }

        LambdaQueryWrapper<MedicalRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MedicalRecord::getAppointmentId, request.getAppointmentId());
        MedicalRecord existing = medicalRecordMapper.selectOne(wrapper);

        if (existing != null) {
            return updateRecord(request);
        }

        MedicalRecord record = buildRecord(request);
        record.setStatus("DRAFT");
        medicalRecordMapper.insert(record);

        saveDiseaseAssociations(record.getRecordId(), request.getDiseaseIds());

        Map<String, Object> result = new HashMap<>();
        result.put("recordId", record.getRecordId());
        result.put("status", "DRAFT");
        result.put("createdAt", record.getCreatedAt());
        return result;
    }

    @Transactional
    public Map<String, Object> updateRecord(MedicalRecordRequest request) {
        LambdaQueryWrapper<MedicalRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MedicalRecord::getAppointmentId, request.getAppointmentId());
        MedicalRecord record = medicalRecordMapper.selectOne(wrapper);

        if (record == null) {
            throw new RuntimeException("病历不存在");
        }

        if (request.getChiefComplaint() != null) record.setChiefComplaint(request.getChiefComplaint());
        if (request.getPresentIllness() != null) record.setPresentIllness(request.getPresentIllness());
        if (request.getPastHistory() != null) record.setPastHistory(request.getPastHistory());
        if (request.getDiagnosis() != null) record.setDiagnosis(request.getDiagnosis());
        if (request.getAiSuggestion() != null) record.setAiSuggestion(toJsonString(request.getAiSuggestion()));
        if (request.getPresentTreat() != null) record.setPresentTreat(request.getPresentTreat());
        if (request.getAllergy() != null) record.setAllergy(request.getAllergy());
        if (request.getPhysique() != null) record.setPhysique(request.getPhysique());
        if (request.getProposal() != null) record.setProposal(request.getProposal());
        if (request.getCareful() != null) record.setCareful(request.getCareful());
        if (request.getCure() != null) record.setCure(request.getCure());
        if (request.getStatus() != null) record.setStatus(request.getStatus());

        medicalRecordMapper.updateById(record);

        if (request.getDiseaseIds() != null) {
            medicalRecordDiseaseMapper.delete(new LambdaQueryWrapper<MedicalRecordDisease>()
                    .eq(MedicalRecordDisease::getMedicalRecordId, record.getRecordId()));
            saveDiseaseAssociations(record.getRecordId(), request.getDiseaseIds());
        }

        Map<String, Object> result = new HashMap<>();
        result.put("recordId", record.getRecordId());
        result.put("status", record.getStatus());
        result.put("createdAt", record.getCreatedAt());
        return result;
    }

    private MedicalRecord buildRecord(MedicalRecordRequest request) {
        MedicalRecord record = new MedicalRecord();
        record.setAppointmentId(request.getAppointmentId());
        record.setPatientId(request.getPatientId());
        record.setPatientName(request.getPatientName());
        record.setDoctorId(request.getDoctorId());
        record.setDoctorName(request.getDoctorName());
        record.setChiefComplaint(request.getChiefComplaint());
        record.setPresentIllness(request.getPresentIllness());
        record.setPastHistory(request.getPastHistory());
        record.setDiagnosis(request.getDiagnosis());
        record.setAiSuggestion(toJsonString(request.getAiSuggestion()));
        record.setPresentTreat(request.getPresentTreat());
        record.setAllergy(request.getAllergy());
        record.setPhysique(request.getPhysique());
        record.setProposal(request.getProposal());
        record.setCareful(request.getCareful());
        record.setCure(request.getCure());
        return record;
    }

    private void saveDiseaseAssociations(Long recordId, List<Integer> diseaseIds) {
        if (diseaseIds == null || diseaseIds.isEmpty()) return;
        for (Integer diseaseId : diseaseIds) {
            MedicalRecordDisease mrd = new MedicalRecordDisease();
            mrd.setMedicalRecordId(recordId);
            mrd.setDiseaseId(diseaseId);
            medicalRecordDiseaseMapper.insert(mrd);
        }
    }

    public List<MedicalRecordVO> listByPatientIdVO(Long patientId) {
        LambdaQueryWrapper<MedicalRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MedicalRecord::getPatientId, patientId);
        wrapper.orderByDesc(MedicalRecord::getCreatedAt);
        List<MedicalRecord> records = medicalRecordMapper.selectList(wrapper);
        return records.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    public MedicalRecordVO getByAppointmentIdVO(Long appointmentId) {
        LambdaQueryWrapper<MedicalRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MedicalRecord::getAppointmentId, appointmentId);
        MedicalRecord record = medicalRecordMapper.selectOne(wrapper);
        return record != null ? convertToVO(record) : null;
    }

    private MedicalRecordVO convertToVO(MedicalRecord record) {
        MedicalRecordVO vo = new MedicalRecordVO();
        BeanUtils.copyProperties(record, vo);
        if (record.getAiSuggestion() != null) {
            try {
                vo.setAiSuggestion(objectMapper.readTree(record.getAiSuggestion()));
            } catch (Exception e) {
                vo.setAiSuggestion(record.getAiSuggestion());
            }
        }

        enrichPatientInfo(vo, record.getPatientId());

        List<MedicalRecordDisease> mrdList = medicalRecordDiseaseMapper.selectList(
                new LambdaQueryWrapper<MedicalRecordDisease>()
                        .eq(MedicalRecordDisease::getMedicalRecordId, record.getRecordId()));
        if (!mrdList.isEmpty()) {
            List<Integer> diseaseIds = mrdList.stream().map(MedicalRecordDisease::getDiseaseId).collect(Collectors.toList());
            List<Disease> diseases = diseaseMapper.selectBatchIds(diseaseIds);
            vo.setDiseases(diseases.stream().map(d -> {
                Map<String, Object> m = new HashMap<>();
                m.put("id", d.getId());
                m.put("diseaseName", d.getDiseaseName());
                m.put("diseaseIcd", d.getDiseaseIcd());
                return m;
            }).collect(Collectors.toList()));
        }
        return vo;
    }

    private void enrichPatientInfo(MedicalRecordVO vo, Long patientId) {
        if (patientId == null) {
            return;
        }
        try {
            PatientDTO patient = authServiceFeignClient.getPatientById(patientId);
            if (patient == null) {
                return;
            }
            vo.setPatientName(patient.getPatientName());
            vo.setGender(patient.getGender());
            vo.setBirthday(patient.getBirthday());
            vo.setAge(patient.getAge());
        } catch (Exception e) {
            log.warn("读取患者档案失败, patientId={}", patientId, e);
        }
    }

    private String toJsonString(Object obj) {
        if (obj == null) return null;
        if (obj instanceof String) return (String) obj;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.warn("序列化失败", e);
            return obj.toString();
        }
    }
}
