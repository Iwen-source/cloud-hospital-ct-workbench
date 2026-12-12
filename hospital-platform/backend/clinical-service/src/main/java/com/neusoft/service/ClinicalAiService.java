package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neusoft.api.dto.DepartmentDTO;
import com.neusoft.api.feign.AuthServiceFeignClient;
import com.neusoft.api.feign.CtAiFeignClient;
import com.neusoft.entity.DrugItem;
import com.neusoft.entity.MedicalRecord;
import com.neusoft.entity.Prescription;
import com.neusoft.mapper.DrugItemMapper;
import com.neusoft.mapper.MedicalRecordMapper;
import com.neusoft.mapper.PrescriptionMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
public class ClinicalAiService {
    private final AuthServiceFeignClient authServiceFeignClient;
    private final CtAiFeignClient ctAiFeignClient;
    private final MedicalRecordMapper medicalRecordMapper;
    private final PrescriptionMapper prescriptionMapper;
    private final DrugItemMapper drugItemMapper;
    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public ClinicalAiService(
        AuthServiceFeignClient authServiceFeignClient,
        CtAiFeignClient ctAiFeignClient,
        MedicalRecordMapper medicalRecordMapper,
        PrescriptionMapper prescriptionMapper,
        DrugItemMapper drugItemMapper,
        NamedParameterJdbcTemplate jdbcTemplate,
        ObjectMapper objectMapper
    ) {
        this.authServiceFeignClient = authServiceFeignClient;
        this.ctAiFeignClient = ctAiFeignClient;
        this.medicalRecordMapper = medicalRecordMapper;
        this.prescriptionMapper = prescriptionMapper;
        this.drugItemMapper = drugItemMapper;
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> triage(Map<String, Object> request) {
        List<DepartmentDTO> departments = authServiceFeignClient.listDepartments();
        List<Map<String, Object>> frontendDepartments = listValue(request.get("departments"));
        List<Map<String, Object>> departmentPayload = !frontendDepartments.isEmpty()
            ? frontendDepartments
            : departments.stream().map(dept -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("deptId", dept.getDeptId());
            item.put("deptName", dept.getDeptName());
            item.put("description", dept.getDescription());
            return item;
        }).toList();

        Map<String, Object> payload = new LinkedHashMap<>(request);
        payload.put("departments", departmentPayload);
        Map<String, Object> response = ctAiFeignClient.triage(payload);
        Map<String, Object> normalized = normalizeTriageResponse(response, departments, departmentPayload);
        normalized.put("departments", departmentPayload);
        return normalized;
    }

    public Map<String, Object> triageStatus() {
        return ctAiFeignClient.status(Map.of("purpose", "triage"));
    }

    public Map<String, Object> clinicalAssist(Long appointmentId) {
        return callClinicalAssist(buildBaseContext(appointmentId, new LinkedHashMap<>()));
    }

    public Map<String, Object> imagingContext(Long recordId) {
        MedicalRecord record = medicalRecordMapper.selectById(recordId);
        if (record == null) {
            throw new RuntimeException("病历不存在: " + recordId);
        }
        List<Map<String, Object>> currentStudies = imagingStudiesForRecord(record.getRecordId(), "CURRENT_VISIT");
        List<Map<String, Object>> historicalStudies = jdbcTemplate.query("""
            SELECT s.study_id, s.exam_order_id, eo.record_id, mr.appointment_id, s.patient_id,
                   s.study_date, s.body_part, s.modality, s.status, s.study_description,
                   eo.item_name, eo.result_summary,
                   r.report_id, r.findings, r.impression, r.mask_summary, r.report_url, r.generated_at, r.updated_at
            FROM imaging_study s
            JOIN exam_order eo ON eo.exam_order_id = s.exam_order_id
            JOIN medical_record mr ON mr.record_id = eo.record_id
            LEFT JOIN ai_report r ON r.study_id = s.study_id
            WHERE s.patient_id = :patientId AND mr.record_id <> :recordId
            ORDER BY s.study_date DESC NULLS LAST, s.study_id DESC
            LIMIT 20
            """, new MapSqlParameterSource()
            .addValue("patientId", record.getPatientId())
            .addValue("recordId", record.getRecordId()), (rs, rowNum) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("studyId", rs.getLong("study_id"));
            item.put("examOrderId", rs.getLong("exam_order_id"));
            item.put("recordId", rs.getLong("record_id"));
            item.put("appointmentId", rs.getLong("appointment_id"));
            item.put("patientId", rs.getLong("patient_id"));
            item.put("studyDate", rs.getTimestamp("study_date"));
            item.put("bodyPart", rs.getString("body_part"));
            item.put("modality", rs.getString("modality"));
            item.put("status", rs.getString("status"));
            item.put("studyDescription", rs.getString("study_description"));
            item.put("itemName", rs.getString("item_name"));
            item.put("resultSummary", rs.getString("result_summary"));
            item.put("relationType", "HISTORICAL");
            item.put("report", reportMap(rs));
            return item;
        });
        Map<String, Object> selectedStudy = !currentStudies.isEmpty()
            ? currentStudies.get(0)
            : (!historicalStudies.isEmpty() ? historicalStudies.get(0) : null);
        Map<String, Object> selectedReport = selectedStudy == null ? new LinkedHashMap<>() : mapValue(selectedStudy.get("report"));
        boolean hasReport = hasText(selectedReport.get("findings"))
            || hasText(selectedReport.get("impression"))
            || hasText(selectedReport.get("recommendation"));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recordId", record.getRecordId());
        result.put("appointmentId", record.getAppointmentId());
        result.put("patientId", record.getPatientId());
        result.put("currentVisitStudies", currentStudies);
        result.put("historicalStudies", historicalStudies);
        result.put("selectedStudyId", selectedStudy == null ? "" : selectedStudy.get("studyId"));
        result.put("selectedRelation", selectedStudy == null ? "NONE" : selectedStudy.get("relationType"));
        result.put("selectedReport", selectedReport);
        result.put("aiAnalysis", selectedReport);
        result.put("hasUsableCtContext", selectedStudy != null);
        result.put("contextStatus", hasReport ? "REPORT_LOADED" : (selectedStudy != null ? "IMAGE_ONLY" : "NONE"));
        result.put("contextLabel", hasReport
            ? ("HISTORICAL".equals(result.get("selectedRelation")) ? "历史CT报告已加载" : "CT报告已加载")
            : (selectedStudy != null ? "已有CT影像，尚未生成影像报告" : "暂无CT影像结论"));
        return result;
    }

    public Map<String, Object> clinicalAssist(Map<String, Object> request) {
        Map<String, Object> currentRecord = firstNonEmptyMap(
            request.get("currentRecord"),
            request.get("medicalRecord")
        );
        Long appointmentId = longValue(firstNonBlank(
            request.get("appointmentId"),
            currentRecord.get("appointmentId")
        ));
        Map<String, Object> payload = buildBaseContext(appointmentId, currentRecord);

        Map<String, Object> requestPatient = mapValue(request.get("patient"));
        if (!requestPatient.isEmpty()) {
            payload.put("patient", requestPatient);
        }
        if (request.get("patientProfile") != null) {
            payload.put("patientProfile", request.get("patientProfile"));
        }
        if (request.get("ctContext") != null) {
            payload.put("ctContext", request.get("ctContext"));
        }
        if (request.get("visitDate") != null) {
            payload.put("visitDate", request.get("visitDate"));
        }
        if (request.get("medicalRecordCompletion") != null) {
            payload.put("medicalRecordCompletion", request.get("medicalRecordCompletion"));
        }
        if (request.get("completionMode") != null) {
            payload.put("completionMode", request.get("completionMode"));
        }

        return callClinicalAssist(payload);
    }

    public Map<String, Object> prescriptionGenerate(Map<String, Object> request) {
        try {
            return prescriptionGenerateInternal(request);
        } catch (RuntimeException ex) {
            log.error("Prescription AI generate failed requestId={}, patientId={}, appointmentId={}, medicalRecordId={}",
                request.get("requestId"),
                request.get("patientId"),
                firstNonBlank(request.get("appointmentId"), request.get("registrationId")),
                firstNonBlank(request.get("medicalRecordId"), request.get("recordId")),
                ex);
            throw ex;
        }
    }

    private Map<String, Object> prescriptionGenerateInternal(Map<String, Object> request) {
        Map<String, Object> payload = buildPrescriptionPayload(request);
        Map<String, Object> record = mapValue(payload.get("record"));
        List<Map<String, Object>> drugs = listValue(payload.get("drugInventory"));
        log.info("Prescription AI context requestId={}, patientId={}, appointmentId={}, medicalRecordId={}, patientName={}, visitDate={}, chief={}, diagnosis={}, fields={}, drugCount={}",
            payload.get("requestId"),
            record.get("patientId"),
            payload.get("appointmentId"),
            record.get("recordId"),
            safeSummary(record.get("patientName"), 12),
            payload.get("visitDate"),
            safeSummary(record.get("chiefComplaint"), 24),
            safeSummary(record.get("diagnosis"), 24),
            recordFieldSummary(record),
            drugs.size());
        assertPrescriptionRecordUsable(record);

        Map<String, Object> aiResponse = new LinkedHashMap<>();
        String aiErrorMessage = "";
        boolean aiTimeout = false;
        try {
            aiResponse = ctAiFeignClient.prescriptionAssist(payload);
        } catch (Exception ex) {
            aiTimeout = isTimeoutException(ex);
            aiErrorMessage = aiTimeout
                ? "AI 处方生成超时，请检查 AI 服务或稍后重试。"
                : "AI 处方生成暂不可用，已基于病历和药品库返回本地规则草稿。";
            log.warn("Prescription AI remote call failed appointmentId={}, timeout={}, message={}",
                payload.get("appointmentId"), aiTimeout, ex.getMessage());
        }
        List<String> suggestions = stringListValue(aiResponse.get("prescriptionSuggestions"));
        List<Map<String, Object>> candidates = buildPrescriptionCandidates(payload, suggestions, drugs);
        Map<String, Object> response = normalizePrescriptionAiResponse(aiResponse, payload, candidates, "generate");
        response.put("aiAvailable", aiErrorMessage.isBlank());
        response.put("aiTimeout", aiTimeout);
        response.put("source", aiErrorMessage.isBlank() ? "ai_with_database_validation" : "local_rules_after_ai_error");
        if (!aiErrorMessage.isBlank()) {
            response.put("errorMessage", aiErrorMessage);
            List<String> reasoningNotes = new ArrayList<>(stringListValue(response.get("reasoningNotes")));
            reasoningNotes.add(aiErrorMessage);
            reasoningNotes.add("远端 AI 失败时不会回退无关模板药品；当前草稿仅来自病历方向识别和院内药品库匹配。");
            response.put("reasoningNotes", reasoningNotes);
        }
        return response;
    }

    public Map<String, Object> prescriptionCheckStock(Map<String, Object> request) {
        Map<String, Object> payload = buildPrescriptionPayload(request);
        List<Map<String, Object>> drugs = listValue(payload.get("drugInventory"));
        List<Map<String, Object>> candidates = listValue(request.get("items"));
        if (candidates.isEmpty()) {
            candidates = buildPrescriptionCandidates(payload, List.of(), drugs);
        } else {
            candidates = candidates.stream().map(item -> enrichPrescriptionCandidate(item, drugs)).toList();
        }
        return normalizePrescriptionAiResponse(new LinkedHashMap<>(), payload, candidates, "check-stock");
    }

    public Map<String, Object> prescriptionCheckRisk(Map<String, Object> request) {
        Map<String, Object> payload = buildPrescriptionPayload(request);
        List<Map<String, Object>> drugs = listValue(payload.get("drugInventory"));
        List<Map<String, Object>> candidates = listValue(request.get("items")).stream()
            .map(item -> enrichPrescriptionCandidate(item, drugs))
            .toList();
        Map<String, Object> response = normalizePrescriptionAiResponse(new LinkedHashMap<>(), payload, candidates, "check-risk");
        Map<String, Object> record = mapValue(payload.get("record"));
        List<String> warnings = new ArrayList<>(stringListValue(response.get("contraindicationWarnings")));
        String allergy = stringValue(record.get("allergy"));
        if (allergy.isBlank()) {
            warnings.add("病历未记录过敏史，处方保存前需补充并核对。");
        } else if (!allergy.contains("否认") && !allergy.contains("无")) {
            warnings.add("患者过敏史：" + allergy + "。请逐项核对 AI 推荐药品是否存在交叉过敏或禁忌。");
        }
        response.put("contraindicationWarnings", warnings);
        return response;
    }

    private Map<String, Object> callClinicalAssist(Map<String, Object> payload) {
        Map<String, Object> recordPayload = mapValue(payload.get("record"));
        log.info("Clinical AI current form context appointmentId={}, recordId={}, patientId={}, fields={}",
            payload.get("appointmentId"),
            recordPayload.get("recordId"),
            recordPayload.get("patientId"),
            recordFieldSummary(recordPayload));

        Map<String, Object> response = ctAiFeignClient.clinicalAssist(payload);
        response.put("recordId", recordPayload.get("recordId"));
        response.put("appointmentId", payload.get("appointmentId"));
        response.put("context", Map.of(
            "record", recordPayload,
            "examOrders", payload.getOrDefault("examOrders", List.of()),
            "imagingStudies", payload.getOrDefault("imagingStudies", List.of()),
            "prescriptions", payload.getOrDefault("prescriptions", List.of()),
            "currentRecordPreferred", true
        ));
        return response;
    }

    private Map<String, Object> buildPrescriptionPayload(Map<String, Object> request) {
        Map<String, Object> currentRecord = firstNonEmptyMap(request.get("currentRecord"), request.get("medicalRecord"));
        normalizeRequestIdentity(request, currentRecord);
        Long appointmentId = longValue(firstNonBlank(request.get("appointmentId"), request.get("registrationId"), currentRecord.get("appointmentId")));
        Map<String, Object> payload = buildBaseContext(appointmentId, currentRecord);
        Map<String, Object> record = mapValue(payload.get("record"));
        validatePrescriptionIdentity(request, record);
        payload.put("requestId", stringValue(request.get("requestId")));
        payload.put("patientId", stringValue(firstNonBlank(request.get("patientId"), record.get("patientId"))));
        payload.put("medicalRecordId", stringValue(firstNonBlank(request.get("medicalRecordId"), request.get("recordId"), record.get("recordId"))));
        payload.put("visitDate", firstNonBlank(request.get("visitDate"), record.get("visitDate"), record.get("createdAt")));
        payload.put("doctorId", firstNonBlank(request.get("doctorId"), record.get("doctorId")));
        payload.put("patientName", firstNonBlank(request.get("patientName"), record.get("patientName")));
        if (request.get("patient") != null) {
            payload.put("patient", request.get("patient"));
        }
        if (request.get("patientProfile") != null) {
            payload.put("patientProfile", request.get("patientProfile"));
        }
        if (request.get("ctContext") != null) {
            payload.put("ctContext", request.get("ctContext"));
        }
        payload.put("doctorQuestion", request.getOrDefault("question", ""));
        payload.put("purpose", "prescription");
        payload.put("drugInventory", buildDrugInventory());
        return payload;
    }

    private void normalizeRequestIdentity(Map<String, Object> request, Map<String, Object> currentRecord) {
        putIfBlank(currentRecord, "patientId", request.get("patientId"));
        putIfBlank(currentRecord, "appointmentId", firstNonBlank(request.get("appointmentId"), request.get("registrationId")));
        putIfBlank(currentRecord, "recordId", firstNonBlank(request.get("medicalRecordId"), request.get("recordId")));
        putIfBlank(currentRecord, "patientName", request.get("patientName"));
        putIfBlank(currentRecord, "doctorId", request.get("doctorId"));
        putIfBlank(currentRecord, "visitDate", request.get("visitDate"));
        Map<String, Object> patient = mapValue(request.get("patient"));
        putIfBlank(currentRecord, "patientId", patient.get("patientId"));
        putIfBlank(currentRecord, "patientName", patient.get("patientName"));
        putIfBlank(currentRecord, "visitDate", firstNonBlank(patient.get("workDate"), patient.get("visitDate")));
    }

    private void putIfBlank(Map<String, Object> target, String key, Object value) {
        if (value == null || stringValue(value).isBlank()) return;
        if (stringValue(target.get(key)).isBlank()) {
            target.put(key, value);
        }
    }

    private List<Map<String, Object>> buildDrugInventory() {
        return drugItemMapper.selectList(new LambdaQueryWrapper<DrugItem>()
                .and(wrapper -> wrapper.eq(DrugItem::getEnabled, true).or().isNull(DrugItem::getEnabled))
                .orderByAsc(DrugItem::getDrugId))
            .stream()
            .map(this::drugToMap)
            .toList();
    }

    private Map<String, Object> drugToMap(DrugItem drug) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("drugId", drug.getDrugId());
        item.put("drugCode", drug.getDrugCode());
        item.put("drugName", drug.getDrugName());
        item.put("drugType", drug.getDrugType());
        item.put("drugDosage", drug.getDrugDosage());
        item.put("specification", drug.getSpecification());
        item.put("unit", drug.getUnit());
        item.put("price", drug.getPrice());
        item.put("drugStock", drug.getDrugStock());
        item.put("manufacturer", drug.getManufacturer());
        item.put("isPrescription", drug.getIsPrescription());
        item.put("isAntibiotic", drug.getIsAntibiotic());
        item.put("enabled", drug.getEnabled());
        item.put("genericName", drug.getGenericName());
        item.put("approvalNumber", drug.getApprovalNumber());
        item.put("indication", drug.getIndication());
        item.put("usageInstructionDefault", drug.getUsageInstructionDefault());
        item.put("contraindication", drug.getContraindication());
        item.put("allergyRisk", drug.getAllergyRisk());
        item.put("precautions", drug.getPrecautions());
        item.put("stockWarningThreshold", drug.getStockWarningThreshold());
        item.put("stockStatus", drug.getStockStatus());
        return item;
    }

    private List<Map<String, Object>> buildPrescriptionCandidates(Map<String, Object> payload, List<String> suggestions, List<Map<String, Object>> drugs) {
        Map<String, Object> record = mapValue(payload.get("record"));
        List<String> names = new ArrayList<>();
        String recordClinicalText = buildPrescriptionClinicalText(payload);
        String aiSuggestionText = String.join("\n", suggestions);
        String joined = aiSuggestionText + "\n" + recordClinicalText;
        String diseaseDirection = diseaseDirection(recordClinicalText);
        List<String> aiSuggestedNames = extractDrugNamesFromSuggestions(aiSuggestionText, drugs);
        names.addAll(aiSuggestedNames);
        addRuleBasedDrugNames(recordClinicalText, names, drugs);
        List<String> blockedNames = new ArrayList<>();
        List<String> filteredNames = new ArrayList<>();
        for (String name : names.stream().distinct().toList()) {
            if (isDrugRelevantToRecord(name, recordClinicalText)) {
                filteredNames.add(name);
            } else {
                blockedNames.add(name);
            }
        }

        List<Map<String, Object>> candidates = new ArrayList<>();
        for (String name : filteredNames.stream().limit(8).toList()) {
            Map<String, Object> drug = findDrugByName(name, drugs);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("aiSuggestedDrugName", name);
            item.put("drugName", drug.isEmpty() ? name : stringValue(drug.get("drugName")));
            item.put("matched", !drug.isEmpty());
            item.put("matchStatus", drug.isEmpty() ? "药库缺失" : "已匹配药品库");
            item.put("stockStatus", drug.isEmpty() ? "药库缺失" : stockStatus(drug, 1));
            item.put("stockWarning", drug.isEmpty() ? "药库缺失 / 需线下购买 / 需管理员维护药品库" : stockWarning(drug, 1));
            item.put("drug", drug.isEmpty() ? null : drug);
            item.put("drugId", drug.get("drugId"));
            item.put("specification", stringValue(drug.get("specification")));
            item.put("unit", stringValue(drug.get("unit")));
            item.put("price", drug.get("price"));
            item.put("availableStock", drug.getOrDefault("drugStock", 0));
            item.put("dosage", defaultDosage(name));
            item.put("frequency", defaultFrequency(name));
            item.put("daysSupply", defaultDays(name));
            item.put("quantity", 1);
            item.put("usageInstruction", defaultUsage(name));
            item.put("note", defaultMedicationNote(name, record));
            item.put("recommendReason", recommendReason(name, record, diseaseDirection));
            item.put("riskWarning", riskWarning(name, record));
            item.put("relevanceStatus", "与" + diseaseDirection + "方向相关");
            candidates.add(item);
        }
        for (String name : blockedNames) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("drugName", name);
            item.put("matched", false);
            item.put("matchStatus", "不相关建议，已拦截");
            item.put("stockStatus", "已拦截");
            item.put("stockWarning", "该药品与当前病历诊断方向不匹配，未进入预选。");
            item.put("recommendReason", "AI 或历史文本中出现该药品，但与当前病历主要诊断方向不一致。");
            item.put("riskWarning", "请医生人工核对，如确有合并症需重新生成或手动开立。");
            item.put("relevanceStatus", "不相关建议，已拦截");
            candidates.add(item);
        }
        return candidates;
    }

    private String buildPrescriptionClinicalText(Map<String, Object> payload) {
        Map<String, Object> record = mapValue(payload.get("record"));
        return stringValue(record.get("chiefComplaint")) + "\n"
            + stringValue(record.get("presentIllness")) + "\n"
            + stringValue(record.get("pastHistory")) + "\n"
            + stringValue(record.get("allergy")) + "\n"
            + stringValue(record.get("presentTreat")) + "\n"
            + stringValue(record.get("physique")) + "\n"
            + stringValue(record.get("diagnosis")) + "\n"
            + stringValue(record.get("proposal")) + "\n"
            + stringValue(record.get("cure")) + "\n"
            + stringValue(record.get("prescriptionText")) + "\n"
            + stringValue(record.get("careful")) + "\n"
            + stringValue(payload.get("ctContext")) + "\n"
            + stringValue(payload.get("doctorQuestion")) + "\n"
            + imagingContextText(listValue(payload.get("imagingStudies")));
    }

    private List<String> extractDrugNamesFromSuggestions(String text, List<Map<String, Object>> drugs) {
        List<String> names = new ArrayList<>();
        for (Map<String, Object> drug : drugs) {
            String name = stringValue(drug.get("drugName"));
            if (!name.isBlank() && text.contains(name)) {
                names.add(name);
            }
        }
        addMentionedDrugAlias(text, names, drugs, "洛索洛芬", "洛索洛芬钠片");
        addMentionedDrugAlias(text, names, drugs, "美洛昔康", "美洛昔康片");
        addMentionedDrugAlias(text, names, drugs, "布洛芬", "布洛芬缓释胶囊");
        addMentionedDrugAlias(text, names, drugs, "双氯芬酸", "双氯芬酸二乙胺乳胶剂");
        addMentionedDrugAlias(text, names, drugs, "奥美拉唑", "奥美拉唑肠溶胶囊");
        addMentionedDrugAlias(text, names, drugs, "铝碳酸镁", "铝碳酸镁咀嚼片");
        addMentionedDrugAlias(text, names, drugs, "甲钴胺", "甲钴胺片");
        addMentionedDrugAlias(text, names, drugs, "乙哌立松", "盐酸乙哌立松片");
        addMentionedDrugAlias(text, names, drugs, "塞来昔布", "塞来昔布胶囊");
        addMentionedDrugAlias(text, names, drugs, "舍曲林", "盐酸舍曲林片");
        addMentionedDrugAlias(text, names, drugs, "艾司西酞普兰", "草酸艾司西酞普兰片");
        addMentionedDrugAlias(text, names, drugs, "氟西汀", "盐酸氟西汀胶囊");
        addMentionedDrugAlias(text, names, drugs, "帕罗西汀", "盐酸帕罗西汀片");
        addMentionedDrugAlias(text, names, drugs, "氟伏沙明", "马来酸氟伏沙明片");
        addMentionedDrugAlias(text, names, drugs, "度洛西汀", "盐酸度洛西汀肠溶胶囊");
        addMentionedDrugAlias(text, names, drugs, "文拉法辛", "盐酸文拉法辛缓释胶囊");
        addMentionedDrugAlias(text, names, drugs, "米氮平", "米氮平片");
        addMentionedDrugAlias(text, names, drugs, "曲唑酮", "盐酸曲唑酮片");
        addMentionedDrugAlias(text, names, drugs, "利培酮", "利培酮片");
        addMentionedDrugAlias(text, names, drugs, "奥氮平", "奥氮平片");
        addMentionedDrugAlias(text, names, drugs, "喹硫平", "富马酸喹硫平片");
        addMentionedDrugAlias(text, names, drugs, "阿立哌唑", "阿立哌唑片");
        addMentionedDrugAlias(text, names, drugs, "氨磺必利", "氨磺必利片");
        addMentionedDrugAlias(text, names, drugs, "碳酸锂", "碳酸锂片");
        addMentionedDrugAlias(text, names, drugs, "丙戊酸钠", "丙戊酸钠缓释片");
        addMentionedDrugAlias(text, names, drugs, "拉莫三嗪", "拉莫三嗪片");
        addMentionedDrugAlias(text, names, drugs, "丁螺环酮", "盐酸丁螺环酮片");
        return names;
    }

    private void addRuleBasedDrugNames(String text, List<String> names, List<Map<String, Object>> drugs) {
        String normalized = text.toLowerCase(Locale.ROOT);
        if (containsAny(normalized, "腰", "椎间盘", "椎管", "下肢", "放射痛", "跛行", "神经根")) {
            addPreferredDrugNames(names, drugs, "洛索洛芬钠片", "美洛昔康片", "双氯芬酸二乙胺乳胶剂", "布洛芬缓释胶囊", "甲钴胺片", "盐酸乙哌立松片");
        } else if (containsAny(normalized, "疼痛", "头痛")) {
            addPreferredDrugNames(names, drugs, "洛索洛芬钠片", "布洛芬缓释胶囊");
        }
        if (containsAny(normalized, "发热", "感冒", "咽痛")) {
            addPreferredDrugNames(names, drugs, "对乙酰氨基酚片", "布洛芬缓释胶囊", "感冒清热颗粒", "蒲地蓝消炎口服液");
        }
        if (containsAny(normalized, "抑郁", "焦虑", "惊恐", "强迫", "睡眠差", "失眠", "精神分裂", "幻觉", "妄想", "躁狂", "双相", "心境")) {
            addPreferredPsychiatricDrugNames(normalized, names, drugs);
        }
        if (containsAny(normalized, "皮炎", "瘙痒", "荨麻疹", "过敏性鼻炎", "鼻塞", "流涕", "喷嚏")) {
            addPreferredDrugNames(names, drugs, "氯雷他定片", "布地奈德鼻喷雾剂");
        }
        if (!containsAny(normalized, "腰", "椎间盘", "椎管", "下肢", "放射痛", "跛行", "神经根")
            && containsAny(normalized, "腹泻", "胃", "腹痛", "反酸", "胃炎", "溃疡", "呕吐")) {
            addPreferredDrugNames(names, drugs, "蒙脱石散", "奥美拉唑肠溶胶囊", "铝碳酸镁咀嚼片", "多潘立酮片");
        }
    }

    private boolean isDrugRelevantToRecord(String drugName, String clinicalText) {
        String text = clinicalText.toLowerCase(Locale.ROOT);
        boolean lumbar = containsAny(text, "腰", "椎间盘", "椎管", "下肢", "放射痛", "跛行", "神经根");
        boolean gastrointestinal = hasActiveGastrointestinalContext(text);
        if (lumbar) {
            if (isGastrointestinalDrug(drugName)) {
                return gastrointestinal;
            }
            return isLumbarRelatedDrug(drugName);
        }
        return true;
    }

    private boolean hasActiveGastrointestinalContext(String text) {
        boolean mentioned = containsAny(text, "胃痛", "上腹痛", "腹痛", "腹泻", "反酸", "胃炎", "胃溃疡", "呕吐", "消化道症状");
        boolean negated = containsAny(text, "无上腹痛", "无腹痛", "无腹泻", "无反酸", "无呕吐", "否认消化道", "无消化道");
        return mentioned && !negated;
    }

    private boolean isLumbarRelatedDrug(String drugName) {
        return containsAny(drugName,
            "洛索洛芬", "美洛昔康", "布洛芬", "双氯芬酸", "塞来昔布",
            "甲钴胺", "乙哌立松", "普瑞巴林", "加巴喷丁"
        );
    }

    private boolean isGastrointestinalDrug(String drugName) {
        return containsAny(drugName, "奥美拉唑", "蒙脱石", "铝碳酸镁", "多潘立酮", "雷贝拉唑", "泮托拉唑");
    }

    private String diseaseDirection(String clinicalText) {
        String text = clinicalText.toLowerCase(Locale.ROOT);
        if (containsAny(text, "腰", "椎间盘", "椎管", "下肢", "放射痛", "跛行", "神经根")) {
            return "腰椎/骨科疼痛";
        }
        if (containsAny(text, "发热", "感冒", "咽痛", "咳嗽", "呼吸")) {
            return "呼吸道/感染";
        }
        if (containsAny(text, "胃", "腹痛", "腹泻", "反酸", "呕吐")) {
            return "消化系统";
        }
        if (containsAny(text, "抑郁", "焦虑", "惊恐", "强迫", "睡眠差", "失眠", "精神分裂", "幻觉", "妄想", "躁狂", "双相", "心境")) {
            return "精神心理";
        }
        if (containsAny(text, "皮炎", "瘙痒", "荨麻疹", "过敏性鼻炎", "鼻塞", "流涕", "喷嚏")) {
            return "过敏/皮肤黏膜";
        }
        return "当前病历";
    }

    private String imagingContextText(List<Map<String, Object>> imagingStudies) {
        List<String> parts = new ArrayList<>();
        for (Map<String, Object> study : imagingStudies) {
            Map<String, Object> aiReport = mapValue(study.get("aiReport"));
            parts.add(stringValue(study.get("bodyPart")));
            parts.add(stringValue(study.get("studyDescription")));
            parts.add(stringValue(aiReport.get("findings")));
            parts.add(stringValue(aiReport.get("impression")));
            parts.add(stringValue(aiReport.get("maskSummary")));
        }
        return String.join("\n", parts);
    }

    private void addPreferredDrugNames(List<String> names, List<Map<String, Object>> drugs, String... candidates) {
        for (String candidate : candidates) {
            names.add(candidate);
        }
    }

    private void addPreferredPsychiatricDrugNames(String normalizedText, List<String> names, List<Map<String, Object>> drugs) {
        if (containsAny(normalizedText, "自杀", "自伤", "轻生", "意识异常", "严重激越", "冲动伤人")) {
            return;
        }
        if (containsAny(normalizedText, "幻觉", "妄想", "精神分裂")) {
            addPreferredDrugNames(names, drugs, "利培酮片", "奥氮平片", "富马酸喹硫平片", "阿立哌唑片");
            return;
        }
        if (containsAny(normalizedText, "躁狂", "双相", "心境")) {
            addPreferredDrugNames(names, drugs, "碳酸锂片", "丙戊酸钠缓释片", "拉莫三嗪片");
            return;
        }
        if (containsAny(normalizedText, "抑郁", "焦虑", "惊恐", "强迫")) {
            addPreferredDrugNames(names, drugs, "盐酸舍曲林片", "草酸艾司西酞普兰片", "盐酸度洛西汀肠溶胶囊", "盐酸丁螺环酮片");
        }
        if (containsAny(normalizedText, "睡眠差", "失眠")) {
            addPreferredDrugNames(names, drugs, "米氮平片", "盐酸曲唑酮片");
        }
    }

    private void addMentionedDrugAlias(String text, List<String> names, List<Map<String, Object>> drugs, String alias, String canonicalName) {
        if (!text.contains(alias)) return;
        Map<String, Object> matched = findDrugByName(canonicalName, drugs);
        names.add(matched.isEmpty() ? canonicalName : stringValue(matched.get("drugName")));
    }

    private Map<String, Object> findDrugByName(String name, List<Map<String, Object>> drugs) {
        String target = normalizeDrugName(name);
        for (Map<String, Object> drug : drugs) {
            if (normalizeDrugName(stringValue(drug.get("drugName"))).equals(target)) {
                return drug;
            }
        }
        for (Map<String, Object> drug : drugs) {
            if (normalizeDrugName(stringValue(drug.get("genericName"))).equals(target)) {
                return drug;
            }
        }
        for (Map<String, Object> drug : drugs) {
            String candidate = normalizeDrugName(stringValue(drug.get("drugName")));
            if (!target.isBlank() && (candidate.contains(target) || target.contains(candidate))) {
                return drug;
            }
        }
        return new LinkedHashMap<>();
    }

    private Map<String, Object> enrichPrescriptionCandidate(Map<String, Object> raw, List<Map<String, Object>> drugs) {
        Map<String, Object> item = new LinkedHashMap<>(raw);
        Map<String, Object> drug = mapValue(item.get("drug"));
        String requestedName = stringValue(firstNonBlank(
            item.get("aiSuggestedDrugName"),
            item.get("requestedDrugName"),
            item.get("drugName"),
            mapValue(item.get("drug")).get("drugName"),
            mapValue(item.get("drug")).get("genericName")
        ));
        if (!drug.isEmpty() && !requestedName.isBlank() && !drugNameCompatible(requestedName, drug)) {
            log.warn("Prescription AI drug payload mismatch blocked requestedName={}, payloadDrugId={}, payloadDrugName={}",
                safeSummary(requestedName, 32),
                drug.get("drugId"),
                safeSummary(drug.get("drugName"), 32));
            drug = new LinkedHashMap<>();
        }
        if (drug.isEmpty()) {
            drug = findDrugByName(requestedName, drugs);
        }
        if (drug.isEmpty() && item.get("drugId") != null) {
            String drugId = stringValue(item.get("drugId"));
            Map<String, Object> drugById = drugs.stream()
                .filter(candidate -> drugId.equals(stringValue(candidate.get("drugId"))))
                .findFirst()
                .orElse(new LinkedHashMap<>());
            if (!drugById.isEmpty() && (requestedName.isBlank() || drugNameCompatible(requestedName, drugById))) {
                drug = drugById;
            } else if (!drugById.isEmpty()) {
                log.warn("Prescription AI stale drugId blocked requestedName={}, staleDrugId={}, staleDrugName={}",
                    safeSummary(requestedName, 32),
                    drugId,
                    safeSummary(drugById.get("drugName"), 32));
            }
        }
        boolean matched = !drug.isEmpty() || Boolean.TRUE.equals(item.get("matched"));
        int quantity = Math.max(1, intValue(item.get("quantity"), 1));
        item.put("matched", matched && !drug.isEmpty());
        item.put("matchStatus", !drug.isEmpty() ? "已匹配药品库" : "药库缺失或药品ID与推荐名称不一致");
        item.put("drug", drug.isEmpty() ? null : drug);
        item.put("drugId", !drug.isEmpty() ? drug.get("drugId") : null);
        item.put("aiSuggestedDrugName", requestedName.isBlank() ? firstNonBlank(item.get("aiSuggestedDrugName"), item.get("drugName")) : requestedName);
        item.put("drugName", !drug.isEmpty() ? drug.get("drugName") : requestedName);
        item.put("specification", !drug.isEmpty() ? stringValue(drug.get("specification")) : stringValue(item.get("specification")));
        item.put("unit", !drug.isEmpty() ? stringValue(drug.get("unit")) : stringValue(item.get("unit")));
        item.put("manufacturer", !drug.isEmpty() ? stringValue(drug.get("manufacturer")) : stringValue(item.get("manufacturer")));
        item.put("precautions", !drug.isEmpty() ? stringValue(drug.get("precautions")) : stringValue(item.get("precautions")));
        item.put("availableStock", !drug.isEmpty() ? drug.getOrDefault("drugStock", 0) : 0);
        item.put("price", !drug.isEmpty() ? drug.get("price") : null);
        item.put("quantity", quantity);
        item.put("stockStatus", drug.isEmpty() ? "药库缺失" : stockStatus(drug, quantity));
        item.put("stockWarning", drug.isEmpty() ? "药库缺失 / 需线下购买 / 需管理员维护药品库" : stockWarning(drug, quantity));
        item.putIfAbsent("recommendReason", "由医生确认后用于当前处方预选。");
        item.putIfAbsent("riskWarning", riskWarning(stringValue(item.get("drugName")), new LinkedHashMap<>()));
        return item;
    }

    private boolean drugNameCompatible(String requestedName, Map<String, Object> drug) {
        String requested = normalizeDrugName(requestedName);
        if (requested.isBlank() || drug.isEmpty()) {
            return false;
        }
        for (Object candidateValue : Arrays.asList(drug.get("drugName"), drug.get("genericName"))) {
            String candidate = normalizeDrugName(stringValue(candidateValue));
            if (!candidate.isBlank() && (requested.equals(candidate) || requested.contains(candidate) || candidate.contains(requested))) {
                return true;
            }
        }
        return false;
    }

    private Map<String, Object> normalizePrescriptionAiResponse(Map<String, Object> aiResponse, Map<String, Object> payload, List<Map<String, Object>> candidates, String mode) {
        Map<String, Object> record = mapValue(payload.get("record"));
        List<Map<String, Object>> matched = candidates.stream()
            .filter(item -> Boolean.TRUE.equals(item.get("matched")))
            .toList();
        List<Map<String, Object>> missing = candidates.stream()
            .filter(item -> !Boolean.TRUE.equals(item.get("matched")))
            .toList();
        List<String> stockWarnings = candidates.stream()
            .map(item -> stringValue(item.get("stockWarning")))
            .filter(text -> !text.isBlank() && !"库存充足".equals(text))
            .toList();
        List<String> contraindicationWarnings = buildContraindicationWarnings(record, candidates);
        List<String> usageNotes = new ArrayList<>(stringListValue(aiResponse.get("prescriptionSuggestions")));
        if (usageNotes.isEmpty()) {
            usageNotes.add("处方建议已根据当前病历、诊断和药品库存生成，必须由医生审核后加入预选并保存。");
        }
        String diagnosisBasis = diagnosisBasis(payload);
        List<String> reasoningNotes = new ArrayList<>();
        reasoningNotes.add("疾病方向：" + diseaseDirection(diagnosisBasis));
        reasoningNotes.add("药品已按当前病历诊断方向、药品库匹配状态和库存状态进行二次校验。");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", prescriptionSummary(record, matched, missing, mode));
        result.put("diagnosisBasis", diagnosisBasis);
        result.put("matchedDrugs", matched);
        result.put("missingDrugs", missing);
        result.put("stockWarnings", stockWarnings);
        result.put("contraindicationWarnings", contraindicationWarnings);
        result.put("usageNotes", usageNotes);
        result.put("reasoningNotes", reasoningNotes);
        result.put("allDrugs", candidates);
        result.put("disclaimer", "AI 生成内容仅供医生参考，处方必须由医生审核后生效。");
        result.put("requestId", payload.get("requestId"));
        result.put("patientId", record.get("patientId"));
        result.put("appointmentId", payload.get("appointmentId"));
        result.put("recordId", record.get("recordId"));
        result.put("medicalRecordId", record.get("recordId"));
        result.put("patientName", record.get("patientName"));
        result.put("visitDate", payload.get("visitDate"));
        result.put("doctorId", payload.get("doctorId"));
        result.put("context", Map.of(
            "record", record,
            "examOrders", payload.getOrDefault("examOrders", List.of()),
            "imagingStudies", payload.getOrDefault("imagingStudies", List.of()),
            "prescriptions", payload.getOrDefault("prescriptions", List.of()),
            "drugInventoryCount", listValue(payload.get("drugInventory")).size()
        ));
        return result;
    }

    private String prescriptionSummary(Map<String, Object> record, List<Map<String, Object>> matched, List<Map<String, Object>> missing, String mode) {
        String diagnosis = stringValue(record.get("diagnosis"));
        String complaint = stringValue(record.get("chiefComplaint"));
        String base = diagnosis.isBlank() && complaint.isBlank()
            ? "病历信息不足，请先补充关键病历内容；已基于现有内容生成保守建议。"
            : "已结合当前病历" + (diagnosis.isBlank() ? "" : "、诊断“" + diagnosis + "”") + "生成处方辅助建议。";
        return base + " 已匹配药品 " + matched.size() + " 项，药库缺失 " + missing.size() + " 项。";
    }

    private List<String> buildContraindicationWarnings(Map<String, Object> record, List<Map<String, Object>> candidates) {
        List<String> warnings = new ArrayList<>();
        String allergy = stringValue(record.get("allergy"));
        if (allergy.isBlank()) {
            warnings.add("病历未记录过敏史，保存处方前需补充并核对。");
        } else if (!allergy.contains("否认") && !allergy.contains("无")) {
            warnings.add("患者过敏史：" + allergy + "。请核对推荐药品禁忌和交叉过敏。");
        }
        String names = candidates.stream().map(item -> stringValue(item.get("drugName"))).reduce("", (a, b) -> a + b);
        if (containsAny(names, "布洛芬", "洛索洛芬", "美洛昔康", "阿司匹林")) {
            warnings.add("NSAIDs 类药物需核对消化道溃疡/出血、肾功能、抗凝药合用和妊娠情况。");
        }
        if (containsAny(names, "阿莫西林", "头孢", "地红霉素")) {
            warnings.add("抗菌药物需核对感染证据、药物过敏史和用药指征。");
        }
        if (containsAny(names, "舍曲林", "艾司西酞普兰", "氟西汀", "帕罗西汀", "氟伏沙明", "度洛西汀", "文拉法辛", "米氮平", "曲唑酮")) {
            warnings.add("抗抑郁/抗焦虑药需精神科或有资质医生评估，关注起效延迟、病情变化、自伤风险和停药反应。");
        }
        if (containsAny(names, "利培酮", "奥氮平", "喹硫平", "阿立哌唑", "氨磺必利")) {
            warnings.add("抗精神病药需核对适应证，监测体重、血糖、血脂、锥体外系反应、静坐不能和心电风险。");
        }
        if (containsAny(names, "碳酸锂")) {
            warnings.add("碳酸锂需监测血药浓度、肾功能、甲状腺功能和中毒风险，禁忌证不明确时不得直接开具。");
        }
        if (containsAny(names, "丙戊酸钠")) {
            warnings.add("丙戊酸钠需监测肝功能、血常规，并严格评估妊娠相关风险。");
        }
        if (containsAny(names, "拉莫三嗪")) {
            warnings.add("拉莫三嗪需逐渐加量，必须提示皮疹及严重皮肤反应风险。");
        }
        return warnings;
    }

    private String stockStatus(Map<String, Object> drug, int quantity) {
        long stock = longValue(drug.get("drugStock")) == null ? 0L : longValue(drug.get("drugStock"));
        if (stock < quantity) return "库存不足";
        if (stock <= 20) return "库存紧缺";
        return "库存充足";
    }

    private String stockWarning(Map<String, Object> drug, int quantity) {
        String status = stockStatus(drug, quantity);
        if ("库存充足".equals(status)) return "库存充足";
        return status + "：当前库存 " + stringValue(drug.get("drugStock")) + "，请谨慎加入预选。";
    }

    private String normalizeDrugName(String value) {
        return stringValue(value).replaceAll("[\\s（）()\\-_/]", "").toLowerCase(Locale.ROOT);
    }

    private boolean containsAny(String value, String... keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private String defaultDosage(String name) {
        if (name.contains("布洛芬")) return "0.3g";
        if (name.contains("洛索洛芬")) return "60mg";
        if (name.contains("美洛昔康")) return "7.5mg";
        if (name.contains("氯雷他定")) return "10mg";
        if (name.contains("蒙脱石")) return "3g";
        if (name.contains("奥美拉唑")) return "20mg";
        return "按说明书及病情调整";
    }

    private String defaultFrequency(String name) {
        if (name.contains("氯雷他定") || name.contains("奥美拉唑")) return "每日一次";
        if (name.contains("布洛芬")) return "需要时";
        return "每日两次";
    }

    private int defaultDays(String name) {
        if (name.contains("抗") || name.contains("阿莫西林") || name.contains("头孢")) return 5;
        return 3;
    }

    private String defaultUsage(String name) {
        if (name.contains("乳胶剂") || name.contains("气雾剂") || name.contains("鼻喷")) return "外用";
        return "口服";
    }

    private String defaultMedicationNote(String name, Map<String, Object> record) {
        if (name.contains("布洛芬") || name.contains("洛索洛芬") || name.contains("美洛昔康")) {
            return "用于疼痛/炎症对症处理，需核对胃肠道风险、肾功能和 NSAIDs 禁忌。";
        }
        if (name.contains("奥美拉唑")) {
            return "胃黏膜保护相关用药，需结合症状和合并用药判断。";
        }
        return "请结合诊断、过敏史、禁忌证和药品说明书审核。";
    }

    private String recommendReason(String name, Map<String, Object> record, String diseaseDirection) {
        if (containsAny(name, "洛索洛芬", "美洛昔康", "布洛芬", "双氯芬酸")) {
            return "结合主诉、现病史或诊断中的" + diseaseDirection + "相关疼痛/炎症表现，作为对症镇痛抗炎用药草稿。";
        }
        if (containsAny(name, "氯雷他定", "布地奈德")) {
            return "结合过敏、鼻炎或皮肤黏膜症状，作为抗过敏对症用药草稿。";
        }
        if (isGastrointestinalDrug(name)) {
            return "仅在病历存在消化系统症状或医生明确需要胃黏膜保护时考虑。";
        }
        return "根据当前病历方向和院内药品库匹配生成，需医生最终确认。";
    }

    private String riskWarning(String name, Map<String, Object> record) {
        String allergy = stringValue(record.get("allergy"));
        String base = allergy.isBlank() ? "病历未记录过敏史，保存前需补充核对。" : "已读取过敏史：" + allergy + "。";
        if (containsAny(name, "洛索洛芬", "美洛昔康", "布洛芬", "双氯芬酸")) {
            return base + " NSAIDs 需核对消化道溃疡/出血、肾功能、抗凝药合用和妊娠情况。";
        }
        if (containsAny(name, "阿莫西林", "头孢")) {
            return base + " 抗菌药需核对药物过敏、感染证据和抗菌药物使用指征。";
        }
        return base + " 请结合说明书、禁忌证和合并用药审核。";
    }

    private String diagnosisBasis(Map<String, Object> payload) {
        Map<String, Object> record = mapValue(payload.get("record"));
        String recordBasis = String.join("；", Arrays.asList(
                stringValue(record.get("chiefComplaint")),
                stringValue(record.get("presentIllness")),
                stringValue(record.get("pastHistory")),
                stringValue(record.get("presentTreat")),
                stringValue(record.get("physique")),
                stringValue(record.get("diagnosis")),
                stringValue(record.get("proposal")),
                stringValue(record.get("cure")),
                stringValue(record.get("careful"))
            )).replaceAll("；+", "；").trim();
        String examBasis = listValue(payload.get("examOrders")).stream()
            .map(item -> String.join(" ",
                stringValue(item.get("itemName")),
                stringValue(item.get("examPosition")),
                stringValue(item.get("examNotes")),
                stringValue(item.get("resultSummary")),
                stringValue(item.get("remark"))))
            .filter(text -> !text.isBlank())
            .reduce((left, right) -> left + "；" + right)
            .orElse("");
        String imagingBasis = imagingContextText(listValue(payload.get("imagingStudies")));
        return String.join("；", List.of(recordBasis, examBasis, imagingBasis, stringValue(payload.get("ctContext"))))
            .replaceAll("；+", "；")
            .trim();
    }

    private boolean isTimeoutException(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            String message = String.valueOf(current.getMessage()).toLowerCase(Locale.ROOT);
            if (message.contains("timed out") || message.contains("timeout") || message.contains("read timed out")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private Map<String, Object> buildBaseContext(Long appointmentId, Map<String, Object> currentRecord) {
        if (appointmentId == null) {
            Long requestedRecordId = longValue(firstNonBlank(currentRecord.get("recordId"), currentRecord.get("medicalRecordId")));
            if (requestedRecordId != null) {
                MedicalRecord record = medicalRecordMapper.selectById(requestedRecordId);
                if (record != null) {
                    Map<String, Object> recordPayload = objectMapper.convertValue(record, new TypeReference<Map<String, Object>>() {
                    });
                    recordPayload = mergeCurrentRecord(recordPayload, currentRecord);
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("appointmentId", record.getAppointmentId());
                    payload.put("record", recordPayload);
                    payload.put("examOrders", List.of());
                    payload.put("imagingStudies", List.of());
                    payload.put("prescriptions", List.of());
                    return payload;
                }
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("appointmentId", null);
            payload.put("record", new LinkedHashMap<>(currentRecord));
            payload.put("examOrders", List.of());
            payload.put("imagingStudies", List.of());
            payload.put("prescriptions", List.of());
            return payload;
        }
        MedicalRecord record = medicalRecordMapper.selectOne(new LambdaQueryWrapper<MedicalRecord>()
            .eq(MedicalRecord::getAppointmentId, appointmentId));
        if (record == null) {
            Map<String, Object> currentOnly = new LinkedHashMap<>(currentRecord);
            if (currentOnly.isEmpty()) {
                throw new RuntimeException("病历不存在，请先创建病历后再使用 AI 辅助诊疗");
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("appointmentId", appointmentId);
            payload.put("record", currentOnly);
            payload.put("examOrders", List.of());
            payload.put("imagingStudies", List.of());
            payload.put("prescriptions", List.of());
            return payload;
        }

        List<Map<String, Object>> examOrders = jdbcTemplate.query("""
            SELECT exam_order_id, exam_item_id, item_name, exam_position, exam_notes, status, result_summary, remark, ordered_at, result_time
            FROM exam_order
            WHERE record_id = :recordId
            ORDER BY ordered_at DESC NULLS LAST, exam_order_id DESC
            """, new MapSqlParameterSource("recordId", record.getRecordId()), (rs, rowNum) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("examOrderId", rs.getLong("exam_order_id"));
            item.put("examItemId", rs.getLong("exam_item_id"));
            item.put("itemName", rs.getString("item_name"));
            item.put("examPosition", rs.getString("exam_position"));
            item.put("examNotes", rs.getString("exam_notes"));
            item.put("status", rs.getString("status"));
            item.put("resultSummary", rs.getString("result_summary"));
            item.put("remark", rs.getString("remark"));
            item.put("orderedAt", rs.getTimestamp("ordered_at"));
            item.put("resultTime", rs.getTimestamp("result_time"));
            return item;
        });

        List<Map<String, Object>> imagingStudies = jdbcTemplate.query("""
            SELECT s.study_id, s.exam_order_id, s.study_date, s.body_part, s.modality, s.status, s.study_description,
                   r.report_id, r.findings, r.impression, r.mask_summary, r.report_url
            FROM imaging_study s
            LEFT JOIN ai_report r ON r.study_id = s.study_id
            JOIN exam_order eo ON eo.exam_order_id = s.exam_order_id
            WHERE eo.record_id = :recordId
            ORDER BY s.study_date DESC NULLS LAST, s.study_id DESC
            """, new MapSqlParameterSource("recordId", record.getRecordId()), (rs, rowNum) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("studyId", rs.getLong("study_id"));
            item.put("examOrderId", rs.getLong("exam_order_id"));
            item.put("studyDate", rs.getTimestamp("study_date"));
            item.put("bodyPart", rs.getString("body_part"));
            item.put("modality", rs.getString("modality"));
            item.put("status", rs.getString("status"));
            item.put("studyDescription", rs.getString("study_description"));
            Map<String, Object> aiReport = new LinkedHashMap<>();
            aiReport.put("reportId", rs.getObject("report_id"));
            aiReport.put("findings", rs.getString("findings"));
            aiReport.put("impression", rs.getString("impression"));
            aiReport.put("maskSummary", rs.getString("mask_summary"));
            aiReport.put("reportUrl", rs.getString("report_url"));
            item.put("aiReport", aiReport);
            return item;
        });

        List<Prescription> existingPrescriptions = prescriptionMapper.selectList(new LambdaQueryWrapper<Prescription>()
            .eq(Prescription::getRecordId, record.getRecordId()));
        List<Map<String, Object>> prescriptionPayload = new ArrayList<>();
        for (Prescription prescription : existingPrescriptions) {
            Map<String, Object> item = objectMapper.convertValue(prescription, new TypeReference<Map<String, Object>>() {
            });
            prescriptionPayload.add(item);
        }

        Map<String, Object> recordPayload = objectMapper.convertValue(record, new TypeReference<Map<String, Object>>() {
        });
        recordPayload = mergeCurrentRecord(recordPayload, currentRecord);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("appointmentId", appointmentId);
        payload.put("record", recordPayload);
        payload.put("examOrders", examOrders);
        payload.put("imagingStudies", imagingStudies);
        payload.put("prescriptions", prescriptionPayload);
        return payload;
    }

    private List<Map<String, Object>> imagingStudiesForRecord(Long recordId, String relationType) {
        return jdbcTemplate.query("""
            SELECT s.study_id, s.exam_order_id, eo.record_id, mr.appointment_id, s.patient_id,
                   s.study_date, s.body_part, s.modality, s.status, s.study_description,
                   eo.item_name, eo.result_summary,
                   r.report_id, r.findings, r.impression, r.mask_summary, r.report_url, r.generated_at, r.updated_at
            FROM imaging_study s
            JOIN exam_order eo ON eo.exam_order_id = s.exam_order_id
            JOIN medical_record mr ON mr.record_id = eo.record_id
            LEFT JOIN ai_report r ON r.study_id = s.study_id
            WHERE eo.record_id = :recordId
            ORDER BY s.study_date DESC NULLS LAST, s.study_id DESC
            """, new MapSqlParameterSource("recordId", recordId), (rs, rowNum) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("studyId", rs.getLong("study_id"));
            item.put("examOrderId", rs.getLong("exam_order_id"));
            item.put("recordId", rs.getLong("record_id"));
            item.put("appointmentId", rs.getLong("appointment_id"));
            item.put("patientId", rs.getLong("patient_id"));
            item.put("studyDate", rs.getTimestamp("study_date"));
            item.put("bodyPart", rs.getString("body_part"));
            item.put("modality", rs.getString("modality"));
            item.put("status", rs.getString("status"));
            item.put("studyDescription", rs.getString("study_description"));
            item.put("itemName", rs.getString("item_name"));
            item.put("resultSummary", rs.getString("result_summary"));
            item.put("relationType", relationType);
            item.put("report", reportMap(rs));
            return item;
        });
    }

    private Map<String, Object> reportMap(java.sql.ResultSet rs) throws java.sql.SQLException {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("reportId", rs.getObject("report_id"));
        report.put("status", rs.getObject("report_id") == null ? "NONE" : "DRAFT");
        report.put("sourceLabel", rs.getObject("report_id") == null ? "仅有影像，尚无报告" : "报告草稿，待审核");
        report.put("findings", rs.getString("findings"));
        report.put("impression", rs.getString("impression"));
        report.put("recommendation", rs.getString("mask_summary"));
        report.put("reportUrl", rs.getString("report_url"));
        report.put("generatedAt", rs.getTimestamp("generated_at"));
        report.put("updatedAt", rs.getTimestamp("updated_at"));
        return report;
    }

    private boolean hasText(Object value) {
        return value != null && !String.valueOf(value).isBlank();
    }

    private void validatePrescriptionIdentity(Map<String, Object> request, Map<String, Object> record) {
        String requestedPatientId = stringValue(firstNonBlank(request.get("patientId"), mapValue(request.get("patient")).get("patientId")));
        String requestedAppointmentId = stringValue(firstNonBlank(request.get("appointmentId"), request.get("registrationId")));
        String requestedRecordId = stringValue(firstNonBlank(request.get("medicalRecordId"), request.get("recordId")));
        String recordPatientId = stringValue(record.get("patientId"));
        String recordAppointmentId = stringValue(record.get("appointmentId"));
        String recordId = stringValue(record.get("recordId"));
        if (!requestedPatientId.isBlank() && !recordPatientId.isBlank() && !requestedPatientId.equals(recordPatientId)) {
            throw new RuntimeException("请求患者与病历患者不一致，已停止生成处方");
        }
        if (!requestedAppointmentId.isBlank() && !recordAppointmentId.isBlank() && !requestedAppointmentId.equals(recordAppointmentId)) {
            throw new RuntimeException("请求挂号与病历挂号不一致，已停止生成处方");
        }
        if (!requestedRecordId.isBlank() && !recordId.isBlank() && !requestedRecordId.equals(recordId)) {
            throw new RuntimeException("请求病历ID与实际病历不一致，已停止生成处方");
        }
    }

    private void assertPrescriptionRecordUsable(Map<String, Object> record) {
        boolean hasContent = Arrays.asList(
                record.get("chiefComplaint"),
                record.get("presentIllness"),
                record.get("diagnosis"),
                record.get("proposal"),
                record.get("cure"),
                record.get("physique")
            ).stream()
            .map(this::stringValue)
            .anyMatch(text -> text.length() >= 4);
        if (!hasContent) {
            throw new RuntimeException("当前病历信息不足，请先完善病历后再生成处方。");
        }
    }

    private String safeSummary(Object value, int maxLength) {
        String text = stringValue(value).replaceAll("\\s+", " ").trim();
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "...";
    }

    private Map<String, Object> mergeCurrentRecord(Map<String, Object> savedRecord, Map<String, Object> currentRecord) {
        Map<String, Object> merged = new LinkedHashMap<>(savedRecord);
        if (currentRecord == null || currentRecord.isEmpty()) {
            return merged;
        }
        currentRecord.forEach((key, value) -> {
            if (value == null) return;
            String text = value instanceof String ? ((String) value).trim() : String.valueOf(value);
            if (!text.isBlank()) {
                merged.put(key, value);
            } else if (!merged.containsKey(key)) {
                merged.put(key, "");
            }
        });
        return merged;
    }

    private Map<String, Object> firstNonEmptyMap(Object... values) {
        for (Object value : values) {
            Map<String, Object> map = mapValue(value);
            if (!map.isEmpty()) {
                return map;
            }
        }
        return new LinkedHashMap<>();
    }

    private Object firstNonBlank(Object... values) {
        for (Object value : values) {
            if (value != null && !String.valueOf(value).trim().isBlank()) {
                return value;
            }
        }
        return null;
    }

    private Long longValue(Object value) {
        if (value == null || String.valueOf(value).trim().isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private int intValue(Object value, int fallback) {
        if (value == null || stringValue(value).isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(stringValue(value));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private Map<String, Integer> recordFieldSummary(Map<String, Object> record) {
        Map<String, Integer> summary = new LinkedHashMap<>();
        for (String field : List.of("chiefComplaint", "presentIllness", "pastHistory", "allergy", "presentTreat", "physique", "diagnosis", "proposal", "cure", "prescriptionText", "careful")) {
            summary.put(field, stringValue(record.get(field)).length());
        }
        return summary;
    }

    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> raw)) {
            return new LinkedHashMap<>();
        }
        return objectMapper.convertValue(raw, new TypeReference<>() {
        });
    }

    private Map<String, Object> normalizeTriageResponse(
        Map<String, Object> response,
        List<DepartmentDTO> departments,
        List<Map<String, Object>> departmentPayload
    ) {
        Map<String, Object> recommendation = mapValue(response.get("recommendation"));
        String departmentName = stringValue(response.get("recommendedDepartmentName"));
        if (departmentName.isBlank()) {
            departmentName = stringValue(recommendation.get("departmentName"));
        }
        String explicitDepartmentId = stringValue(response.get("recommendedDepartmentId"));
        if (explicitDepartmentId.isBlank()) {
            explicitDepartmentId = stringValue(recommendation.get("departmentId"));
        }
        String reason = stringValue(response.get("reason"));
        if (reason.isBlank()) {
            reason = stringValue(recommendation.get("reason"));
        }
        boolean emergencySuggested = booleanValue(response.get("emergencySuggested"))
            || booleanValue(recommendation.get("emergencySuggested"))
            || "EMERGENCY".equalsIgnoreCase(stringValue(response.get("stage")));
        List<String> questionsToAsk = stringListValue(response.get("questionsToAsk"));
        if (questionsToAsk.isEmpty()) {
            questionsToAsk = stringListValue(response.get("followUpQuestions"));
        }
        List<String> emergencyWarnings = stringListValue(response.get("emergencyWarnings"));
        if (!emergencyWarnings.isEmpty()) {
            emergencySuggested = true;
        }
        String riskLevel = normalizeRiskLevel(firstNonBlank(response.get("riskLevel"), recommendation.get("riskLevel")));
        if (emergencySuggested) {
            riskLevel = "HIGH";
        }
        String riskLabel = riskLabel(riskLevel);
        String riskReason = stringValue(firstNonBlank(response.get("riskReason"), recommendation.get("riskReason"), reason));
        String urgencyLevel = normalizeUrgencyLevel(firstNonBlank(response.get("urgencyLevel"), recommendation.get("urgencyLevel")));
        String recommendedRegistrationLevel = normalizeRegistrationLevel(firstNonBlank(
            response.get("recommendedRegistrationLevel"),
            recommendation.get("recommendedRegistrationLevel")
        ));
        if (emergencySuggested) {
            urgencyLevel = "EMERGENCY";
            recommendedRegistrationLevel = "EMERGENCY";
        } else if (!riskLevel.isBlank()) {
            if (urgencyLevel.isBlank()) {
                urgencyLevel = defaultUrgencyLevel(riskLevel);
            }
            if (recommendedRegistrationLevel.isBlank()) {
                recommendedRegistrationLevel = defaultRegistrationLevel(riskLevel);
            }
        }
        String suggestedVisitTime = stringValue(firstNonBlank(response.get("suggestedVisitTime"), recommendation.get("suggestedVisitTime")));
        if (suggestedVisitTime.isBlank() && !urgencyLevel.isBlank()) {
            suggestedVisitTime = defaultSuggestedVisitTime(urgencyLevel, riskLevel);
        }
        String registrationReason = stringValue(firstNonBlank(response.get("registrationReason"), recommendation.get("registrationReason")));
        if (registrationReason.isBlank() && !recommendedRegistrationLevel.isBlank()) {
            registrationReason = defaultRegistrationReason(recommendedRegistrationLevel, riskLevel, emergencySuggested);
        }
        String departmentId = resolveDepartmentId(departments, departmentPayload, explicitDepartmentId, departmentName);
        boolean preselectable = !departmentId.isBlank();

        Map<String, Object> normalizedRecommendation = new LinkedHashMap<>();
        normalizedRecommendation.put("departmentName", departmentName);
        normalizedRecommendation.put("departmentId", departmentId);
        normalizedRecommendation.put("reason", reason);
        normalizedRecommendation.put("riskLevel", riskLevel);
        normalizedRecommendation.put("riskLabel", riskLabel);
        normalizedRecommendation.put("riskReason", riskReason);
        normalizedRecommendation.put("urgencyLevel", urgencyLevel);
        normalizedRecommendation.put("suggestedVisitTime", suggestedVisitTime);
        normalizedRecommendation.put("recommendedRegistrationLevel", recommendedRegistrationLevel);
        normalizedRecommendation.put("registrationReason", registrationReason);
        normalizedRecommendation.put("emergencySuggested", emergencySuggested);
        normalizedRecommendation.put("emergencyWarnings", emergencyWarnings);
        normalizedRecommendation.put("preselectable", preselectable);

        Map<String, Object> normalized = new LinkedHashMap<>(response);
        normalized.put("recommendedDepartmentName", departmentName);
        normalized.put("recommendedDepartmentId", departmentId);
        normalized.put("reason", reason);
        normalized.put("riskLevel", riskLevel);
        normalized.put("riskLabel", riskLabel);
        normalized.put("riskReason", riskReason);
        normalized.put("urgencyLevel", urgencyLevel);
        normalized.put("suggestedVisitTime", suggestedVisitTime);
        normalized.put("recommendedRegistrationLevel", recommendedRegistrationLevel);
        normalized.put("registrationReason", registrationReason);
        normalized.put("emergencySuggested", emergencySuggested);
        normalized.put("questionsToAsk", questionsToAsk);
        normalized.put("followUpQuestions", questionsToAsk);
        normalized.put("emergencyWarnings", emergencyWarnings);
        normalized.put("recommendation", normalizedRecommendation);
        normalized.putIfAbsent("disclaimer", "AI 风险评估仅用于辅助导诊，不构成医学诊断。若症状突然加重或出现胸痛、呼吸困难、意识障碍、肢体无力、大量出血等情况，请立即前往急诊。");
        return normalized;
    }

    private String normalizeRiskLevel(Object value) {
        String riskLevel = stringValue(value).toUpperCase(Locale.ROOT);
        if ("HIGH".equals(riskLevel) || "MEDIUM".equals(riskLevel) || "LOW".equals(riskLevel)) {
            return riskLevel;
        }
        if (!riskLevel.isBlank()) {
            log.warn("Illegal triage riskLevel ignored: {}", riskLevel);
        }
        return "";
    }

    private String normalizeUrgencyLevel(Object value) {
        String urgencyLevel = stringValue(value).toUpperCase(Locale.ROOT);
        if (List.of("EMERGENCY", "URGENT", "SOON", "ROUTINE").contains(urgencyLevel)) {
            return urgencyLevel;
        }
        return "";
    }

    private String normalizeRegistrationLevel(Object value) {
        String registrationLevel = stringValue(value).toUpperCase(Locale.ROOT);
        if (List.of("EMERGENCY", "SPECIALIST", "ASSOCIATE_SPECIALIST", "GENERAL").contains(registrationLevel)) {
            return registrationLevel;
        }
        return "";
    }

    private String riskLabel(String riskLevel) {
        return switch (riskLevel) {
            case "HIGH" -> "高风险";
            case "MEDIUM" -> "中风险";
            case "LOW" -> "低风险";
            default -> "";
        };
    }

    private String defaultUrgencyLevel(String riskLevel) {
        return switch (riskLevel) {
            case "HIGH" -> "URGENT";
            case "MEDIUM" -> "SOON";
            case "LOW" -> "ROUTINE";
            default -> "";
        };
    }

    private String defaultRegistrationLevel(String riskLevel) {
        return switch (riskLevel) {
            case "HIGH" -> "SPECIALIST";
            case "MEDIUM" -> "ASSOCIATE_SPECIALIST";
            case "LOW" -> "GENERAL";
            default -> "";
        };
    }

    private String defaultSuggestedVisitTime(String urgencyLevel, String riskLevel) {
        if ("EMERGENCY".equals(urgencyLevel)) {
            return "建议立即前往急诊或拨打急救电话";
        }
        return switch (riskLevel) {
            case "HIGH" -> "建议尽快就医，当天或最早可预约时间就诊";
            case "MEDIUM" -> "建议1至3天内预约就诊";
            case "LOW" -> "可常规预约门诊，症状加重时重新评估";
            default -> "";
        };
    }

    private String defaultRegistrationReason(String registrationLevel, String riskLevel, boolean emergencySuggested) {
        if (emergencySuggested || "EMERGENCY".equals(registrationLevel)) {
            return "存在急诊危险信号，急诊处置优先于普通预约号源。";
        }
        return switch (registrationLevel) {
            case "SPECIALIST" -> "当前风险较高，建议优先选择专家号、主任医师号或较高级别号源尽快评估。";
            case "ASSOCIATE_SPECIALIST" -> "当前风险为中风险，建议优先考虑专家号或副主任医师号，并结合排班、费用和剩余号源选择。";
            case "GENERAL" -> "当前风险较低，可优先选择价格合理、时间较近且剩余号源充足的普通号。";
            default -> riskLevel.isBlank() ? "" : "请结合当前风险等级、科室排班和费用手动确认号源。";
        };
    }

    private String resolveDepartmentId(
        List<DepartmentDTO> departments,
        List<Map<String, Object>> departmentPayload,
        String explicitDepartmentId,
        String departmentName
    ) {
        if (!explicitDepartmentId.isBlank() && departmentIdExists(departments, departmentPayload, explicitDepartmentId)) {
            return explicitDepartmentId;
        }
        if (departmentName.isBlank()) {
            return "";
        }

        String exactMatchId = findExactDepartmentId(departments, departmentPayload, departmentName);
        if (!exactMatchId.isBlank()) {
            return exactMatchId;
        }
        return findFuzzyDepartmentId(departments, departmentPayload, departmentName);
    }

    private boolean departmentIdExists(List<DepartmentDTO> departments, List<Map<String, Object>> departmentPayload, String departmentId) {
        for (DepartmentDTO department : departments) {
            if (departmentId.equals(String.valueOf(department.getDeptId()))) {
                return true;
            }
        }
        for (Map<String, Object> department : departmentPayload) {
            if (departmentId.equals(stringValue(department.get("deptId")))) {
                return true;
            }
        }
        return false;
    }

    private String findExactDepartmentId(List<DepartmentDTO> departments, List<Map<String, Object>> departmentPayload, String departmentName) {
        String target = normalizeDepartmentName(departmentName);
        for (DepartmentDTO department : departments) {
            if (normalizeDepartmentName(department.getDeptName()).equals(target)) {
                return String.valueOf(department.getDeptId());
            }
        }
        for (Map<String, Object> department : departmentPayload) {
            if (normalizeDepartmentName(stringValue(department.get("deptName"))).equals(target)) {
                return stringValue(department.get("deptId"));
            }
        }
        return "";
    }

    private String findFuzzyDepartmentId(List<DepartmentDTO> departments, List<Map<String, Object>> departmentPayload, String departmentName) {
        String target = normalizeDepartmentName(departmentName);
        String matchedId = "";
        int bestLength = -1;

        for (DepartmentDTO department : departments) {
            String candidateName = normalizeDepartmentName(department.getDeptName());
            if (isFuzzyDepartmentMatch(candidateName, target) && candidateName.length() > bestLength) {
                matchedId = String.valueOf(department.getDeptId());
                bestLength = candidateName.length();
            }
        }
        for (Map<String, Object> department : departmentPayload) {
            String candidateName = normalizeDepartmentName(stringValue(department.get("deptName")));
            if (isFuzzyDepartmentMatch(candidateName, target) && candidateName.length() > bestLength) {
                matchedId = stringValue(department.get("deptId"));
                bestLength = candidateName.length();
            }
        }
        return matchedId;
    }

    private boolean isFuzzyDepartmentMatch(String candidate, String target) {
        if (candidate.isBlank() || target.isBlank()) {
            return false;
        }
        return candidate.contains(target) || target.contains(candidate);
    }

    private String normalizeDepartmentName(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private List<Map<String, Object>> listValue(Object value) {
        if (!(value instanceof List<?> raw)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : raw) {
            if (item instanceof Map<?, ?> map) {
                result.add(objectMapper.convertValue(map, new TypeReference<>() {
                }));
            }
        }
        return result;
    }

    private List<String> stringListValue(Object value) {
        if (!(value instanceof List<?> raw)) {
            return List.of();
        }
        return raw.stream()
            .map(this::stringValue)
            .filter(item -> !item.isBlank())
            .toList();
    }

    private boolean booleanValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        return "true".equalsIgnoreCase(stringValue(value));
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }
}
