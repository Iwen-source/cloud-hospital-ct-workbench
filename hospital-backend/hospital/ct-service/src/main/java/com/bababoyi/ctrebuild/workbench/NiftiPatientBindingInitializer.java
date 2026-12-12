package com.bababoyi.ctrebuild.workbench;

import com.bababoyi.ctrebuild.config.CtProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
public class NiftiPatientBindingInitializer {
    private static final Logger log = LoggerFactory.getLogger(NiftiPatientBindingInitializer.class);
    private static final long ID_BASE = 880_000_000_000L;
    private static final String BRAIN = "brain";
    private static final String LUNG = "lung";
    private static final String LUMBAR = "lumbar";

    private static final List<String> BRAIN_KEYWORDS = List.of(
        "脑部", "头颅", "颅脑", "头部", "头痛", "头晕", "眩晕", "脑出血", "脑梗", "外伤", "意识障碍", "神经系统", "颅内", "偏瘫", "言语不清"
    );
    private static final List<String> LUNG_KEYWORDS = List.of(
        "肺部", "胸部", "胸痛", "咳嗽", "咳痰", "呼吸困难", "气促", "发热", "肺炎", "肺结节", "支气管", "呼吸道", "咯血", "胸闷"
    );
    private static final List<String> LUMBAR_KEYWORDS = List.of(
        "腰椎", "腰部", "腰痛", "腰背痛", "下肢麻木", "放射痛", "椎间盘突出", "椎管狭窄", "脊柱", "骨科", "坐骨神经"
    );

    private final NamedParameterJdbcTemplate jdbc;
    private final CtProperties properties;

    public NiftiPatientBindingInitializer(NamedParameterJdbcTemplate jdbc, CtProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void bindSampleNiftiStudies() {
        if (!properties.isNiftiAutoBindEnabled()) {
            log.info("Patient CT image auto binding is disabled; skip startup binding.");
            return;
        }
        ensureColumns();
        Path root = Path.of(properties.getDataRoot());
        if (!Files.isDirectory(root)) {
            log.info("CT data root not found, skip patient image binding: {}", root);
            return;
        }

        Map<String, List<ImageCandidate>> candidates = scanImageCandidates(root);
        if (candidates.values().stream().allMatch(List::isEmpty)) {
            log.info("No usable CT image candidates found under {}", root);
            return;
        }

        List<Map<String, Object>> records = candidateRecords();
        Map<String, Integer> cursor = new HashMap<>();
        int bound = 0;
        for (Map<String, Object> record : records) {
            String bodyPart = decideBodyPart(record);
            if (bodyPart == null) {
                continue;
            }
            List<ImageCandidate> partCandidates = candidates.getOrDefault(bodyPart, List.of());
            if (partCandidates.isEmpty()) {
                log.info("No {} CT candidate available for patient={}, record={}", bodyPart, record.get("patient_name"), record.get("record_id"));
                continue;
            }
            int index = cursor.merge(bodyPart, 1, Integer::sum) - 1;
            ImageCandidate image = partCandidates.get(Math.floorMod(index, partCandidates.size()));
            bindRecord(record, image);
            bound += 1;
        }
        log.info("Patient CT image binding completed, records={}, bound={}, brainCandidates={}, lungCandidates={}, lumbarCandidates={}, at={}",
            records.size(), bound,
            candidates.getOrDefault(BRAIN, List.of()).size(),
            candidates.getOrDefault(LUNG, List.of()).size(),
            candidates.getOrDefault(LUMBAR, List.of()).size(),
            LocalDateTime.now());
    }

    private void ensureColumns() {
        jdbc.getJdbcTemplate().execute("ALTER TABLE imaging_study ADD COLUMN IF NOT EXISTS source_type VARCHAR(32) DEFAULT 'dicom'");
        jdbc.getJdbcTemplate().execute("ALTER TABLE imaging_study ADD COLUMN IF NOT EXISTS file_path TEXT");
        jdbc.getJdbcTemplate().execute("ALTER TABLE dicom_file ADD COLUMN IF NOT EXISTS source_type VARCHAR(32) DEFAULT 'dicom'");
    }

    private List<Map<String, Object>> candidateRecords() {
        return jdbc.queryForList("""
            SELECT mr.record_id, mr.appointment_id, mr.patient_id, mr.patient_name, mr.doctor_id, mr.doctor_name,
                   mr.chief_complaint, mr.present_illness, mr.past_history, mr.physique, mr.present_treat,
                   mr.diagnosis, mr.proposal, mr.cure, mr.careful,
                   COALESCE(STRING_AGG(CONCAT_WS(' ', eo.item_name, eo.exam_position, eo.exam_notes, eo.result_summary), ' '), '') AS exam_text
            FROM medical_record mr
            LEFT JOIN exam_order eo ON eo.record_id = mr.record_id
            WHERE NOT EXISTS (
                SELECT 1
                FROM imaging_study s
                JOIN exam_order bound_eo ON bound_eo.exam_order_id = s.exam_order_id
                WHERE bound_eo.record_id = mr.record_id
            )
            GROUP BY mr.record_id, mr.appointment_id, mr.patient_id, mr.patient_name, mr.doctor_id, mr.doctor_name,
                     mr.chief_complaint, mr.present_illness, mr.past_history, mr.physique, mr.present_treat,
                     mr.diagnosis, mr.proposal, mr.cure, mr.careful
            ORDER BY mr.updated_at DESC NULLS LAST, mr.record_id DESC
            """, Map.of());
    }

    private Map<String, List<ImageCandidate>> scanImageCandidates(Path root) {
        Map<String, List<ImageCandidate>> result = new LinkedHashMap<>();
        result.put(BRAIN, new ArrayList<>());
        result.put(LUNG, new ArrayList<>());
        result.put(LUMBAR, new ArrayList<>());

        Map<Path, Integer> dicomDirs = new HashMap<>();
        try (Stream<Path> stream = Files.walk(root)) {
            stream.filter(Files::isRegularFile).forEach(path -> {
                if (isNifti(path) && isUsefulVolume(path)) {
                    String bodyPart = detectNiftiBodyPart(path);
                    if (bodyPart != null) {
                        result.get(bodyPart).add(new ImageCandidate(path.toAbsolutePath().normalize(), bodyPart, "nifti", fileSize(path)));
                    }
                    return;
                }
                if (isDicom(path) && isUsefulDicom(path)) {
                    Path dir = path.getParent().toAbsolutePath().normalize();
                    dicomDirs.merge(dir, 1, Integer::sum);
                }
            });
        } catch (IOException ex) {
            log.warn("Scan CT images failed: {}", ex.getMessage());
        }

        dicomDirs.entrySet().stream()
            .filter(entry -> entry.getValue() >= 3)
            .map(Map.Entry::getKey)
            .filter(this::looksLikeBrainDicomDir)
            .sorted(Comparator.comparing(Path::toString))
            .forEach(dir -> result.get(BRAIN).add(new ImageCandidate(dir, BRAIN, "dicom", 0L)));

        result.replaceAll((key, value) -> value.stream()
            .sorted(Comparator.comparing(item -> item.path().toString()))
            .limit(48)
            .collect(Collectors.toCollection(ArrayList::new)));
        log.info("Scanned CT candidates: brain={}, lung={}, lumbar={}",
            result.get(BRAIN).size(), result.get(LUNG).size(), result.get(LUMBAR).size());
        return result;
    }

    private String decideBodyPart(Map<String, Object> record) {
        String exam = text(record.get("exam_text"));
        String diagnosis = text(record.get("diagnosis"));
        String all = String.join(" ",
            exam,
            diagnosis,
            text(record.get("chief_complaint")),
            text(record.get("present_illness")),
            text(record.get("past_history")),
            text(record.get("physique")),
            text(record.get("present_treat")),
            text(record.get("proposal")),
            text(record.get("cure")),
            text(record.get("careful"))
        ).toLowerCase(Locale.ROOT);

        Map<String, Integer> score = new HashMap<>();
        score.put(BRAIN, score(all, BRAIN_KEYWORDS) + score(exam + " " + diagnosis, BRAIN_KEYWORDS) * 2);
        score.put(LUNG, score(all, LUNG_KEYWORDS) + score(exam + " " + diagnosis, LUNG_KEYWORDS) * 2);
        score.put(LUMBAR, score(all, LUMBAR_KEYWORDS) + score(exam + " " + diagnosis, LUMBAR_KEYWORDS) * 2);

        return score.entrySet().stream()
            .filter(entry -> entry.getValue() > 0)
            .max(Map.Entry.<String, Integer>comparingByValue()
                .thenComparing(entry -> partPriority(entry.getKey())))
            .map(Map.Entry::getKey)
            .orElse(null);
    }

    private int score(String text, List<String> keywords) {
        int value = 0;
        for (String keyword : keywords) {
            if (text.contains(keyword.toLowerCase(Locale.ROOT))) {
                value += 1;
            }
        }
        return value;
    }

    private int partPriority(String bodyPart) {
        return switch (bodyPart) {
            case BRAIN -> 3;
            case LUNG -> 2;
            case LUMBAR -> 1;
            default -> 0;
        };
    }

    private void bindRecord(Map<String, Object> record, ImageCandidate image) {
        String displayPath = toPythonReadablePath(image.path());
        long recordId = number(record.get("record_id"));
        long patientId = number(record.get("patient_id"));
        long examOrderId = ID_BASE + stablePositive(recordId + ":" + image.bodyPart(), 10_000_000L);
        long studyId = examOrderId + 100_000_000L;
        String bodyPartName = bodyPartName(image.bodyPart());

        jdbc.update("""
            INSERT INTO exam_order (exam_order_id, record_id, appointment_id, exam_item_id, item_name,
                                    exam_position, exam_notes, request_employee_id, status, ordered_at,
                                    result_summary, remark)
            VALUES (:examOrderId, :recordId, :appointmentId, 101, :itemName,
                    :bodyPart, :examNotes, :doctorId, 'COMPLETED', CURRENT_TIMESTAMP,
                    :resultSummary, :remark)
            ON CONFLICT (exam_order_id) DO UPDATE
            SET item_name = EXCLUDED.item_name,
                exam_position = EXCLUDED.exam_position,
                exam_notes = EXCLUDED.exam_notes,
                status = EXCLUDED.status,
                result_summary = EXCLUDED.result_summary,
                remark = EXCLUDED.remark
            """, new MapSqlParameterSource()
            .addValue("examOrderId", examOrderId)
            .addValue("recordId", recordId)
            .addValue("appointmentId", record.get("appointment_id"))
            .addValue("itemName", bodyPartName + "CT")
            .addValue("bodyPart", image.bodyPart())
            .addValue("examNotes", "系统根据患者病历信息自动绑定的" + bodyPartName + "CT影像。")
            .addValue("doctorId", record.get("doctor_id"))
            .addValue("resultSummary", "已绑定" + bodyPartName + "CT影像，等待医生阅片。")
            .addValue("remark", displayPath));

        jdbc.update("""
            INSERT INTO imaging_study (study_id, exam_order_id, patient_id, study_date, body_part, modality,
                                       status, study_description, study_path, source_type, file_path,
                                       created_at, updated_at)
            VALUES (:studyId, :examOrderId, :patientId, CURRENT_TIMESTAMP, :bodyPart, 'CT',
                    'COMPLETED', :description, :studyPath, :sourceType, :filePath,
                    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            ON CONFLICT (study_id) DO UPDATE
            SET body_part = EXCLUDED.body_part,
                modality = 'CT',
                status = 'COMPLETED',
                study_description = EXCLUDED.study_description,
                study_path = EXCLUDED.study_path,
                source_type = EXCLUDED.source_type,
                file_path = EXCLUDED.file_path,
                updated_at = CURRENT_TIMESTAMP
            """, new MapSqlParameterSource()
            .addValue("studyId", studyId)
            .addValue("examOrderId", examOrderId)
            .addValue("patientId", patientId)
            .addValue("bodyPart", image.bodyPart())
            .addValue("description", sourceName(image.sourceType()) + " " + bodyPartName + "影像 - " + image.path().getFileName())
            .addValue("studyPath", displayPath)
            .addValue("sourceType", image.sourceType())
            .addValue("filePath", displayPath));

        jdbc.update("""
            INSERT INTO dicom_file (study_id, patient_id, original_path, file_size, sop_instance_uid,
                                    series_uid, series_description, source_type, instance_no, uploaded_at)
            VALUES (:studyId, :patientId, :filePath, :fileSize, :sopUid,
                    :seriesUid, :seriesDescription, :sourceType, 1, CURRENT_TIMESTAMP)
            ON CONFLICT DO NOTHING
            """, new MapSqlParameterSource()
            .addValue("studyId", studyId)
            .addValue("patientId", patientId)
            .addValue("filePath", displayPath)
            .addValue("fileSize", image.size())
            .addValue("sopUid", image.sourceType() + "." + stablePositive(displayPath, Long.MAX_VALUE))
            .addValue("seriesUid", image.sourceType() + ".series." + stablePositive(displayPath, Long.MAX_VALUE))
            .addValue("seriesDescription", sourceName(image.sourceType()) + " " + bodyPartName)
            .addValue("sourceType", image.sourceType()));

        log.info("Bound patient CT image: patient={} {}, record={}, study={}, bodyPart={}, sourceType={}, path={}",
            patientId, record.get("patient_name"), recordId, studyId, image.bodyPart(), image.sourceType(), displayPath);
    }

    private boolean isNifti(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".nii") || name.endsWith(".nii.gz");
    }

    private boolean isDicom(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".dcm") || name.startsWith("ct") || name.matches("\\d+");
    }

    private boolean isUsefulVolume(Path path) {
        String value = normalize(path);
        String name = path.getFileName().toString();
        return !name.startsWith("._")
            && !value.contains("artifact_mask")
            && !value.contains("segmentation")
            && !value.contains("/output/")
            && !value.contains("/labels")
            && !value.contains("mask")
            && !value.contains("pred");
    }

    private boolean isUsefulDicom(Path path) {
        String value = normalize(path);
        return !value.contains("/output/")
            && !value.contains("artifact")
            && !value.contains("mask")
            && !value.contains("segmentation");
    }

    private String detectNiftiBodyPart(Path path) {
        String value = normalize(path);
        if (value.contains("lung") || value.contains("chest") || value.contains("pulmonary")
            || value.contains("thorax") || value.contains("task06_lung") || value.contains("肺") || value.contains("胸")) {
            return LUNG;
        }
        if (value.contains("lumbar") || value.contains("spine") || value.contains("verse") || value.contains("vertebra")
            || value.contains("ctspine") || value.contains("腰椎") || value.contains("脊柱")) {
            return LUMBAR;
        }
        return null;
    }

    private boolean looksLikeBrainDicomDir(Path dir) {
        String value = normalize(dir);
        if (value.contains("lung") || value.contains("chest") || value.contains("pulmonary")
            || value.contains("lumbar") || value.contains("spine") || value.contains("verse") || value.contains("ctspine")
            || value.contains("肺") || value.contains("胸") || value.contains("腰椎") || value.contains("脊柱")) {
            return false;
        }
        return value.contains("cq500") || value.contains("brain") || value.contains("head")
            || value.contains("ct plain") || value.contains("头") || value.contains("脑");
    }

    private String bodyPartName(String bodyPart) {
        return switch (bodyPart) {
            case BRAIN -> "脑部";
            case LUNG -> "肺部";
            case LUMBAR -> "腰椎";
            default -> "未知部位";
        };
    }

    private String sourceName(String sourceType) {
        return "nifti".equals(sourceType) ? "NIfTI" : "DICOM";
    }

    private String toPythonReadablePath(Path scannedPath) {
        Path dataRoot = Path.of(properties.getDataRoot()).toAbsolutePath().normalize();
        Path pythonRoot = Path.of(properties.getPythonDataRoot()).toAbsolutePath().normalize();
        Path normalized = scannedPath.toAbsolutePath().normalize();
        if (normalized.startsWith(dataRoot)) {
            return pythonRoot.resolve(dataRoot.relativize(normalized)).normalize().toString();
        }
        return normalized.toString();
    }

    private long fileSize(Path path) {
        try {
            return Files.isRegularFile(path) ? Files.size(path) : 0L;
        } catch (IOException ex) {
            return 0L;
        }
    }

    private long number(Object value) {
        return value instanceof Number number ? number.longValue() : Long.parseLong(String.valueOf(value));
    }

    private long stablePositive(String value, long modulo) {
        long hash = 1125899906842597L;
        for (int i = 0; i < value.length(); i++) {
            hash = 31 * hash + value.charAt(i);
        }
        long positive = hash == Long.MIN_VALUE ? 0 : Math.abs(hash);
        return modulo == Long.MAX_VALUE ? positive : positive % modulo;
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String normalize(Path path) {
        return path.toString().replace('\\', '/').toLowerCase(Locale.ROOT);
    }

    private record ImageCandidate(Path path, String bodyPart, String sourceType, long size) {
    }
}
