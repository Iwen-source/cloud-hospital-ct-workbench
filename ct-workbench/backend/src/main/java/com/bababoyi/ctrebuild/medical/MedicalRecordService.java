package com.bababoyi.ctrebuild.medical;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class MedicalRecordService {
    private final Map<String, MedicalRecord> records = new ConcurrentHashMap<>();
    private final Map<Long, RecordTemplate> templates = new ConcurrentHashMap<>();
    private final AtomicLong templateId = new AtomicLong(100);

    public MedicalRecordService() {
        seedTemplates();
    }

    public MedicalRecord get(String caseId) {
        return records.getOrDefault(caseId, MedicalRecord.empty(caseId));
    }

    public MedicalRecord save(String caseId, MedicalRecord record) {
        MedicalRecord saved = record.withCaseId(caseId);
        records.put(caseId, saved);
        return saved;
    }

    public List<RecordTemplate> templates() {
        return templates.values().stream()
            .filter(RecordTemplate::enabled)
            .sorted(Comparator.comparingInt(RecordTemplate::sortOrder).thenComparing(RecordTemplate::id))
            .toList();
    }

    public RecordTemplate addTemplate(RecordTemplate template) {
        long id = templateId.incrementAndGet();
        RecordTemplate saved = new RecordTemplate(id, template.templateName(), template.templateType(), template.content(), template.enabled(), template.sortOrder());
        templates.put(id, saved);
        return saved;
    }

    public RecordTemplate updateTemplate(long id, RecordTemplate template) {
        RecordTemplate saved = new RecordTemplate(id, template.templateName(), template.templateType(), template.content(), template.enabled(), template.sortOrder());
        templates.put(id, saved);
        return saved;
    }

    public void deleteTemplate(long id) {
        templates.remove(id);
    }

    private void seedTemplates() {
        List<RecordTemplate> defaults = new ArrayList<>();
        defaults.add(new RecordTemplate(1, "未见明显异常", "finding", "头颅 CT 平扫未见明确急性颅内出血征象，脑室系统形态尚可，中线结构居中。请结合临床进一步判断。", true, 1));
        defaults.add(new RecordTemplate(2, "疑似颅内出血", "finding", "当前影像及结构化结果提示存在颅内出血可能，建议结合原始薄层图像、临床症状及必要复查进一步评估。", true, 2));
        defaults.add(new RecordTemplate(3, "伪影影响判断", "finding", "当前图像存在一定伪影干扰，可能影响局部结构观察，建议结合多平面重建图像综合判断。", true, 3));
        defaults.add(new RecordTemplate(4, "建议复查", "recommendation", "建议结合临床症状及实验室检查，必要时短期复查 CT 或进一步完善 MRI 检查。", true, 4));
        defaults.add(new RecordTemplate(5, "AI 辅助说明", "note", "以上内容包含 AI 辅助分析结果，仅供医生参考，最终诊断以医生审核为准。", true, 5));
        defaults.add(new RecordTemplate(6, "正常模板", "finding", "颅脑结构显示尚清，未见明确急性出血、占位效应或明显中线移位征象。", true, 6));
        defaults.forEach(item -> templates.put(item.id(), item));
    }
}
