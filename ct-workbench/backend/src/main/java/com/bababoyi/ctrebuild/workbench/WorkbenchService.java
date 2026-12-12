package com.bababoyi.ctrebuild.workbench;

import com.bababoyi.ctrebuild.ai.AiDtos;
import com.bababoyi.ctrebuild.auth.CurrentUserContextHolder;
import com.bababoyi.ctrebuild.model.PageResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
public class WorkbenchService {
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public WorkbenchService(NamedParameterJdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public PageResponse<Map<String, Object>> searchRecords(WorkbenchDtos.RecordSearchQuery query) {
        int page = Math.max(1, query.page());
        int size = Math.max(1, Math.min(query.size() <= 0 ? 20 : query.size(), 100));
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("limit", size).addValue("offset", (page - 1) * size);
        String where = buildSearchWhere(query, params);
        String base = """
            FROM medical_record mr
            WHERE EXISTS (
                SELECT 1
                FROM exam_order eo
                JOIN imaging_study s ON s.exam_order_id = eo.exam_order_id
                WHERE eo.record_id = mr.record_id
            )
            """ + where;
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + base, params, Long.class);
        String sql = """
            SELECT mr.record_id, mr.appointment_id, mr.patient_id, mr.patient_name,
                   mr.doctor_id, mr.doctor_name, mr.chief_complaint, mr.present_illness,
                   mr.past_history, mr.diagnosis, mr.ai_suggestion, mr.status,
                   mr.created_at, mr.updated_at
            %s
            ORDER BY mr.updated_at DESC NULLS LAST, mr.created_at DESC NULLS LAST
            LIMIT :limit OFFSET :offset
            """.formatted(base);
        List<Map<String, Object>> items = jdbc.query(sql, params, (rs, rowNum) -> {
            Map<String, Object> item = recordRow(rs);
            Long recordId = rs.getLong("record_id");
            item.put("examOrders", examOrders(recordId));
            List<Map<String, Object>> studies = studiesByRecord(recordId, false);
            item.put("imagingStudies", studies);
            item.put("hasImaging", !studies.isEmpty());
            item.put("hasCtImage", !studies.isEmpty());
            item.put("hasImage", !studies.isEmpty());
            item.put("latestStudy", studies.isEmpty() ? null : studies.get(0));
            return item;
        });
        return new PageResponse<>(items, page, size, total == null ? 0 : total);
    }

    public Map<String, Object> latestPatientImaging(long patientId) {
        List<Map<String, Object>> rows = jdbc.query("""
            SELECT mr.record_id, mr.appointment_id, mr.patient_id, mr.patient_name,
                   s.study_id, s.exam_order_id, s.study_date, s.body_part, s.modality,
                   s.status, s.study_description, s.study_path,
                   COALESCE(s.source_type, df.source_type, 'dicom') AS source_type,
                   COALESCE(s.file_path, df.original_path, s.study_path) AS file_path
            FROM medical_record mr
            JOIN exam_order eo ON eo.record_id = mr.record_id
            JOIN imaging_study s ON s.exam_order_id = eo.exam_order_id
            LEFT JOIN LATERAL (
                SELECT original_path, source_type
                FROM dicom_file
                WHERE study_id = s.study_id
                ORDER BY file_id
                LIMIT 1
            ) df ON TRUE
            WHERE mr.patient_id = :patientId
            ORDER BY s.study_date DESC NULLS LAST, s.study_id DESC
            LIMIT 1
            """, new MapSqlParameterSource("patientId", patientId), (rs, rowNum) -> mapOf(
            "recordId", rs.getLong("record_id"),
            "appointmentId", getNullableLong(rs, "appointment_id"),
            "patientId", rs.getLong("patient_id"),
            "patientName", rs.getString("patient_name"),
            "studyId", rs.getLong("study_id"),
            "imagingStudyId", rs.getLong("study_id"),
            "examOrderId", rs.getLong("exam_order_id"),
            "studyDate", timestamp(rs, "study_date"),
            "bodyPart", rs.getString("body_part"),
            "modality", rs.getString("modality"),
            "status", rs.getString("status"),
            "studyDescription", rs.getString("study_description"),
            "studyPath", rs.getString("study_path"),
            "filePath", rs.getString("file_path"),
            "sourceType", rs.getString("source_type")
        ));
        return rows.isEmpty()
            ? Map.of("hasImaging", false, "hasCtImage", false, "hasImage", false, "patientId", patientId)
            : withHasImaging(rows.get(0));
    }

    public Map<String, Object> imagingAvailability(long patientId, Long appointmentId, Long recordId) {
        List<Map<String, Object>> current = findCurrentVisitStudies(patientId, appointmentId, recordId, null, null, 20);
        List<Map<String, Object>> historical = findHistoricalStudies(patientId, appointmentId, recordId, 20);
        Map<String, Object> latestCurrent = current.isEmpty() ? null : current.get(0);
        Map<String, Object> latestHistorical = historical.isEmpty() ? null : historical.get(0);
        String entryType = !current.isEmpty() ? "CURRENT_VISIT" : (!historical.isEmpty() ? "HISTORICAL" : "NONE");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("patientId", patientId);
        result.put("appointmentId", appointmentId);
        result.put("recordId", recordId);
        result.put("hasCurrentVisitImaging", !current.isEmpty());
        result.put("currentStudyCount", current.size());
        result.put("hasHistoricalImaging", !historical.isEmpty());
        result.put("historicalStudyCount", historical.size());
        result.put("imagingEntryType", entryType);
        result.put("latestCurrentStudy", latestCurrent);
        result.put("latestHistoricalStudy", latestHistorical);
        result.put("latestHistoricalStudyDate", latestHistorical == null ? null : latestHistorical.get("studyDate"));
        result.put("latestHistoricalBodyPart", latestHistorical == null ? null : latestHistorical.get("bodyPart"));
        result.put("entryStudy", latestCurrent != null ? latestCurrent : latestHistorical);
        result.put("hasImaging", !"NONE".equals(entryType));
        result.put("hasCtImage", !"NONE".equals(entryType));
        result.put("hasImage", !"NONE".equals(entryType));
        return result;
    }

    public Map<String, Object> entryContext(long patientId, Long appointmentId, Long recordId, Long examOrderId, Long studyId, String seriesId, String caseId) {
        List<Map<String, Object>> candidates = findCurrentVisitStudies(patientId, appointmentId, recordId, examOrderId, studyId, 1);
        String sourceType = "CURRENT_VISIT";
        if (candidates.isEmpty() && studyId != null) {
            candidates = findHistoricalStudies(patientId, appointmentId, recordId, 50).stream()
                .filter(item -> Objects.equals(asLong(item.get("studyId")), studyId))
                .toList();
            sourceType = "HISTORICAL";
        }
        if (candidates.isEmpty() && studyId == null) {
            candidates = findHistoricalStudies(patientId, appointmentId, recordId, 1);
            sourceType = candidates.isEmpty() ? "NONE" : "HISTORICAL";
        }
        if (candidates.isEmpty()) {
            throw new IllegalArgumentException("未找到匹配的 CT 影像入口，或 patientId/recordId/examOrderId/studyId 不一致");
        }
        Map<String, Object> study = candidates.get(0);
        Long resolvedRecordId = asLong(study.get("recordId"));
        Long resolvedStudyId = asLong(study.get("studyId"));
        if (recordId != null && !Objects.equals(recordId, resolvedRecordId)) {
            throw new IllegalArgumentException("recordId 与 studyId 不匹配");
        }
        if (examOrderId != null && !Objects.equals(examOrderId, asLong(study.get("examOrderId")))) {
            throw new IllegalArgumentException("examOrderId 与 studyId 不匹配");
        }
        Map<String, Object> context = recordContext(resolvedRecordId);
        if (resolvedStudyId != null && context.get("imagingStudies") instanceof List<?> rawStudies) {
            List<Map<String, Object>> ordered = new ArrayList<>();
            for (Object item : rawStudies) {
                if (item instanceof Map<?, ?> map && Objects.equals(asLong(map.get("studyId")), resolvedStudyId)) {
                    ordered.add(new LinkedHashMap<>((Map<String, Object>) map));
                }
            }
            for (Object item : rawStudies) {
                if (item instanceof Map<?, ?> map && !Objects.equals(asLong(map.get("studyId")), resolvedStudyId)) {
                    ordered.add(new LinkedHashMap<>((Map<String, Object>) map));
                }
            }
            context.put("imagingStudies", ordered);
        }
        context.put("entry", Map.of(
            "sourceType", sourceType,
            "patientId", patientId,
            "appointmentId", appointmentId,
            "recordId", resolvedRecordId,
            "examOrderId", study.get("examOrderId"),
            "studyId", resolvedStudyId,
            "seriesId", seriesId == null ? "" : seriesId,
            "caseId", caseId == null ? "" : caseId
        ));
        return context;
    }

    public PageResponse<Map<String, Object>> searchPatients(WorkbenchDtos.PatientSearchQuery query) {
        int page = Math.max(1, query.page());
        int size = Math.max(1, Math.min(query.size() <= 0 ? 20 : query.size(), 100));
        MapSqlParameterSource params = new MapSqlParameterSource()
            .addValue("limit", size)
            .addValue("offset", (page - 1) * size);
        String where = buildPatientSearchWhere(query, params);
        String from = """
            FROM medical_record mr
            JOIN exam_order eo ON eo.record_id = mr.record_id
            JOIN imaging_study s ON s.exam_order_id = eo.exam_order_id
            LEFT JOIN ct_patient cp ON cp.hospital_patient_id = mr.patient_id
            WHERE 1 = 1
            """ + where;
        Long total = jdbc.queryForObject("SELECT COUNT(DISTINCT mr.patient_id) " + from, params, Long.class);
        List<Map<String, Object>> items = jdbc.query("""
            SELECT mr.patient_id,
                   COALESCE(MAX(NULLIF(cp.patient_name, '')), MAX(mr.patient_name)) AS patient_name,
                   MAX(cp.gender) AS gender,
                   MAX(cp.birthday) AS birthday,
                   MAX(cp.phone) AS phone,
                   MAX(cp.id_card_no) AS id_card_no,
                   NULL::varchar AS blood_type,
                   MAX(cp.case_number) AS case_number,
                   MAX(cp.source_type) AS patient_source_type,
                   (SELECT COUNT(*) FROM medical_record all_mr WHERE all_mr.patient_id = mr.patient_id) AS record_count,
                   COUNT(DISTINCT s.study_id) AS study_count,
                   COUNT(DISTINCT eo.exam_order_id) AS exam_order_count,
                   MAX(s.study_date) AS latest_study_date,
                   MAX(mr.updated_at) AS latest_record_time
            %s
            GROUP BY mr.patient_id
            ORDER BY MAX(s.study_date) DESC NULLS LAST, MAX(mr.updated_at) DESC NULLS LAST, mr.patient_id
            LIMIT :limit OFFSET :offset
            """.formatted(from), params, (rs, rowNum) -> {
            Map<String, Object> row = patientSummaryRow(rs);
            Map<String, Object> latest = latestPatientImaging(asLong(row.get("patientId")));
            redactStudyPaths(latest);
            row.put("latestStudy", latest.getOrDefault("hasImaging", false).equals(Boolean.TRUE) ? latest : null);
            row.put("latestBodyPart", latest.get("bodyPart"));
            row.put("latestModality", latest.get("modality"));
            row.put("latestSourceType", latest.get("sourceType"));
            row.put("status", latest.getOrDefault("status", "暂无影像"));
            return row;
        });
        return new PageResponse<>(items, page, size, total == null ? 0 : total);
    }

    public Map<String, Object> patientDetail(long patientId) {
        List<Map<String, Object>> rows = jdbc.query("""
            SELECT mr.patient_id,
                   COALESCE(MAX(NULLIF(cp.patient_name, '')), MAX(mr.patient_name)) AS patient_name,
                   MAX(cp.gender) AS gender,
                   MAX(cp.birthday) AS birthday,
                   MAX(cp.phone) AS phone,
                   MAX(cp.id_card_no) AS id_card_no,
                   NULL::varchar AS blood_type,
                   MAX(cp.case_number) AS case_number,
                   NULL::text AS allergy_history,
                   NULL::text AS patient_past_history,
                   NULL::text AS current_medication,
                   NULL::text AS chronic_disease,
                   NULL::text AS patient_remark,
                   MAX(cp.source_type) AS patient_source_type,
                   (SELECT COUNT(*) FROM medical_record all_mr WHERE all_mr.patient_id = mr.patient_id) AS record_count,
                   COUNT(DISTINCT s.study_id) AS study_count,
                   COUNT(DISTINCT eo.exam_order_id) AS exam_order_count,
                   MAX(s.study_date) AS latest_study_date,
                   MAX(mr.updated_at) AS latest_record_time,
                   (ARRAY_REMOVE(ARRAY_AGG(mr.diagnosis ORDER BY mr.updated_at DESC NULLS LAST), NULL))[1] AS latest_diagnosis
            FROM medical_record mr
            JOIN exam_order eo ON eo.record_id = mr.record_id
            JOIN imaging_study s ON s.exam_order_id = eo.exam_order_id
            LEFT JOIN ct_patient cp ON cp.hospital_patient_id = mr.patient_id
            WHERE mr.patient_id = :patientId
            GROUP BY mr.patient_id
            """, new MapSqlParameterSource("patientId", patientId), (rs, rowNum) -> {
            Map<String, Object> row = patientSummaryRow(rs);
            row.put("allergyHistory", rs.getString("allergy_history"));
            row.put("pastHistory", firstNonBlank(rs.getString("patient_past_history"), ""));
            row.put("currentMedication", rs.getString("current_medication"));
            row.put("chronicDisease", rs.getString("chronic_disease"));
            row.put("remark", rs.getString("patient_remark"));
            row.put("currentDiagnosis", rs.getString("latest_diagnosis"));
            return row;
        });
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("患者不存在或暂无影像检查: " + patientId);
        }
        Map<String, Object> detail = rows.get(0);
        detail.put("records", patientRecords(patientId));
        detail.put("imagingStudies", patientImagingStudies(patientId, true));
        return detail;
    }

    public List<Map<String, Object>> patientRecords(long patientId) {
        return jdbc.query("""
            SELECT record_id, appointment_id, patient_id, patient_name, doctor_id, doctor_name,
                   chief_complaint, present_illness, past_history, diagnosis, ai_suggestion,
                   proposal, cure, careful, status, created_at, updated_at
            FROM medical_record
            WHERE patient_id = :patientId
            ORDER BY updated_at DESC NULLS LAST, created_at DESC NULLS LAST, record_id DESC
            """, new MapSqlParameterSource("patientId", patientId), (rs, rowNum) -> {
            Map<String, Object> row = recordRow(rs);
            row.put("proposal", rs.getString("proposal"));
            row.put("cure", rs.getString("cure"));
            row.put("careful", rs.getString("careful"));
            row.put("examOrders", examOrders(rs.getLong("record_id")));
            row.put("imagingStudies", studiesByRecord(rs.getLong("record_id"), false));
            return row;
        });
    }

    public List<Map<String, Object>> patientImagingStudies(long patientId, boolean includeSeries) {
        List<Map<String, Object>> studies = jdbc.query("""
            SELECT s.study_id, s.exam_order_id, s.patient_id, s.study_date, s.body_part, s.modality, s.status,
                   s.study_description, s.study_path, COALESCE(s.source_type, 'dicom') AS source_type,
                   COALESCE(s.file_path, s.study_path) AS file_path,
                   eo.record_id, eo.item_name, eo.exam_position, eo.ordered_at, eo.result_summary,
                   mr.patient_name, mr.doctor_id, mr.doctor_name, mr.status AS record_status
            FROM imaging_study s
            JOIN exam_order eo ON eo.exam_order_id = s.exam_order_id
            JOIN medical_record mr ON mr.record_id = eo.record_id
            WHERE s.patient_id = :patientId
            ORDER BY s.study_date DESC NULLS LAST, s.study_id DESC
            """, new MapSqlParameterSource("patientId", patientId), (rs, rowNum) -> {
            Map<String, Object> row = mapOf(
                "studyId", rs.getLong("study_id"),
                "imagingStudyId", rs.getLong("study_id"),
                "examOrderId", rs.getLong("exam_order_id"),
                "recordId", rs.getLong("record_id"),
                "patientId", rs.getLong("patient_id"),
                "patientName", rs.getString("patient_name"),
                "studyDate", timestamp(rs, "study_date"),
                "bodyPart", rs.getString("body_part"),
                "modality", rs.getString("modality"),
                "status", rs.getString("status"),
                "studyDescription", rs.getString("study_description"),
                "studyPath", rs.getString("study_path"),
                "filePath", rs.getString("file_path"),
                "sourceType", rs.getString("source_type"),
                "itemName", rs.getString("item_name"),
                "examPosition", rs.getString("exam_position"),
                "orderedAt", timestamp(rs, "ordered_at"),
                "resultSummary", rs.getString("result_summary"),
                "doctorId", getNullableLong(rs, "doctor_id"),
                "doctorName", rs.getString("doctor_name"),
                "recordStatus", rs.getString("record_status")
            );
            Map<String, Object> enriched = withResolvedNiftiPaths(row);
            redactStudyPaths(enriched);
            return enriched;
        });
        if (includeSeries) {
            for (Map<String, Object> study : studies) {
                Long studyId = asLong(study.get("studyId"));
                List<Map<String, Object>> series = studySeries(studyId);
                study.put("series", series);
                study.put("seriesCount", series.size());
                study.put("imageCount", series.stream().mapToLong(item -> {
                    Long count = asLong(item.get("imageCount"));
                    return count == null ? 0L : count;
                }).sum());
                study.put("aiReport", aiReport(studyId));
                study.put("reportStatus", study.get("aiReport") == null ? "未生成" : "已生成");
                study.put("aiStatus", study.get("aiReport") == null ? "未分析" : "已有AI提示");
            }
        }
        return studies;
    }

    public List<Map<String, Object>> studySeries(long studyId) {
        Map<String, Object> study = jdbc.queryForObject("""
            SELECT study_id, patient_id, body_part, modality, status, study_description,
                   COALESCE(source_type, 'dicom') AS source_type,
                   COALESCE(file_path, study_path) AS file_path,
                   study_path
            FROM imaging_study
            WHERE study_id = :studyId
            """, new MapSqlParameterSource("studyId", studyId), (rs, rowNum) -> mapOf(
            "studyId", rs.getLong("study_id"),
            "patientId", rs.getLong("patient_id"),
            "bodyPart", rs.getString("body_part"),
            "modality", rs.getString("modality"),
            "status", rs.getString("status"),
            "studyDescription", rs.getString("study_description"),
            "sourceType", rs.getString("source_type"),
            "filePath", rs.getString("file_path"),
            "studyPath", rs.getString("study_path")
        ));
        List<Map<String, Object>> rows = jdbc.query("""
            SELECT COALESCE(NULLIF(series_uid, ''), 'SERIES-' || study_id::text) AS series_uid,
                   COALESCE(NULLIF(series_description, ''), COALESCE(source_type, 'dicom') || ' 序列') AS series_description,
                   COALESCE(source_type, 'dicom') AS source_type,
                   COUNT(*) AS image_count,
                   MIN(file_id) AS first_file_id,
                   MIN(original_path) AS first_path,
                   SUM(COALESCE(file_size, 0)) AS total_size,
                   MIN(uploaded_at) AS uploaded_at
            FROM dicom_file
            WHERE study_id = :studyId
            GROUP BY study_id, COALESCE(NULLIF(series_uid, ''), 'SERIES-' || study_id::text),
                     COALESCE(NULLIF(series_description, ''), COALESCE(source_type, 'dicom') || ' 序列'),
                     COALESCE(source_type, 'dicom')
            ORDER BY series_description
            """, new MapSqlParameterSource("studyId", studyId), (rs, rowNum) -> seriesRow(rs, false));
        String sourceType = String.valueOf(study.getOrDefault("sourceType", ""));
        String rawPath = firstNonBlank((String) study.get("filePath"), (String) study.get("studyPath"));
        boolean hasRawNifti = "nifti".equalsIgnoreCase(sourceType) && rawPath != null && !rawPath.isBlank();
        if (hasRawNifti && rows.stream().noneMatch(row -> "original".equals(row.get("dataRole")))) {
            Map<String, Object> raw = new LinkedHashMap<>();
            raw.put("seriesUid", "NIFTI-RAW-" + studyId);
            raw.put("seriesDescription", firstNonBlank((String) study.get("studyDescription"), "NIfTI 原始CT"));
            raw.put("sourceType", "nifti");
            raw.put("imageCount", 1L);
            raw.put("firstFileId", null);
            raw.put("dataPathLabel", safePathLabel(rawPath));
            raw.put("dataStatus", "已登记");
            raw.put("canLoad", true);
            raw.put("dataRole", dataRole(rawPath, true));
            raw.put("isOriginalCt", true);
            raw.put("isDerived", false);
            raw.put("uploadedAt", null);
            rows.add(0, raw);
        }
        return rows;
    }

    private List<Map<String, Object>> findCurrentVisitStudies(long patientId, Long appointmentId, Long recordId, Long examOrderId, Long studyId, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource()
            .addValue("patientId", patientId)
            .addValue("limit", Math.max(1, limit));
        StringBuilder where = new StringBuilder("WHERE mr.patient_id = :patientId");
        if (appointmentId != null) {
            where.append(" AND mr.appointment_id = :appointmentId");
            params.addValue("appointmentId", appointmentId);
        }
        if (recordId != null) {
            where.append(" AND mr.record_id = :recordId");
            params.addValue("recordId", recordId);
        }
        if (examOrderId != null) {
            where.append(" AND eo.exam_order_id = :examOrderId");
            params.addValue("examOrderId", examOrderId);
        }
        if (studyId != null) {
            where.append(" AND s.study_id = :studyId");
            params.addValue("studyId", studyId);
        }
        if (appointmentId == null && recordId == null && examOrderId == null && studyId == null) {
            return List.of();
        }
        return studyEntryRows(where.toString(), params);
    }

    private List<Map<String, Object>> findHistoricalStudies(long patientId, Long appointmentId, Long recordId, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource()
            .addValue("patientId", patientId)
            .addValue("limit", Math.max(1, limit));
        StringBuilder where = new StringBuilder("WHERE mr.patient_id = :patientId");
        if (appointmentId != null) {
            where.append(" AND mr.appointment_id <> :appointmentId");
            params.addValue("appointmentId", appointmentId);
        }
        if (recordId != null) {
            where.append(" AND mr.record_id <> :recordId");
            params.addValue("recordId", recordId);
        }
        return studyEntryRows(where.toString(), params);
    }

    private List<Map<String, Object>> studyEntryRows(String where, MapSqlParameterSource params) {
        List<Map<String, Object>> rows = jdbc.query("""
            SELECT mr.record_id, mr.appointment_id, mr.patient_id, mr.patient_name,
                   eo.exam_order_id, eo.item_name, eo.status AS exam_status,
                   s.study_id, s.study_date, s.body_part, s.modality, s.status,
                   s.study_description, COALESCE(s.source_type, 'dicom') AS source_type,
                   COALESCE(s.file_path, s.study_path) AS file_path, s.study_path
            FROM medical_record mr
            JOIN exam_order eo ON eo.record_id = mr.record_id
            JOIN imaging_study s ON s.exam_order_id = eo.exam_order_id
            %s
            ORDER BY s.study_date DESC NULLS LAST, s.study_id DESC
            LIMIT :limit
            """.formatted(where), params, (rs, rowNum) -> {
            Map<String, Object> row = mapOf(
                "recordId", rs.getLong("record_id"),
                "appointmentId", getNullableLong(rs, "appointment_id"),
                "patientId", rs.getLong("patient_id"),
                "patientName", rs.getString("patient_name"),
                "examOrderId", rs.getLong("exam_order_id"),
                "itemName", rs.getString("item_name"),
                "examStatus", rs.getString("exam_status"),
                "studyId", rs.getLong("study_id"),
                "imagingStudyId", rs.getLong("study_id"),
                "studyDate", timestamp(rs, "study_date"),
                "bodyPart", rs.getString("body_part"),
                "modality", rs.getString("modality"),
                "status", rs.getString("status"),
                "studyDescription", rs.getString("study_description"),
                "sourceType", rs.getString("source_type"),
                "filePath", rs.getString("file_path"),
                "studyPath", rs.getString("study_path")
            );
            Map<String, Object> enriched = withResolvedNiftiPaths(row);
            redactStudyPaths(enriched);
            return enriched;
        });
        return rows;
    }

    public Map<String, Object> recordContext(long recordId) {
        Map<String, Object> record = jdbc.queryForObject("""
            SELECT record_id, appointment_id, patient_id, patient_name, doctor_id, doctor_name,
                   chief_complaint, present_illness, past_history, diagnosis, ai_suggestion,
                   status, created_at, updated_at
            FROM medical_record
            WHERE record_id = :recordId
            """, new MapSqlParameterSource("recordId", recordId), (rs, rowNum) -> recordRow(rs));
        if (record == null) {
            throw new IllegalArgumentException("病历不存在: " + recordId);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("record", record);
        result.put("patient", Map.of("patientId", record.get("patientId"), "patientName", record.get("patientName")));
        result.put("doctor", Map.of("doctorId", record.get("doctorId"), "doctorName", record.get("doctorName")));
        result.put("examOrders", examOrders(recordId));
        result.put("imagingStudies", studiesByRecord(recordId, true));
        result.put("aiSessions", sessions(recordId));
        result.put("imageLoadPaths", imageLoadPaths(recordId));
        return result;
    }

    @Transactional
    public Map<String, Object> saveReport(long recordId, WorkbenchDtos.ReportSaveRequest request) {
        jdbc.update("""
            UPDATE medical_record
            SET chief_complaint = COALESCE(:chiefComplaint, chief_complaint),
                present_illness = COALESCE(:presentIllness, present_illness),
                past_history = COALESCE(:pastHistory, past_history),
                diagnosis = COALESCE(:diagnosis, diagnosis),
                ai_suggestion = CASE WHEN :aiSuggestion IS NULL OR :aiSuggestion = '' THEN ai_suggestion ELSE CAST(:aiSuggestion AS jsonb) END,
                status = :status,
                updated_at = CURRENT_TIMESTAMP
            WHERE record_id = :recordId
            """, new MapSqlParameterSource()
            .addValue("recordId", recordId)
            .addValue("chiefComplaint", request.chiefComplaint())
            .addValue("presentIllness", request.presentIllness())
            .addValue("pastHistory", request.pastHistory())
            .addValue("diagnosis", request.diagnosis())
            .addValue("aiSuggestion", request.aiSuggestion())
            .addValue("status", normalizeStatus(request.status())));

        Long studyId = request.studyId() == null ? firstStudyId(recordId) : request.studyId();
        if (studyId != null) {
            jdbc.update("""
                INSERT INTO ai_report (study_id, findings, impression, mask_summary, report_url, generated_at, updated_at)
                VALUES (:studyId, :findings, :impression, :maskSummary, :reportUrl, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT (study_id)
                DO UPDATE SET findings = EXCLUDED.findings,
                              impression = EXCLUDED.impression,
                              mask_summary = EXCLUDED.mask_summary,
                              report_url = EXCLUDED.report_url,
                              updated_at = CURRENT_TIMESTAMP
                """, new MapSqlParameterSource()
                .addValue("studyId", studyId)
                .addValue("findings", request.findings())
                .addValue("impression", request.impression())
                .addValue("maskSummary", request.maskSummary())
                .addValue("reportUrl", request.reportUrl()));
        }
        if (request.examOrderId() != null) {
            String summary = firstNonBlank(request.impression(), request.findings(), request.diagnosis(), "CT 报告已完成");
            Long resultEmployeeId = CurrentUserContextHolder.get().currentDoctorId();
            if (resultEmployeeId == null) {
                resultEmployeeId = CurrentUserContextHolder.get().currentUserId();
            }
            jdbc.update("""
                UPDATE exam_order
                SET status = 'COMPLETED',
                    result_summary = :resultSummary,
                    result_employee_id = COALESCE(:resultEmployeeId, result_employee_id),
                    result_time = CURRENT_TIMESTAMP,
                    remark = COALESCE(:reportUrl, remark)
                WHERE exam_order_id = :examOrderId
                """, new MapSqlParameterSource()
                .addValue("examOrderId", request.examOrderId())
                .addValue("resultSummary", summary)
                .addValue("resultEmployeeId", resultEmployeeId)
                .addValue("reportUrl", request.reportUrl()));
        }
        return recordContext(recordId);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private String buildPatientSearchWhere(WorkbenchDtos.PatientSearchQuery query, MapSqlParameterSource params) {
        StringBuilder where = new StringBuilder();
        if (query.patientId() != null) {
            where.append(" AND mr.patient_id = :patientId");
            params.addValue("patientId", query.patientId());
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            where.append("""
                 AND (
                    mr.patient_name ILIKE :patientKeyword
                    OR CAST(mr.patient_id AS TEXT) ILIKE :patientKeyword
                    OR CAST(mr.record_id AS TEXT) ILIKE :patientKeyword
                    OR CAST(eo.exam_order_id AS TEXT) ILIKE :patientKeyword
                    OR eo.item_name ILIKE :patientKeyword
                    OR eo.exam_position ILIKE :patientKeyword
                    OR s.body_part ILIKE :patientKeyword
                    OR s.modality ILIKE :patientKeyword
                    OR s.study_description ILIKE :patientKeyword
                    OR COALESCE(s.source_type, '') ILIKE :patientKeyword
                 )
                """);
            params.addValue("patientKeyword", "%" + query.keyword().trim() + "%");
        }
        if (query.bodyPart() != null && !query.bodyPart().isBlank()) {
            where.append(" AND (s.body_part ILIKE :bodyPart OR eo.exam_position ILIKE :bodyPart OR eo.item_name ILIKE :bodyPart)");
            params.addValue("bodyPart", "%" + query.bodyPart().trim() + "%");
        }
        if (query.modality() != null && !query.modality().isBlank()) {
            where.append(" AND s.modality = :modality");
            params.addValue("modality", query.modality().trim().toUpperCase(Locale.ROOT));
        }
        if (query.sourceType() != null && !query.sourceType().isBlank()) {
            where.append(" AND COALESCE(s.source_type, 'dicom') = :sourceType");
            params.addValue("sourceType", query.sourceType().trim().toLowerCase(Locale.ROOT));
        }
        if (query.dateFrom() != null && !query.dateFrom().isBlank()) {
            where.append(" AND s.study_date >= CAST(:dateFrom AS timestamp)");
            params.addValue("dateFrom", query.dateFrom().trim());
        }
        if (query.dateTo() != null && !query.dateTo().isBlank()) {
            where.append(" AND s.study_date < CAST(:dateTo AS timestamp) + INTERVAL '1 day'");
            params.addValue("dateTo", query.dateTo().trim());
        }
        return where.toString();
    }

    @Transactional
    public long ensureSession(Long recordId, Long studyId, Long sessionId) {
        if (recordId == null && studyId == null) {
            return 0;
        }
        if (sessionId != null && sessionId > 0) {
            List<Map<String, Object>> rows = jdbc.queryForList("SELECT session_id, record_id, study_id FROM ai_session WHERE session_id = :sessionId", new MapSqlParameterSource("sessionId", sessionId));
            if (!rows.isEmpty()) {
                Map<String, Object> row = rows.get(0);
                if (Objects.equals(asLong(row.get("record_id")), recordId) && Objects.equals(asLong(row.get("study_id")), studyId)) {
                    return sessionId;
                }
            }
        }
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO ai_session (record_id, study_id, title, created_at, updated_at)
            VALUES (:recordId, :studyId, :title, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            """, new MapSqlParameterSource()
            .addValue("recordId", recordId)
            .addValue("studyId", studyId)
            .addValue("title", "病历 " + (recordId == null ? "-" : recordId) + " AI 会话"), keyHolder, new String[]{"session_id"});
        Number key = keyHolder.getKey();
        return key == null ? 0 : key.longValue();
    }

    @Transactional
    public Map<String, Object> saveAiExchange(long sessionId, WorkbenchDtos.WorkbenchChatRequest request, AiDtos.ChatResponse response) {
        if (sessionId <= 0) {
            return Map.of("sessionId", 0, "reply", response);
        }
        appendMessage(sessionId, request.recordId(), request.studyId(), "user", request.message(), request.pageContext(), request.model());
        appendMessage(sessionId, request.recordId(), request.studyId(), "assistant", response.content(), Map.of("disclaimer", response.disclaimer(), "mock", response.mock()), request.model());
        jdbc.update("UPDATE ai_session SET updated_at = CURRENT_TIMESTAMP WHERE session_id = :sessionId", new MapSqlParameterSource("sessionId", sessionId));
        return Map.of("sessionId", sessionId, "reply", response);
    }

    private void appendMessage(long sessionId, Long recordId, Long studyId, String role, String content, Map<String, Object> context, String model) {
        jdbc.update("""
            INSERT INTO ai_message (session_id, record_id, study_id, role, content, context, model, created_at)
            VALUES (:sessionId, :recordId, :studyId, :role, :content, CAST(:context AS jsonb), :model, CURRENT_TIMESTAMP)
            """, new MapSqlParameterSource()
            .addValue("sessionId", sessionId)
            .addValue("recordId", recordId)
            .addValue("studyId", studyId)
            .addValue("role", role)
            .addValue("content", content == null ? "" : content)
            .addValue("context", toJson(context))
            .addValue("model", model));
    }

    private String buildSearchWhere(WorkbenchDtos.RecordSearchQuery query, MapSqlParameterSource params) {
        StringBuilder where = new StringBuilder();
        if (query.recordId() != null) {
            where.append(" AND mr.record_id = :recordId");
            params.addValue("recordId", query.recordId());
        }
        if (query.appointmentId() != null) {
            where.append(" AND mr.appointment_id = :appointmentId");
            params.addValue("appointmentId", query.appointmentId());
        }
        if (query.patientId() != null) {
            where.append(" AND mr.patient_id = :patientId");
            params.addValue("patientId", query.patientId());
        }
        if (query.doctorId() != null) {
            where.append(" AND mr.doctor_id = :doctorId");
            params.addValue("doctorId", query.doctorId());
        }
        if (query.patientName() != null && !query.patientName().isBlank()) {
            where.append(" AND mr.patient_name ILIKE :patientName");
            params.addValue("patientName", "%" + query.patientName().trim() + "%");
        }
        if (query.status() != null && !query.status().isBlank()) {
            where.append(" AND mr.status = :status");
            params.addValue("status", query.status().trim().toUpperCase(Locale.ROOT));
        }
        if (query.examOrderId() != null) {
            where.append(" AND EXISTS (SELECT 1 FROM exam_order eo WHERE eo.record_id = mr.record_id AND eo.exam_order_id = :examOrderId)");
            params.addValue("examOrderId", query.examOrderId());
        }
        if (query.studyId() != null) {
            where.append(" AND EXISTS (SELECT 1 FROM exam_order eo JOIN imaging_study s ON s.exam_order_id = eo.exam_order_id WHERE eo.record_id = mr.record_id AND s.study_id = :studyId)");
            params.addValue("studyId", query.studyId());
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            where.append("""
                 AND (
                    mr.patient_name ILIKE :keyword
                    OR mr.diagnosis ILIKE :keyword
                    OR mr.chief_complaint ILIKE :keyword
                    OR CAST(mr.record_id AS TEXT) ILIKE :keyword
                    OR EXISTS (
                        SELECT 1
                        FROM exam_order eo
                        LEFT JOIN imaging_study s ON s.exam_order_id = eo.exam_order_id
                        WHERE eo.record_id = mr.record_id
                          AND (eo.item_name ILIKE :keyword OR eo.exam_position ILIKE :keyword OR s.body_part ILIKE :keyword OR CAST(eo.exam_order_id AS TEXT) ILIKE :keyword)
                    )
                 )
                """);
            params.addValue("keyword", "%" + query.keyword().trim() + "%");
        }
        return where.toString();
    }

    private List<Map<String, Object>> examOrders(long recordId) {
        return jdbc.query("""
            SELECT exam_order_id, record_id, exam_item_id, item_name, exam_notes, status, ordered_at, result_summary
            FROM exam_order
            WHERE record_id = :recordId
            ORDER BY ordered_at DESC NULLS LAST, exam_order_id DESC
            """, new MapSqlParameterSource("recordId", recordId), (rs, rowNum) -> mapOf(
            "examOrderId", rs.getLong("exam_order_id"),
            "recordId", rs.getLong("record_id"),
            "examItemId", getNullableLong(rs, "exam_item_id"),
            "itemName", rs.getString("item_name"),
            "examNotes", rs.getString("exam_notes"),
            "status", rs.getString("status"),
            "orderedAt", timestamp(rs, "ordered_at"),
            "resultSummary", rs.getString("result_summary")
        ));
    }

    private List<Map<String, Object>> studiesByRecord(long recordId, boolean includeDicom) {
        List<Map<String, Object>> studies = jdbc.query("""
            SELECT s.study_id, s.exam_order_id, s.patient_id, s.study_date, s.body_part, s.modality, s.status,
                   s.study_description, s.study_path, COALESCE(s.source_type, 'dicom') AS source_type,
                   COALESCE(s.file_path, s.study_path) AS file_path
            FROM imaging_study s
            JOIN exam_order eo ON eo.exam_order_id = s.exam_order_id
            WHERE eo.record_id = :recordId
            ORDER BY s.study_date DESC NULLS LAST, s.study_id DESC
            """, new MapSqlParameterSource("recordId", recordId), (rs, rowNum) -> mapOf(
            "studyId", rs.getLong("study_id"),
            "imagingStudyId", rs.getLong("study_id"),
            "examOrderId", rs.getLong("exam_order_id"),
            "patientId", rs.getLong("patient_id"),
            "studyDate", timestamp(rs, "study_date"),
            "bodyPart", rs.getString("body_part"),
            "modality", rs.getString("modality"),
            "status", rs.getString("status"),
            "studyDescription", rs.getString("study_description"),
            "studyPath", rs.getString("study_path"),
            "filePath", rs.getString("file_path"),
            "sourceType", rs.getString("source_type")
        ));
        studies.replaceAll(this::withResolvedNiftiPaths);
        if (includeDicom) {
            for (Map<String, Object> study : studies) {
                Long studyId = asLong(study.get("studyId"));
                study.put("dicomFiles", dicomFiles(studyId));
                study.put("aiReport", aiReport(studyId));
            }
        }
        return studies;
    }

    private Map<String, Object> withResolvedNiftiPaths(Map<String, Object> study) {
        Object sourceType = study.get("sourceType");
        Object rawPath = study.get("filePath") instanceof String filePath && !filePath.isBlank()
            ? study.get("filePath")
            : study.get("studyPath");
        if (!(rawPath instanceof String text) || text.isBlank()) {
            return study;
        }
        boolean nifti = "nifti".equalsIgnoreCase(String.valueOf(sourceType)) || isNiftiPath(text);
        if (!nifti) {
            return study;
        }
        Map<String, Object> enriched = new LinkedHashMap<>(study);
        String lower = text.toLowerCase(Locale.ROOT);
        boolean labelPath = lower.contains("_seg") || lower.contains("-seg") || lower.contains("_msk")
            || lower.contains("mask") || lower.contains("label") || lower.contains("prediction")
            || lower.contains("vert_msk");
        if (!labelPath) {
            enriched.put("baseImagePath", text);
            enriched.put("labelMapPath", "");
            enriched.put("volumeType", "ct_hu");
            enriched.put("isHU", true);
            return enriched;
        }
        String candidate = findOriginalCtForLabel(Path.of(text));
        boolean found = candidate != null && !candidate.isBlank();
        enriched.put("baseImagePath", found ? candidate : "");
        enriched.put("labelMapPath", text);
        enriched.put("volumeType", found ? "ct_hu" : "label_map");
        enriched.put("isHU", found);
        return enriched;
    }

    private void redactStudyPaths(Map<String, Object> study) {
        if (study == null) return;
        String path = firstNonBlank((String) study.get("baseImagePath"), (String) study.get("filePath"), (String) study.get("studyPath"));
        if (path != null && !path.isBlank()) {
            study.put("dataPathLabel", safePathLabel(path));
        }
        study.remove("studyPath");
        study.remove("filePath");
        study.remove("baseImagePath");
        study.remove("labelMapPath");
    }

    private boolean isNiftiPath(String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        return lower.endsWith(".nii") || lower.endsWith(".nii.gz");
    }

    private String findOriginalCtForLabel(Path labelPath) {
        List<Path> candidates = new ArrayList<>();
        String text = labelPath.toString();
        candidates.add(Path.of(text
            .replace("/derivatives/", "/rawdata/")
            .replace("_seg-vert_msk", "_ct")
            .replace("_seg-subreg", "_ct")
            .replace("_seg", "_ct")
            .replace("_msk", "_ct")
            .replace("_mask", "_ct")
            .replace("_label", "_ct")));
        String fileName = labelPath.getFileName() == null ? "" : labelPath.getFileName().toString();
        String subject = fileName
            .replace("_seg-vert_msk.nii.gz", "")
            .replace("_seg-subreg.nii.gz", "")
            .replace("_seg.nii.gz", "")
            .replace("_msk.nii.gz", "")
            .replace(".nii.gz", "");
        Path cursor = labelPath.getParent();
        while (cursor != null) {
            Path parent = cursor.getParent();
            if (parent != null) {
                candidates.add(parent.resolve("rawdata").resolve(subject).resolve(subject + "_ct.nii.gz"));
                candidates.add(parent.resolve("rawdata").resolve(subject).resolve(subject + "-ct.nii.gz"));
            }
            cursor = parent;
        }
        for (Path candidate : candidates) {
            if (candidate != null && Files.exists(candidate) && Files.isRegularFile(candidate)) {
                return candidate.toString();
            }
        }
        return "";
    }

    private List<Map<String, Object>> dicomFiles(Long studyId) {
        return jdbc.query("""
            SELECT file_id, study_id, patient_id, original_path, file_size, sop_instance_uid, series_uid,
                   series_description, COALESCE(source_type, 'dicom') AS source_type, instance_no, uploaded_at
            FROM dicom_file
            WHERE study_id = :studyId
            ORDER BY series_description NULLS LAST, instance_no NULLS LAST, file_id
            """, new MapSqlParameterSource("studyId", studyId), (rs, rowNum) -> mapOf(
            "fileId", rs.getLong("file_id"),
            "studyId", rs.getLong("study_id"),
            "patientId", rs.getLong("patient_id"),
            "originalPath", rs.getString("original_path"),
            "fileSize", getNullableLong(rs, "file_size"),
            "sopInstanceUid", rs.getString("sop_instance_uid"),
            "seriesUid", rs.getString("series_uid"),
            "seriesDescription", rs.getString("series_description"),
            "sourceType", rs.getString("source_type"),
            "instanceNo", getNullableLong(rs, "instance_no"),
            "uploadedAt", timestamp(rs, "uploaded_at")
        ));
    }

    private Map<String, Object> aiReport(Long studyId) {
        List<Map<String, Object>> rows = jdbc.query("""
            SELECT report_id, study_id, findings, impression, mask_summary, report_url, generated_at, updated_at
            FROM ai_report
            WHERE study_id = :studyId
            ORDER BY updated_at DESC NULLS LAST
            LIMIT 1
            """, new MapSqlParameterSource("studyId", studyId), (rs, rowNum) -> mapOf(
            "reportId", rs.getLong("report_id"),
            "studyId", rs.getLong("study_id"),
            "findings", rs.getString("findings"),
            "impression", rs.getString("impression"),
            "maskSummary", rs.getString("mask_summary"),
            "reportUrl", rs.getString("report_url"),
            "generatedAt", timestamp(rs, "generated_at"),
            "updatedAt", timestamp(rs, "updated_at")
        ));
        return rows.isEmpty() ? null : rows.get(0);
    }

    private List<Map<String, Object>> sessions(long recordId) {
        return jdbc.query("""
            SELECT session_id, record_id, study_id, title, created_at, updated_at
            FROM ai_session
            WHERE record_id = :recordId
            ORDER BY updated_at DESC NULLS LAST
            """, new MapSqlParameterSource("recordId", recordId), (rs, rowNum) -> mapOf(
            "sessionId", rs.getLong("session_id"),
            "recordId", rs.getLong("record_id"),
            "studyId", getNullableLong(rs, "study_id"),
            "title", rs.getString("title"),
            "createdAt", timestamp(rs, "created_at"),
            "updatedAt", timestamp(rs, "updated_at")
        ));
    }

    private List<String> imageLoadPaths(long recordId) {
        List<String> paths = new ArrayList<>();
        for (Map<String, Object> study : studiesByRecord(recordId, true)) {
            Object studyPath = study.get("studyPath");
            if (studyPath instanceof String value && !value.isBlank()) {
                paths.add(value);
            }
            Object dicomFiles = study.get("dicomFiles");
            if (dicomFiles instanceof List<?> files) {
                for (Object file : files) {
                    if (file instanceof Map<?, ?> map) {
                        Object path = map.get("originalPath");
                        if (path instanceof String value && !value.isBlank()) {
                            paths.add(value);
                        }
                    }
                }
            }
        }
        return paths;
    }

    private Long firstStudyId(long recordId) {
        List<Long> rows = jdbc.queryForList("""
            SELECT s.study_id
            FROM imaging_study s
            JOIN exam_order eo ON eo.exam_order_id = s.exam_order_id
            WHERE eo.record_id = :recordId
            ORDER BY s.study_date DESC NULLS LAST, s.study_id DESC
            LIMIT 1
            """, new MapSqlParameterSource("recordId", recordId), Long.class);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return "DRAFT";
        }
        String value = status.trim().toUpperCase(Locale.ROOT);
        return List.of("DRAFT", "COMPLETED", "SUBMITTED", "REVIEWED", "FINALIZED").contains(value) ? value : "DRAFT";
    }

    private Map<String, Object> recordRow(ResultSet rs) throws SQLException {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("recordId", rs.getLong("record_id"));
        row.put("appointmentId", getNullableLong(rs, "appointment_id"));
        row.put("patientId", rs.getLong("patient_id"));
        row.put("patientName", rs.getString("patient_name"));
        row.put("doctorId", rs.getLong("doctor_id"));
        row.put("doctorName", rs.getString("doctor_name"));
        row.put("chiefComplaint", rs.getString("chief_complaint"));
        row.put("presentIllness", rs.getString("present_illness"));
        row.put("pastHistory", rs.getString("past_history"));
        row.put("diagnosis", rs.getString("diagnosis"));
        row.put("aiSuggestion", rs.getString("ai_suggestion"));
        row.put("status", rs.getString("status"));
        row.put("createdAt", timestamp(rs, "created_at"));
        row.put("updatedAt", timestamp(rs, "updated_at"));
        return row;
    }

    private Map<String, Object> patientSummaryRow(ResultSet rs) throws SQLException {
        String birthday = date(rs, "birthday");
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("patientId", rs.getLong("patient_id"));
        row.put("patientName", rs.getString("patient_name"));
        row.put("gender", normalizeGender(rs.getString("gender")));
        row.put("birthday", birthday);
        row.put("age", ageFromBirthday(birthday));
        row.put("phone", maskPhone(rs.getString("phone")));
        row.put("idCardNo", maskIdCard(rs.getString("id_card_no")));
        row.put("bloodType", rs.getString("blood_type"));
        row.put("caseNumber", rs.getString("case_number"));
        row.put("sourceType", rs.getString("patient_source_type"));
        row.put("recordCount", rs.getLong("record_count"));
        row.put("imagingStudyCount", rs.getLong("study_count"));
        row.put("examOrderCount", rs.getLong("exam_order_count"));
        row.put("latestStudyDate", timestamp(rs, "latest_study_date"));
        row.put("latestRecordTime", timestamp(rs, "latest_record_time"));
        return row;
    }

    private Map<String, Object> seriesRow(ResultSet rs, boolean original) throws SQLException {
        String path = rs.getString("first_path");
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("seriesUid", rs.getString("series_uid"));
        row.put("seriesDescription", rs.getString("series_description"));
        row.put("sourceType", rs.getString("source_type"));
        row.put("imageCount", rs.getLong("image_count"));
        row.put("firstFileId", getNullableLong(rs, "first_file_id"));
        row.put("dataPathLabel", safePathLabel(path));
        row.put("dataStatus", path == null || path.isBlank() ? "未登记路径" : "已登记");
        row.put("canLoad", path != null && !path.isBlank());
        row.put("dataRole", dataRole(path, original));
        row.put("isOriginalCt", original || "original".equals(row.get("dataRole")));
        row.put("isDerived", !"original".equals(row.get("dataRole")));
        row.put("totalSize", getNullableLong(rs, "total_size"));
        row.put("uploadedAt", timestamp(rs, "uploaded_at"));
        return row;
    }

    private String dataRole(String path, boolean originalHint) {
        if (originalHint) return "original";
        if (path == null || path.isBlank()) return "unknown";
        String lower = path.toLowerCase(Locale.ROOT);
        if (lower.contains("_seg") || lower.contains("-seg") || lower.contains("_msk") || lower.contains("mask") || lower.contains("label") || lower.contains("prediction") || lower.contains("vert_msk")) {
            return "segmentation";
        }
        if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "preview";
        }
        return "original";
    }

    private String safePathLabel(String path) {
        if (path == null || path.isBlank()) return "";
        String normalized = path.replace('\\', '/');
        String[] parts = normalized.split("/");
        StringBuilder label = new StringBuilder();
        int start = Math.max(0, parts.length - 3);
        for (int i = start; i < parts.length; i += 1) {
            if (parts[i].isBlank()) continue;
            if (!label.isEmpty()) label.append('/');
            label.append(parts[i]);
        }
        return label.toString();
    }

    private String normalizeGender(String value) {
        if (value == null || value.isBlank() || "UNKNOWN".equalsIgnoreCase(value)) return "";
        if ("MALE".equalsIgnoreCase(value)) return "男";
        if ("FEMALE".equalsIgnoreCase(value)) return "女";
        return value;
    }

    private String maskPhone(String value) {
        if (value == null || value.isBlank()) return "";
        String digits = value.trim();
        if (digits.length() < 7) return "****";
        return digits.substring(0, 3) + "****" + digits.substring(digits.length() - 4);
    }

    private String maskIdCard(String value) {
        if (value == null || value.isBlank()) return "";
        String text = value.trim();
        if (text.length() < 8) return "********";
        return text.substring(0, 3) + "***********" + text.substring(text.length() - 4);
    }

    private Integer ageFromBirthday(String birthday) {
        if (birthday == null || birthday.isBlank()) return null;
        try {
            return Math.max(0, java.time.Period.between(LocalDate.parse(birthday), LocalDate.now()).getYears());
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Long getNullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    private static String date(ResultSet rs, String column) throws SQLException {
        java.sql.Date value = rs.getDate(column);
        return value == null ? null : value.toLocalDate().toString();
    }

    private static String timestamp(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    private static Long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            return Long.parseLong(text);
        }
        return null;
    }

    private static Map<String, Object> mapOf(Object... values) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < values.length; i += 2) {
            map.put(String.valueOf(values[i]), values[i + 1]);
        }
        return map;
    }

    private static Map<String, Object> withHasImaging(Map<String, Object> row) {
        row.put("hasImaging", true);
        row.put("hasCtImage", true);
        row.put("hasImage", true);
        row.putIfAbsent("imagingStudyId", row.get("studyId"));
        return row;
    }

    private String toJson(Map<String, Object> value) {
        if (value == null || value.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
