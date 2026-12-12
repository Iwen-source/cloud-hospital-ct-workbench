package com.bababoyi.ctrebuild.ai;

import com.bababoyi.ctrebuild.settings.AiProviderSettingsService;
import com.bababoyi.ctrebuild.settings.AiProviderSettingsService.AiRuntimeProvider;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;

@Service
public class AiService {
    private static final Logger log = LoggerFactory.getLogger(AiService.class);
    private static final String DISCLAIMER = "AI 分析仅供医生参考，不能作为最终诊断依据。";
    private static final String IMAGING_SYSTEM_PROMPT = """
        你是 CT 影像工作站中的 AI 诊疗辅助助手，服务对象是专业医生。
        你的任务是基于当前 CT 页面数据、预测概率、结构化标注、窗宽窗位、切片位置、三维重建、分割结果和伪影检测结果，辅助医生判断当前病例是否存在影像异常风险。
        你不能替代医生诊断，不能输出绝对诊断结论。所有意见必须说明依据，最终诊断以医生审核为准。
        必须根据当前页面上下文中的 bodyPart、sourceType、mainView、窗宽窗位、shape、spacing 和 intensity range 判断影像部位；上下文提示为腰椎/脊柱时，应按腰椎 CT/MPR 方向给出建议，不要套用头颅或肺部模板。
        输出中文，结构化、简洁、专业。
        """;
    private static final String RECORD_SYSTEM_PROMPT = """
        你是医疗影像工作站中的病历写作 AI 助手，服务对象是专业医生。
        你的任务不是独立诊断疾病，而是根据医生提供的病例信息、影像 AI 分析摘要、结构化标注、预测概率和医生输入内容，辅助生成规范、克制、可审核的病历文本。
        你可以帮助医生生成影像所见、初步印象、处理建议、复查建议和模板化表述。
        所有生成内容必须标记为待医生审核，不得声称 AI 已确诊，最终内容以医生审核为准。
        输出中文，使用规范医学表达，不要凭空编造未提供的病史、症状、体征或检查结果。
        """;
    private static final String REPORT_SYSTEM_PROMPT = """
        你是医疗影像工作站中的影像报告 AI 助手，服务对象是专业医生。
        你的任务是根据当前 CT 页面数据、结构化标注、预测概率、图像处理结果和医生已有草稿，生成规范、克制、可审核的影像报告草稿。
        报告应区分检查方式、影像所见、影像诊断和建议。不得输出绝对诊断，不得编造上下文未提供的病史或体征。
        必须根据当前页面上下文中的 bodyPart、sourceType、mainView、窗宽窗位、shape、spacing 和 intensity range 判断影像部位；上下文提示为腰椎/脊柱时，应按腰椎 CT/MPR 方向组织影像所见，不要套用头颅或肺部模板。最终报告以医生审核为准，输出中文。
        """;
    private static final String GENERAL_SAFETY_PROMPT = """
        你必须遵守以下规则：
        1. 不得声称自己可以替代医生诊断。
        2. 不得仅凭不完整数据给出绝对结论。
        3. 所有结论必须说明依据来自哪里，例如预测概率、读片共识、当前页面数据或医生输入。
        4. 如果证据不足，需要明确说明“不足以判断”。
        5. 输出应简洁、结构化，适合医生快速阅读。
        6. 如果生成病历草稿，应使用规范医学表达，避免夸大。
        7. 最终诊断以医生审核为准。
        8. 不要凭空生成上下文未提供的影像部位或病灶；如果当前上下文明确为腰椎/脊柱，应重点围绕椎体、椎间盘、椎管、神经孔、骨质和矢状位 MPR 复核。
        9. 对外部模型发送数据时应避免泄露患者隐私，不要主动输出本地绝对路径、身份证号、手机号等敏感信息。
        10. 输出中文。
        """;

    private final AiProperties properties;
    private final AiProviderSettingsService aiProviderSettingsService;
    private final ObjectMapper objectMapper;
    private final OpenAiCompatibleClient openAiCompatibleClient;

    public AiService(AiProperties properties, AiProviderSettingsService aiProviderSettingsService, ObjectMapper objectMapper, OpenAiCompatibleClient openAiCompatibleClient) {
        this.properties = properties;
        this.aiProviderSettingsService = aiProviderSettingsService;
        this.objectMapper = objectMapper;
        this.openAiCompatibleClient = openAiCompatibleClient;
    }

    public AiDtos.AiConfigStatus status() {
        return status(AiConfigScope.CT_WORKBENCH);
    }

    public AiDtos.AiConfigStatus status(AiConfigScope scope) {
        Map<String, AiDtos.AiPurposeStatus> statuses = new LinkedHashMap<>();
        List<String> warnings = new ArrayList<>();
        AiRuntimeProvider primary = null;
        for (AiPurpose purpose : scope.purposes()) {
            try {
                AiRuntimeProvider provider = aiProviderSettingsService.resolveProvider(scope, purpose);
                if (primary == null && provider.enabled()) {
                    primary = provider;
                }
                statuses.put(purpose.scope(), new AiDtos.AiPurposeStatus(
                    purpose.scope(),
                    purpose.label(),
                    provider.enabled(),
                    provider.provider(),
                    provider.model(),
                    provider.source(),
                    OpenAiGatewaySupport.normalizeBaseUrl(provider.baseUrl()),
                    ""
                ));
            } catch (AiProviderConfigurationException ex) {
                warnings.add(ex.getMessage());
                statuses.put(purpose.scope(), new AiDtos.AiPurposeStatus(
                    purpose.scope(),
                    purpose.label(),
                    false,
                    "",
                    "",
                    "local",
                    "",
                    ex.getMessage()
                ));
            } catch (Exception ex) {
                String message = "AI 服务状态读取失败，请检查服务配置。";
                warnings.add(message);
                statuses.put(purpose.scope(), new AiDtos.AiPurposeStatus(
                    purpose.scope(),
                    purpose.label(),
                    false,
                    "",
                    "",
                    "local",
                    "",
                    message
                ));
            }
        }
        if (primary == null) {
            primary = scope == AiConfigScope.CT_WORKBENCH
                ? aiProviderSettingsService.environmentProvider()
                : new AiRuntimeProvider("", "settings", "未配置", false, "", "", "", false, 0.2, 120, List.of());
        }
        return new AiDtos.AiConfigStatus(
            primary.provider(),
            primary.enabled(),
            primary.model(),
            primary.apiKeyConfigured(),
            primary.enabled() ? primary.source() : "local",
            OpenAiGatewaySupport.normalizeBaseUrl(primary.baseUrl()),
            statuses,
            warnings
        );
    }

    public AiDtos.ModelListResponse models() {
        try {
            return openAiCompatibleClient.models(aiProviderSettingsService.resolveProvider(AiConfigScope.CT_WORKBENCH, AiPurpose.CHAT));
        } catch (AiProviderConfigurationException ex) {
            AiRuntimeProvider provider = aiProviderSettingsService.environmentProvider();
            String model = provider.model() == null || provider.model().isBlank() ? properties.getModel() : provider.model();
            return new AiDtos.ModelListResponse(
                false,
                List.of(new AiDtos.ModelOption(model, model)),
                model,
                "当前 AI 服务暂不支持模型列表读取，已使用默认模型"
            );
        }
    }

    public Map<String, Object> purposeStatus(String purposeScope) {
        AiPurpose purpose = AiPurpose.fromScope(purposeScope);
        AiConfigScope scope = AiConfigScope.forPurpose(purpose);
        // 导诊内置规则兜底：未配置大模型时仍可给出结构化导诊建议
        boolean hasRuleFallback = purpose == AiPurpose.TRIAGE;
        try {
            AiRuntimeProvider provider = aiProviderSettingsService.resolveProvider(scope, purpose);
            boolean modelReady = provider.enabled() && provider.apiKeyConfigured();
            return new LinkedHashMap<>(Map.of(
                "purpose", purpose.scope(),
                "enabled", provider.enabled(),
                "configured", provider.apiKeyConfigured(),
                "available", modelReady || hasRuleFallback,
                "mode", modelReady ? "MODEL" : (hasRuleFallback ? "RULE" : ""),
                "model", provider.model() == null ? "" : provider.model(),
                "provider", provider.provider() == null ? "" : provider.provider(),
                "message", modelReady
                    ? ""
                    : (hasRuleFallback ? "未配置大模型，当前使用内置规则导诊" : missingPurposeMessage(purpose))
            ));
        } catch (Exception ex) {
            return new LinkedHashMap<>(Map.of(
                "purpose", purpose.scope(),
                "enabled", false,
                "configured", false,
                "available", hasRuleFallback,
                "mode", hasRuleFallback ? "RULE" : "",
                "model", "",
                "provider", "",
                "message", hasRuleFallback ? "未配置大模型，当前使用内置规则导诊" : missingPurposeMessage(purpose)
            ));
        }
    }

    public AiDtos.AnalysisResponse imagingAnalyze(AiDtos.AiRequest request) {
        if (request.visionImages() != null && !request.visionImages().isEmpty()) {
            return visionAnalyze(request);
        }
        if (hasUsableReport(request.pageContext())) {
            return reportAnalysisResponse(request, "当前未执行视觉分析，已优先使用已保存的 CT 报告/草稿作为辅助依据。");
        }
        AnalysisDraft draft = buildAnalysisDraft(request.pageContext());
        return analysisResponseFromDraft(request, draft, hasStructuredEvidence(request.pageContext()) ? "STRUCTURED" : "STRUCTURED_FALLBACK", List.of(), "LIMITED", List.of(), List.of(
            hasStructuredEvidence(request.pageContext())
                ? "当前结果来自结构化标签/预测概率，未执行视觉模型读片。"
                : "当前病例未提供视觉切片，且缺少可用于风险分层的结构化阳性证据。"
        ));
    }

    private AiDtos.AnalysisResponse visionAnalyze(AiDtos.AiRequest request) {
        if (!modelSupportsVision(request.model())) {
            if (hasUsableReport(request.pageContext())) {
                return reportAnalysisResponse(request, "当前模型不支持图像输入，已改用已保存的 CT 报告/草稿作为辅助依据。");
            }
            AnalysisDraft draft = insufficientDraft("当前模型不支持图像输入，请切换支持视觉的模型后重新分析。");
            return analysisResponseFromDraft(request, draft, "UNSUPPORTED", imageDescriptors(request.visionImages()), "POOR", List.of(), List.of("未向模型发送影像，避免伪装成视觉分析。"));
        }
        if (!currentAiEnabled(AiPurpose.DIAGNOSIS)) {
            AnalysisDraft draft = insufficientDraft(missingPurposeMessage(AiPurpose.DIAGNOSIS));
            return analysisResponseFromDraft(request, draft, "UNSUPPORTED", imageDescriptors(request.visionImages()), "POOR", List.of(), List.of("AI 诊疗用途未启用，未执行视觉分析。"));
        }
        try {
            AiRuntimeProvider provider = aiProviderSettingsService.resolveProvider(AiConfigScope.CT_WORKBENCH, AiPurpose.DIAGNOSIS);
            String content = callVisionDiagnosis(provider, request);
            Map<String, Object> parsed = parseJsonObject(content);
            return normalizeVisionResult(request, parsed);
        } catch (Exception ex) {
            log.warn("Vision CT analysis failed. contextKey={}, studyId={}, images={}, error={}",
                safeContextKey(request),
                request.studyId(),
                request.visionImages() == null ? 0 : request.visionImages().size(),
                ex.getMessage());
            if (hasUsableReport(request.pageContext())) {
                return reportAnalysisResponse(request, "视觉 AI 分析失败，已改用已保存的 CT 报告/草稿作为辅助依据：" + ex.getMessage());
            }
            AnalysisDraft draft = insufficientDraft("视觉 AI 分析失败，暂无法评估风险：" + ex.getMessage());
            return analysisResponseFromDraft(request, draft, "ERROR", imageDescriptors(request.visionImages()), "POOR", List.of(), List.of("AI 接口失败或返回结构不可解析，未将失败结果判定为低风险。"));
        }
    }

    private AiDtos.AnalysisResponse reportAnalysisResponse(AiDtos.AiRequest request, String limitation) {
        Map<String, Object> report = reportContext(request.pageContext());
        String findingsText = stringOrDefault(report.get("findings"), "");
        String impressionText = stringOrDefault(report.get("impression"), "");
        String recommendationText = stringOrDefault(report.get("recommendation"), stringOrDefault(report.get("maskSummary"), ""));
        String reportText = String.join("\n", List.of(findingsText, impressionText, recommendationText)).trim();
        String riskLevel = riskFromReport(reportText);
        String riskReason = switch (riskLevel) {
            case "HIGH" -> "CT报告/草稿中包含急危重或需尽快复核的影像描述。";
            case "MEDIUM" -> "CT报告/草稿提示存在异常或待评估影像所见，需医生结合原始影像复核。";
            case "LOW" -> "CT报告/草稿明确描述未见明显异常或整体倾向低风险。";
            default -> "CT报告/草稿信息不足以完成稳定风险分层。";
        };
        List<AiDtos.Finding> findings = new ArrayList<>();
        if (!findingsText.isBlank()) {
            findings.add(new AiDtos.Finding("报告影像所见", abbreviate(findingsText, 180), "报告依据"));
        }
        if (!impressionText.isBlank()) {
            findings.add(new AiDtos.Finding("报告影像印象", abbreviate(impressionText, 180), "报告依据"));
        }
        List<String> evidence = new ArrayList<>();
        if (!findingsText.isBlank()) evidence.add("影像所见：" + abbreviate(findingsText, 180));
        if (!impressionText.isBlank()) evidence.add("影像印象：" + abbreviate(impressionText, 180));
        if (!recommendationText.isBlank()) evidence.add("报告建议：" + abbreviate(recommendationText, 160));
        return new AiDtos.AnalysisResponse(
            safeContextKey(request),
            longValue(mapValue(request.pageContext(), "patientId")),
            request.recordId(),
            request.studyId(),
            stringValue(request.pageContext(), "seriesId"),
            "REPORT",
            imageDescriptors(request.visionImages()),
            "UNKNOWN",
            riskLevel,
            "HIGH".equals(riskLevel) || "MEDIUM".equals(riskLevel) || !findings.isEmpty(),
            riskReason,
            evidence.isEmpty() ? riskReason : evidence.get(0),
            findings,
            evidence,
            List.of(limitation, "报告/草稿不能替代当前医生对完整原始CT逐层复核。"),
            List.of("请结合当前三轴原始CT、窗宽窗位和病历症状复核报告内容。"),
            DISCLAIMER,
            false
        );
    }

    private boolean hasUsableReport(Map<String, Object> pageContext) {
        Map<String, Object> report = reportContext(pageContext);
        return !stringOrDefault(report.get("findings"), "").isBlank()
            || !stringOrDefault(report.get("impression"), "").isBlank()
            || !stringOrDefault(report.get("recommendation"), "").isBlank()
            || !stringOrDefault(report.get("maskSummary"), "").isBlank();
    }

    private Map<String, Object> reportContext(Map<String, Object> pageContext) {
        Map<String, Object> report = mapValue(pageContext, "existingReport");
        if (!report.isEmpty()) return report;
        return mapValue(mapValue(pageContext, "imagingStudy"), "aiReport");
    }

    private String riskFromReport(String reportText) {
        String text = reportText == null ? "" : reportText.toLowerCase(Locale.ROOT);
        if (text.isBlank()) return "UNDETERMINED";
        if (containsAny(text, "大量出血", "脑疝", "中线移位", "气胸", "压缩性骨折", "马尾", "明显压迫", "严重狭窄", "危急", "急诊")) return "HIGH";
        if (containsAny(text, "出血", "结节", "磨玻璃", "实变", "积液", "椎间盘突出", "椎管狭窄", "神经孔狭窄", "骨折", "异常", "待评估", "复核")) return "MEDIUM";
        if (containsAny(text, "未见明显异常", "未见明确异常", "阴性", "未见异常")) return "LOW";
        return "UNDETERMINED";
    }

    private String abbreviate(String value, int maxLength) {
        String text = stringOrDefault(value, "");
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "…";
    }

    private String callVisionDiagnosis(AiRuntimeProvider provider, AiDtos.AiRequest request) throws Exception {
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", IMAGING_SYSTEM_PROMPT + "\n" + GENERAL_SAFETY_PROMPT + "\n" + """
            你将收到当前 CT 病例的匿名上下文 JSON 和若干三轴关键切片图片。
            请务必只基于提供的图像、上下文和已有报告/结构化结果进行辅助分析。
            如果图片有限、质量差、模型无法确认或影像证据不足，riskLevel 必须返回 UNDETERMINED，而不是 LOW。
            请严格输出 JSON，不要输出 Markdown、解释或代码块。
            JSON 固定结构：
            {
              "riskLevel": "HIGH|MEDIUM|LOW|UNDETERMINED",
              "riskReason": "风险判断依据",
              "summary": "总体影像辅助摘要",
              "imageQuality": "GOOD|LIMITED|POOR",
              "findings": [
                {"finding": "影像所见", "confidence": 0.0, "evidenceViews": ["SAGITTAL"], "evidenceSliceIndexes": [120]}
              ],
              "keyEvidence": ["主要证据"],
              "limitations": ["局限性"],
              "reviewSuggestions": ["医生复核建议"],
              "reportDraft": {
                "findings": "影像所见草稿",
                "impression": "影像印象草稿"
              },
              "medicalRecordDraft": {
                "auxiliaryExam": "辅助检查草稿"
              }
            }
            风险判断必须综合图像所见、图像质量、病历症状、已有正式/草稿报告和结构化分析；不要因为没有数据集标签就默认低风险。
            腰椎病例：Sagittal 是主视图，Axial 用于椎间盘/椎管/神经孔层面复核，Coronal 辅助观察排列。分割 overlay 只能作为定位辅助，不代表病灶。
            脑部病例：脑窗轴位为主，关注出血、低密度、占位效应、中线移位和脑室改变。
            肺部病例：肺窗轴位为主，关注结节、磨玻璃影、实变、积液、气胸和胸膜/纵隔异常。
            """));

        List<Object> userContent = new ArrayList<>();
        userContent.add(Map.of(
            "type", "text",
            "text", "匿名 CT 上下文 JSON：" + objectMapper.writeValueAsString(sanitizedVisionContext(request))
        ));
        for (AiDtos.VisionImage image : request.visionImages()) {
            if (validImageDataUrl(image)) {
                userContent.add(Map.of(
                    "type", "text",
                    "text", imageCaption(image)
                ));
                userContent.add(Map.of(
                    "type", "image_url",
                    "image_url", Map.of("url", image.dataUrl())
                ));
            }
        }
        messages.add(Map.of("role", "user", "content", userContent));
        return openAiCompatibleClient.chatMultimodal(provider, AiPurpose.DIAGNOSIS, messages, request.model(), validVisionImageCount(request.visionImages()));
    }

    private AiDtos.AnalysisResponse normalizeVisionResult(AiDtos.AiRequest request, Map<String, Object> parsed) {
        String riskLevel = normalizeRiskLevel(stringValue(parsed, "riskLevel"));
        if (riskLevel.isBlank()) {
            riskLevel = "UNDETERMINED";
        }
        String imageQuality = normalizeImageQuality(stringOrDefault(parsed.get("imageQuality"), "LIMITED"));
        List<AiDtos.Finding> findings = new ArrayList<>();
        for (Map<String, Object> item : listValue(parsed, "findings")) {
            String name = stringOrDefault(item.get("finding"), stringOrDefault(item.get("name"), ""));
            if (name.isBlank()) continue;
            String basis = String.join("；", stringList(item.get("evidenceViews")));
            List<String> indexes = stringList(item.get("evidenceSliceIndexes"));
            if (!indexes.isEmpty()) basis += " 层面 " + String.join(",", indexes);
            if (basis.isBlank()) basis = "视觉模型结构化返回";
            findings.add(new AiDtos.Finding(name, basis, stringOrDefault(item.get("confidence"), "")));
        }
        String summary = stringOrDefault(parsed.get("summary"), "已完成当前三轴关键切片视觉分析，结论需医生复核。");
        String riskReason = stringOrDefault(parsed.get("riskReason"), summary);
        List<String> keyEvidence = stringList(parsed.get("keyEvidence"));
        List<String> limitations = stringList(parsed.get("limitations"));
        if (limitations.isEmpty()) {
            limitations = List.of("当前仅分析代表性切片，不等同于逐层完整阅片。");
        }
        List<String> suggestions = stringListOrFallback(parsed.get("reviewSuggestions"), List.of("请医生结合完整原始 CT 逐层复核。"));
        boolean hasAbnormality = "HIGH".equals(riskLevel) || "MEDIUM".equals(riskLevel) || !findings.isEmpty();
        return new AiDtos.AnalysisResponse(
            safeContextKey(request),
            longValue(mapValue(request.pageContext(), "patientId")),
            request.recordId(),
            request.studyId(),
            stringValue(request.pageContext(), "seriesId"),
            "VISION",
            imageDescriptors(request.visionImages()),
            imageQuality,
            riskLevel,
            hasAbnormality,
            riskReason,
            summary,
            findings,
            keyEvidence,
            limitations,
            suggestions,
            DISCLAIMER,
            false
        );
    }

    private AiDtos.AnalysisResponse analysisResponseFromDraft(AiDtos.AiRequest request, AnalysisDraft draft, String mode, List<Map<String, Object>> images, String imageQuality, List<String> keyEvidence, List<String> limitations) {
        String riskLevel = normalizeRiskLevel(draft.riskLevel());
        if (riskLevel.isBlank()) riskLevel = "UNDETERMINED";
        return new AiDtos.AnalysisResponse(
            safeContextKey(request),
            longValue(mapValue(request.pageContext(), "patientId")),
            request.recordId(),
            request.studyId(),
            stringValue(request.pageContext(), "seriesId"),
            mode,
            images,
            imageQuality,
            riskLevel,
            draft.hasAbnormality(),
            draft.summary(),
            draft.summary(),
            draft.findings(),
            keyEvidence,
            limitations,
            draft.suggestions(),
            DISCLAIMER,
            !"VISION".equals(mode)
        );
    }

    private AnalysisDraft insufficientDraft(String reason) {
        return new AnalysisDraft(
            "UNDETERMINED",
            false,
            reason == null || reason.isBlank() ? "证据不足，需人工复核。" : reason,
            List.of(),
            List.of("请确认原始 CT 已加载，并使用支持图像输入的 AI 模型重新执行视觉分析。")
        );
    }

    private boolean hasStructuredEvidence(Map<String, Object> context) {
        return !listValue(context, "consensus").isEmpty() || !mapValue(context, "probabilities").isEmpty();
    }

    private String normalizeRiskLevel(String raw) {
        String value = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (value.contains("高") || value.equals("HIGH")) return "HIGH";
        if (value.contains("中") || value.equals("MEDIUM")) return "MEDIUM";
        if (value.contains("低") || value.equals("LOW")) return "LOW";
        if (value.contains("不足") || value.contains("无法") || value.contains("不确定") || value.equals("UNDETERMINED")) return "UNDETERMINED";
        return "";
    }

    private String normalizeImageQuality(String raw) {
        String value = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (value.equals("GOOD") || value.contains("好")) return "GOOD";
        if (value.equals("POOR") || value.contains("差")) return "POOR";
        return "LIMITED";
    }

    private boolean modelSupportsVision(String model) {
        String value = (model == null || model.isBlank() ? "" : model).toLowerCase(Locale.ROOT);
        if (value.isBlank()) {
            try {
                value = aiProviderSettingsService.resolveProvider(AiConfigScope.CT_WORKBENCH, AiPurpose.DIAGNOSIS).model().toLowerCase(Locale.ROOT);
            } catch (Exception ignored) {
                return false;
            }
        }
        return containsAny(value, "gpt-4o", "gpt-4.1", "vision", "vl", "qwen-vl", "gemini", "claude-3", "claude-4", "llava", "minicpm", "o3", "o4");
    }

    private boolean validImageDataUrl(AiDtos.VisionImage image) {
        if (image == null || image.dataUrl() == null) return false;
        String dataUrl = image.dataUrl();
        return dataUrl.startsWith("data:image/") && dataUrl.length() < 5_000_000;
    }

    private int validVisionImageCount(List<AiDtos.VisionImage> images) {
        if (images == null) return 0;
        return (int) images.stream().filter(this::validImageDataUrl).count();
    }

    private String imageCaption(AiDtos.VisionImage image) {
        return "图像说明：view=%s, slice=%s/%s, role=%s, WW/WL=%s/%s, preset=%s, overlay=%s, note=%s".formatted(
            stringValue(image.view()),
            image.sliceIndex() == null ? "" : image.sliceIndex(),
            image.sliceCount() == null ? "" : image.sliceCount(),
            stringValue(image.role()),
            image.windowWidth() == null ? "" : image.windowWidth(),
            image.windowLevel() == null ? "" : image.windowLevel(),
            stringValue(image.windowPreset()),
            Boolean.TRUE.equals(image.overlay()),
            stringValue(image.note())
        );
    }

    private List<Map<String, Object>> imageDescriptors(List<AiDtos.VisionImage> images) {
        if (images == null) return List.of();
        return images.stream()
            .filter(Objects::nonNull)
            .map(image -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("view", stringValue(image.view()));
                item.put("sliceIndex", image.sliceIndex());
                item.put("sliceCount", image.sliceCount());
                item.put("role", stringValue(image.role()));
                item.put("windowWidth", image.windowWidth());
                item.put("windowLevel", image.windowLevel());
                item.put("windowPreset", stringValue(image.windowPreset()));
                item.put("overlay", Boolean.TRUE.equals(image.overlay()));
                return item;
            })
            .toList();
    }

    private Map<String, Object> sanitizedVisionContext(AiDtos.AiRequest request) {
        Map<String, Object> ctx = new LinkedHashMap<>();
        Map<String, Object> page = request.pageContext() == null ? Map.of() : request.pageContext();
        ctx.put("contextKey", safeContextKey(request));
        ctx.put("sourceType", stringValue(page, "sourceType"));
        ctx.put("patientToken", request.recordId() == null ? "" : "record-" + request.recordId());
        ctx.put("recordId", request.recordId());
        ctx.put("studyId", request.studyId());
        ctx.put("seriesId", stringValue(page, "seriesId"));
        ctx.put("bodyPart", stringValue(page, "bodyPart"));
        ctx.put("modality", "CT");
        ctx.put("volumeInfo", mapValue(page, "volumeInfo"));
        ctx.put("window", mapValue(page, "window"));
        ctx.put("currentSlice", mapValue(page, "currentSlice"));
        ctx.put("lumbarMode", Boolean.TRUE.equals(page.get("lumbarMode")));
        ctx.put("clinicalContext", mapValue(page, "record"));
        ctx.put("examOrder", mapValue(page, "examOrder"));
        ctx.put("imagingStudy", redactedImagingStudy(mapValue(page, "imagingStudy")));
        ctx.put("structuredAnalysis", Map.of(
            "probabilities", mapValue(page, "probabilities"),
            "consensus", listValue(page, "consensus")
        ));
        ctx.put("existingReport", page.get("existingReport"));
        ctx.put("imageCount", request.visionImages() == null ? 0 : request.visionImages().size());
        return ctx;
    }

    private Map<String, Object> redactedImagingStudy(Map<String, Object> study) {
        Map<String, Object> result = new LinkedHashMap<>(study);
        result.remove("filePath");
        result.remove("studyPath");
        result.remove("dicomDirPath");
        result.remove("niftiPath");
        result.remove("labelMapPath");
        result.remove("dataPathLabel");
        return result;
    }

    private String safeContextKey(AiDtos.AiRequest request) {
        if (request.contextKey() != null && !request.contextKey().isBlank()) return request.contextKey();
        Map<String, Object> page = request.pageContext() == null ? Map.of() : request.pageContext();
        return String.join(":",
            stringValue(page, "patientId"),
            stringValue(page, "appointmentId"),
            stringValue(page, "recordId"),
            stringValue(page, "studyId"),
            stringValue(page, "seriesId"),
            stringValue(mapValue(page, "window"), "preset")
        );
    }

    private Long longValue(Map<String, Object> context, String key) {
        return longValue(context == null ? null : context.get(key));
    }

    private Long longValue(Object value) {
        if (value == null) return null;
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (Exception ignored) {
            return null;
        }
    }

    public AiDtos.ChatResponse imagingChat(AiDtos.AiRequest request) {
        if (!currentAiEnabled(AiPurpose.DIAGNOSIS)) {
            AnalysisDraft draft = buildAnalysisDraft(request.pageContext());
            String content = """
                AI 服务暂未启用，当前仅显示结构化辅助分析：
                风险级别：%s
                摘要：%s
                建议：%s
                %s
                """.formatted(draft.riskLevel(), draft.summary(), String.join("；", draft.suggestions()), DISCLAIMER);
            return new AiDtos.ChatResponse("assistant", content, true, DISCLAIMER);
        }
        String content = callOpenAiCompatible(AiPurpose.DIAGNOSIS, request, IMAGING_SYSTEM_PROMPT + "\n" + GENERAL_SAFETY_PROMPT);
        return new AiDtos.ChatResponse("assistant", content + "\n\n" + DISCLAIMER, false, DISCLAIMER);
    }

    public AiDtos.ChatResponse chat(AiDtos.AiRequest request) {
        if (!currentAiEnabled(AiPurpose.CHAT)) {
            return new AiDtos.ChatResponse("assistant", "AI 问答服务暂未启用，当前仅显示结构化辅助信息。\n\n" + DISCLAIMER, true, DISCLAIMER);
        }
        String content = callOpenAiCompatible(AiPurpose.CHAT, request, IMAGING_SYSTEM_PROMPT + "\n" + GENERAL_SAFETY_PROMPT);
        return new AiDtos.ChatResponse("assistant", content + "\n\n" + DISCLAIMER, false, DISCLAIMER);
    }

    public AiDtos.ChatResponse imagingReviewSuggestion(AiDtos.AiRequest request) {
        AiDtos.AiRequest enriched = appendUserInstruction(request, "请基于当前 CT 页面数据给出复核建议。");
        return imagingChat(enriched);
    }

    public AiDtos.ChatResponse imagingExplainEvidence(AiDtos.AiRequest request) {
        AiDtos.AiRequest enriched = appendUserInstruction(request, "请解释当前影像 AI 判断依据，重点说明预测概率、读片共识和处理结果。");
        return imagingChat(enriched);
    }

    public MapBackedMedicalRecord recordDraft(AiDtos.AiRequest request) {
        AnalysisDraft draft = buildAnalysisDraft(request.pageContext());
        boolean lumbarMode = Boolean.TRUE.equals(request.pageContext() == null ? false : request.pageContext().get("lumbarMode")) || isLumbarContext(request.pageContext());
        String findings = draft.findings().isEmpty()
            ? (lumbarMode ? "腰椎/脊柱影像页面结构化数据未提示明确阳性共识，仍需结合矢状位 MPR、轴位椎间盘层面和原始切片复核。" : "当前 CT 页面结构化数据未提示明确阳性共识，仍需结合原始切片复核。")
            : draft.findings().stream()
                .map(item -> item.name() + "：" + item.basis())
                .reduce((left, right) -> left + "\n" + right)
                .orElse("");
        String impression = "%s。%s".formatted(draft.summary(), DISCLAIMER);
        return new MapBackedMedicalRecord(
            stringValue(request.pageContext(), "caseId"),
            "",
            "",
            findings,
            impression,
            "建议结合原始轴位及多平面重建图像复核，必要时结合临床症状、既往影像和随访检查。",
            "AI 辅助生成，待医生审核。",
            true
        );
    }

    public AiDtos.ChatResponse recordWritingReply(AiDtos.AiRequest request, String instruction) {
        if (!currentAiEnabled(AiPurpose.MEDICAL_RECORD)) {
            return new AiDtos.ChatResponse(
                "assistant",
                "AI 服务暂未启用，当前仅提供病历书写提示：" + instruction + " 所有生成内容需标记为待医生审核，最终以医生审核为准。",
                true,
                DISCLAIMER
            );
        }
        AiDtos.AiRequest enriched = appendUserInstruction(request, instruction);
        String content = callOpenAiCompatible(AiPurpose.MEDICAL_RECORD, enriched, RECORD_SYSTEM_PROMPT + "\n" + GENERAL_SAFETY_PROMPT);
        return new AiDtos.ChatResponse("assistant", content + "\n\n待医生审核。", false, DISCLAIMER);
    }

    public AiDtos.ChatResponse reportReply(AiDtos.AiRequest request, String instruction) {
        if (!currentAiEnabled(AiPurpose.REPORT)) {
            AnalysisDraft draft = buildAnalysisDraft(request.pageContext());
            boolean lumbarMode = Boolean.TRUE.equals(request.pageContext() == null ? false : request.pageContext().get("lumbarMode")) || isLumbarContext(request.pageContext());
            String content = "AI 服务暂未启用，当前仅提供结构化报告草稿：\n检查方式：" + (lumbarMode ? "腰椎 CT / NIfTI MPR 阅片" : "CT 影像阅片") + "\n影像所见：" + draft.summary()
                + "\n影像诊断：请医生结合原始影像审核后确认。\n建议：必要时结合临床症状、既往影像和随访检查。";
            return new AiDtos.ChatResponse("assistant", content, true, DISCLAIMER);
        }
        AiDtos.AiRequest enriched = appendUserInstruction(request, instruction);
        String content = callOpenAiCompatible(AiPurpose.REPORT, enriched, REPORT_SYSTEM_PROMPT + "\n" + GENERAL_SAFETY_PROMPT);
        return new AiDtos.ChatResponse("assistant", content + "\n\n报告草稿仅供医生审核。", false, DISCLAIMER);
    }

    public Map<String, Object> triageAssist(Map<String, Object> request) {
        List<Map<String, Object>> departments = listValue(request, "departments");
        List<Map<String, Object>> messages = listValue(request, "messages");
        String symptomDescription = stringValue(request, "symptomDescription");
        String discomfortLocation = stringValue(request, "discomfortLocation");
        String durationText = stringValue(request, "durationText");
        String additionalDetails = stringValue(request, "additionalDetails");
        String transcript = messages.stream()
            .map(item -> String.valueOf(item.getOrDefault("content", "")))
            .reduce((left, right) -> left + "\n" + right)
            .orElse("");
        String triageSummary = buildTriageSummary(symptomDescription, discomfortLocation, durationText, additionalDetails, transcript);

        List<String> emergencyWarnings = detectEmergencyWarnings(triageSummary);
        Map<String, Object> fallback = buildTriageFallback(triageSummary, departments, emergencyWarnings);
        if (!currentAiEnabled(AiPurpose.TRIAGE)) {
            fallback.put("mock", true);
            return fallback;
        }

        String prompt = """
            你是医院患者端 AI 导诊助手。你只能提供导诊建议，不能替代医生诊断，也不能替患者自动挂号。
            你需要根据三轮固定问诊结果和系统科室列表，给出结构化导诊建议。
            请输出严格 JSON，不要输出 Markdown，不要输出解释性前后缀。
            JSON 结构如下：
            {
              "reply": "给患者的回复",
              "stage": "RECOMMENDED|EMERGENCY",
              "recommendedDepartmentName": "推荐科室名称，如无法精确匹配则填写建议咨询人工导诊或最接近科室",
              "reason": "推荐理由",
              "riskLevel": "HIGH|MEDIUM|LOW",
              "riskReason": "综合主要症状、部位、持续时间、严重程度、进展和伴随症状后的风险判断说明",
              "urgencyLevel": "EMERGENCY|URGENT|SOON|ROUTINE",
              "suggestedVisitTime": "建议就医时效",
              "recommendedRegistrationLevel": "EMERGENCY|SPECIALIST|ASSOCIATE_SPECIALIST|GENERAL",
              "registrationReason": "推荐该号源等级的理由",
              "emergencySuggested": true,
              "questionsToAsk": ["补充问题1", "补充问题2"],
              "emergencyWarnings": ["急诊提醒"],
              "preselectable": true
            }
            你必须综合以下信息：
            1. 初始症状；
            2. 不舒服的具体部位；
            3. 持续时间或发生时间；
            4. 多轮对话中患者补充的信息；
            5. 当前系统已有科室列表。
            如果信息不足以完成风险评估，questionsToAsk 必须返回需要继续追问的问题，不要为了完整性把 riskLevel 默认成 LOW。
            如果出现大量出血、呼吸困难、意识模糊/意识障碍、剧烈疼痛、车祸/高处坠落、突发偏瘫/单侧肢体无力、口角歪斜、言语不清、胸痛、严重过敏反应、腰背痛伴大小便异常或会阴麻木，或儿童/孕妇/老人严重症状，stage 必须为 EMERGENCY，riskLevel 必须为 HIGH，urgencyLevel 必须为 EMERGENCY，recommendedRegistrationLevel 必须为 EMERGENCY，emergencySuggested 必须为 true，并在 emergencyWarnings 中明确提示立即急诊或拨打急救电话。
            高风险但没有明确急诊危险信号时，urgencyLevel 通常为 URGENT，recommendedRegistrationLevel 优先为 SPECIALIST，并提示尽快就医。
            中风险时，urgencyLevel 通常为 SOON，recommendedRegistrationLevel 优先为 ASSOCIATE_SPECIALIST 或 SPECIALIST，不能无条件推荐高价号源。
            低风险时，urgencyLevel 通常为 ROUTINE，recommendedRegistrationLevel 优先为 GENERAL。
            你不能替患者自动挂号，reply 中必须提醒患者自行确认并点击预选或挂号。
            如果无法精确匹配系统科室，请推荐最接近科室，并在 recommendedDepartmentName 或 reply 中提示“建议咨询人工导诊”。
            """;
        try {
            String content = chatJson(AiPurpose.TRIAGE, prompt, request, null);
            Map<String, Object> parsed = parseJsonObject(content);
            parsed.putIfAbsent("questionsToAsk", parsed.get("followUpQuestions"));
            parsed.putIfAbsent("emergencyWarnings", emergencyWarnings);
            if (!emergencyWarnings.isEmpty()) {
                parsed.put("riskLevel", "HIGH");
                parsed.put("urgencyLevel", "EMERGENCY");
                parsed.put("recommendedRegistrationLevel", "EMERGENCY");
                parsed.put("emergencySuggested", true);
            }
            parsed.put("disclaimer", "AI 风险评估仅用于辅助导诊，不构成医学诊断。若症状突然加重或出现胸痛、呼吸困难、意识障碍、肢体无力、大量出血等情况，请立即前往急诊。");
            parsed.put("mock", false);
            return parsed;
        } catch (Exception ignored) {
            fallback.put("mock", true);
            return fallback;
        }
    }

    public Map<String, Object> clinicalAssist(Map<String, Object> request) {
        Map<String, Object> record = mapValue(request, "record");
        List<Map<String, Object>> examOrders = listValue(request, "examOrders");
        List<Map<String, Object>> imagingStudies = listValue(request, "imagingStudies");
        List<Map<String, Object>> prescriptions = listValue(request, "prescriptions");
        boolean completionMode = booleanValue(request.get("medicalRecordCompletion"))
            || "expand_normalize_complete".equalsIgnoreCase(stringValue(request.get("completionMode")));
        if (completionMode) {
            return medicalRecordCompletion(request, record, imagingStudies, prescriptions);
        }

        Map<String, Object> fallback = new LinkedHashMap<>();
        String chiefComplaint = stringValue(record, "chiefComplaint");
        String presentIllness = stringValue(record, "presentIllness");
        String diagnosis = stringValue(record, "diagnosis");
        String imagingSummary = imagingStudies.stream()
            .map(this::imagingSummaryText)
            .filter(text -> !text.isBlank())
            .reduce((left, right) -> left + "；" + right)
            .orElse("暂无 CT AI 结果，请结合问诊与检查结果判断。");
        fallback.put("summary", chiefComplaint.isBlank() ? "主诉信息不足，请先补充问诊。" : "主诉摘要：" + chiefComplaint);
        fallback.put("presentIllnessDraft", presentIllness.isBlank() ? "请补充症状起病时间、持续时间、诱因、伴随症状及诊治经过。" : presentIllness);
        fallback.put("diagnosisSuggestions", List.of(diagnosis.isBlank() ? "建议结合主诉、查体、检验检查后完善初步诊断。" : "现有病历诊断可先作为门诊初步判断，最终需由医生确认。"));
        fallback.put("treatmentSuggestions", List.of("结合 CT/检验结果与体征评估是否需要进一步检查、复查或专科会诊。"));
        fallback.put("prescriptionSuggestions", List.of());
        fallback.put("followUpSuggestions", List.of("如症状持续或加重，建议复诊或完善进一步检查。", imagingSummary));
        fallback.put("missingInfo", buildMissingInfo(record));
        fallback.put("riskAlerts", detectClinicalRiskAlerts(chiefComplaint + "\n" + presentIllness));
        fallback.put("ctSummary", imagingSummary);
        fallback.put("disclaimer", "AI 建议仅供医生参考，病历、诊断和处方需由医生最终确认。");
        boolean diagnosisEnabled = currentAiEnabled(AiPurpose.HOSPITAL_MEDICAL_RECORD);
        boolean prescriptionEnabled = currentAiEnabled(AiPurpose.PRESCRIPTION);
        fallback.put("diagnosisAvailable", diagnosisEnabled);
        fallback.put("diagnosisMessage", diagnosisEnabled ? "" : missingPurposeMessage(AiPurpose.HOSPITAL_MEDICAL_RECORD));
        fallback.put("diagnosisMock", !diagnosisEnabled);
        fallback.put("prescriptionAvailable", prescriptionEnabled);
        fallback.put("prescriptionMessage", prescriptionEnabled ? "" : missingPurposeMessage(AiPurpose.PRESCRIPTION));
        fallback.put("prescriptionMock", !prescriptionEnabled);
        fallback.put("mock", !diagnosisEnabled && !prescriptionEnabled);

        if (diagnosisEnabled) {
            String prompt = """
            你是门诊医生 AI 辅助诊疗助手，服务对象是专业医生。
            请严格输出 JSON，不要输出 Markdown。你只能给辅助建议，不能直接确诊，不能自动开具处方。
            JSON 结构如下：
            {
              "summary": "患者摘要",
              "presentIllnessDraft": "现病史草稿",
              "diagnosisSuggestions": ["诊断建议"],
              "treatmentSuggestions": ["治疗建议"],
              "prescriptionSuggestions": ["处方建议"],
              "followUpSuggestions": ["复查或进一步检查建议"],
              "missingInfo": ["仍需补充的问诊信息"],
              "riskAlerts": ["风险提示"],
              "ctSummary": "CT/影像 AI 摘要"
            }
            所有药物建议必须提醒医生核对过敏史、禁忌症、剂量和适应症。
            如果信息不足，请明确指出需要补充问诊。
            """;
            try {
                String content = chatJson(AiPurpose.HOSPITAL_MEDICAL_RECORD, prompt, request, record);
                Map<String, Object> parsed = parseJsonObject(content);
                fallback.put("summary", stringOrDefault(parsed.get("summary"), String.valueOf(fallback.get("summary"))));
                fallback.put("presentIllnessDraft", stringOrDefault(parsed.get("presentIllnessDraft"), String.valueOf(fallback.get("presentIllnessDraft"))));
                fallback.put("diagnosisSuggestions", stringListOrFallback(parsed.get("diagnosisSuggestions"), fallback.get("diagnosisSuggestions")));
                fallback.put("treatmentSuggestions", stringListOrFallback(parsed.get("treatmentSuggestions"), fallback.get("treatmentSuggestions")));
                fallback.put("followUpSuggestions", stringListOrFallback(parsed.get("followUpSuggestions"), fallback.get("followUpSuggestions")));
                fallback.put("missingInfo", stringListOrFallback(parsed.get("missingInfo"), fallback.get("missingInfo")));
                fallback.put("riskAlerts", stringListOrFallback(parsed.get("riskAlerts"), fallback.get("riskAlerts")));
                fallback.put("ctSummary", stringOrDefault(parsed.get("ctSummary"), String.valueOf(fallback.get("ctSummary"))));
                fallback.put("diagnosisMock", false);
                fallback.put("mock", false);
            } catch (Exception ignored) {
                fallback.put("diagnosisMock", true);
            }
        }

        if (prescriptionEnabled) {
            String prescriptionPrompt = """
                你是门诊医生 AI 辅助开药助手，服务对象是专业医生。
                请严格输出 JSON，不要输出 Markdown，不要直接生成正式处方医嘱。
                JSON 结构如下：
                {
                  "prescriptionSuggestions": ["开药建议1", "开药建议2"]
                }
                你的输出必须提醒医生核对过敏史、适应症、禁忌症、并用药、肝肾功能和剂量。
                如果当前信息不足，请明确说明暂不建议直接开药。
                """;
            try {
                String content = chatJson(AiPurpose.PRESCRIPTION, prescriptionPrompt, request, record);
                Map<String, Object> parsed = parseJsonObject(content);
                List<String> suggestions = stringList(parsed.get("prescriptionSuggestions"));
                fallback.put("prescriptionSuggestions", suggestions);
                fallback.put("prescriptionMock", false);
                fallback.put("mock", false);
            } catch (Exception ignored) {
                fallback.put("prescriptionMock", true);
            }
        }

        return fallback;
    }

    public Map<String, Object> prescriptionAssist(Map<String, Object> request) {
        Map<String, Object> record = mapValue(request, "record");
        if (!currentAiEnabled(AiPurpose.PRESCRIPTION)) {
            throw new IllegalStateException(missingPurposeMessage(AiPurpose.PRESCRIPTION));
        }
        String prompt = """
            你是门诊医生 AI 辅助开药助手，服务对象是专业医生。
            请严格输出 JSON，不要输出 Markdown，不要直接生成正式处方医嘱。
            必须先判断疾病系统和主要诊断，再给处方草稿建议。
            只允许根据本次请求中提供的当前患者病历生成处方。
            不得引用、延续或仿照其他患者的处方、上一轮推荐药品或历史对话。
            不得因为上一轮推荐过某类药品而继续推荐；每次必须重新识别当前主要诊断和疾病系统。
            必须严格基于病历中的主诉、现病史、诊断、检查结果、CT/影像结论、过敏史和处理意见生成建议。
            必须读取当前上下文 JSON 中的 record、examOrders、imagingStudies、ctContext、drugInventory；不要只根据 patientId 或空上下文生成处方。
            本次处方只能基于当前请求中的 requestId、patientId、appointmentId、medicalRecordId 对应患者；不得沿用历史患者、历史对话、上一位患者处方或上一轮输出。
            prescriptionSuggestions 中每条建议必须写明药品名称、用途、用法用量草案、推荐理由和风险核对点。
            药品名称必须优先使用 drugInventory 中存在的完整药品名称；如果确需建议药库外药品，必须明确写“药库缺失/需人工维护药品库”，不能伪装成已匹配药品。
            腰椎间盘突出、椎管狭窄、下肢放射痛、间歇性跛行等腰椎/骨科/神经根症状，不要把胃药、止泻药、促胃动力药作为主要治疗药物；除非病历明确存在胃病、消化道症状或医生问题明确要求胃黏膜保护。
            优先从请求中的 drugInventory 药品库选择药品名称；不确定或药库不存在时也要标明需要医生进一步确认，不能胡乱开药。
            所有输出仅供医生参考，必须提醒核对过敏史、禁忌症、并用药、肝肾功能和剂量。
            JSON 结构如下：
            {
              "summary": "处方辅助摘要",
              "diagnosisBasis": "疾病方向和依据",
              "prescriptionSuggestions": ["必须包含院内药品库中的药品名称和推荐理由"],
              "reasoningNotes": ["药品与诊断相关性的说明"],
              "contraindicationWarnings": ["禁忌和风险提示"]
            }
            如果病历信息不足，应返回无法准确生成和需要医生补充的信息，不要猜测上一位患者用药，不要推荐与诊断无关的药。
            """;
        try {
            String content = chatJson(AiPurpose.PRESCRIPTION, prompt, request, record);
            Map<String, Object> parsed = parseJsonObject(content);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("summary", stringOrDefault(parsed.get("summary"), ""));
            result.put("diagnosisBasis", stringOrDefault(parsed.get("diagnosisBasis"), ""));
            result.put("prescriptionSuggestions", stringList(parsed.get("prescriptionSuggestions")));
            result.put("reasoningNotes", stringList(parsed.get("reasoningNotes")));
            result.put("contraindicationWarnings", stringList(parsed.get("contraindicationWarnings")));
            result.put("prescriptionMock", false);
            result.put("mock", false);
            return result;
        } catch (Exception ex) {
            throw new IllegalStateException("AI 处方生成调用失败：" + ex.getMessage(), ex);
        }
    }

    private Map<String, Object> medicalRecordCompletion(
        Map<String, Object> request,
        Map<String, Object> record,
        List<Map<String, Object>> imagingStudies,
        List<Map<String, Object>> prescriptions
    ) {
        boolean enabled = currentAiEnabled(AiPurpose.HOSPITAL_MEDICAL_RECORD);
        log.info("Medical record completion requested realAiEnabled={}, recordId={}, appointmentId={}, fieldLengths={}",
            enabled,
            stringValue(record, "recordId"),
            stringValue(record, "appointmentId"),
            recordCompletionFieldLengths(record));
        if (!enabled) {
            throw new IllegalStateException(missingPurposeMessage(AiPurpose.HOSPITAL_MEDICAL_RECORD));
        }
        String prompt = """
            你是医生端病历补全 AI，服务对象是专业医生。
            任务：根据当前页面已填写的病历、患者信息、检查/影像/CT 结论和既有处方，生成“可直接写入电子病历”的结构化补全文本。

            硬性规则：
            1. 不得把原字段原封不动复制为输出。已有字段必须进行医学化规范、压缩歧义、补充合理细节或整理为更完整表达。
            2. 空字段必须根据主诉、现病史、诊断、检查/CT 结论推断保守、可审核的草稿。
            3. 输出必须是病历正文口吻，不要使用“建议补充”“可考虑写入”“供参考”等建议口吻。
            4. 未提供的阴性体征、阳性体征、生命体征、检验结果不得编造为确定事实；查体未提供时，physicalExam 必须写成“查体记录待完善：……”并列出应记录项目，不得写具体角度、肌力等级、反射结果。
            5. 腰椎/椎间盘/椎管狭窄上下文必须围绕腰痛、下肢放射痛/麻木、间歇性跛行、腰椎查体、影像所见和保守治疗组织。
            6. 除非上下文已提供处方或用药记录，prescriptionSummary 不得编造具体药名、剂量和频次；可以写“暂无明确处方记录，处方待医生结合禁忌证和药品库开具”。
            7. 必须严格输出 JSON，不要输出 Markdown、解释或代码块。

            JSON 字段固定如下：
            {
              "chiefComplaint": "规范化主诉",
              "presentIllness": "扩写后的现病史",
              "pastHistory": "既往史",
              "allergyHistory": "过敏史",
              "currentTreatment": "现病治疗情况",
              "physicalExam": "查体和专科情况",
              "diagnosis": "初步诊断",
              "auxiliaryExam": "辅助检查 / 检查检验建议",
              "treatmentPlan": "处理意见 / 诊疗方案",
              "prescriptionSummary": "处方摘要",
              "notes": "注意事项"
            }
            """;
        try {
            log.info("Medical record completion calling real AI provider purpose={}", AiPurpose.HOSPITAL_MEDICAL_RECORD.scope());
            String content = chatJson(AiPurpose.HOSPITAL_MEDICAL_RECORD, prompt, request, record);
            Map<String, Object> parsed = parseJsonObject(content);
            Map<String, Object> draft = normalizeMedicalRecordCompletion(parsed);
            boolean empty = draft.values().stream().map(this::stringValue).allMatch(String::isBlank);
            boolean copied = isMostlyCopied(record, draft);
            log.info("Medical record completion AI returned empty={}, copied={}, draftFields={}", empty, copied, recordCompletionFieldLengths(draft));
            if (empty) {
                throw new IllegalStateException("AI 未返回可用的病历补全内容");
            }
            if (copied) {
                throw new IllegalStateException("AI 返回内容与原病历高度一致，未生成有效补全");
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("source", "ai");
            result.put("mock", false);
            result.put("completionDraft", draft);
            result.put("summary", "已根据当前病历内容生成补全、扩写和规范化草稿。");
            result.put("disclaimer", "AI 生成内容需医生审核后保存，仅供医生参考。");
            result.put("context", Map.of(
                "recordId", stringValue(record, "recordId"),
                "appointmentId", stringValue(record, "appointmentId"),
                "imagingStudyCount", imagingStudies.size(),
                "prescriptionCount", prescriptions.size()
            ));
            result.putAll(draft);
            return result;
        } catch (IllegalStateException ex) {
            log.warn("Medical record completion failed: {}", ex.getMessage());
            throw ex;
        } catch (Exception ex) {
            log.warn("Medical record completion AI call failed: {}", ex.getMessage());
            throw new IllegalStateException("AI 病历补全调用失败：" + ex.getMessage(), ex);
        }
    }

    public Map<String, Object> schedulePlan(Map<String, Object> request) {
        List<Map<String, Object>> draftSchedules = listValue(request, "draftSchedules");
        List<String> warnings = stringList(request.get("warnings"));
        List<String> unmet = stringList(request.get("unmetDemands"));

        Map<String, Object> fallback = new LinkedHashMap<>();
        boolean schedulingEnabled = currentAiEnabled(AiPurpose.SCHEDULING);
        fallback.put("summary", "已生成 " + draftSchedules.size() + " 条排班草案，请管理员确认后保存。");
        fallback.put("warnings", warnings);
        fallback.put("unmetDemands", unmet);
        fallback.put("disclaimer", "AI 智能排班仅生成草案，正式排班需由管理员确认后保存。");
        fallback.put("available", schedulingEnabled);
        fallback.put("message", schedulingEnabled ? "" : missingPurposeMessage(AiPurpose.SCHEDULING));
        if (!schedulingEnabled) {
            fallback.put("mock", true);
            return fallback;
        }

        String prompt = """
            你是医院排班辅助助手。请根据已有排班草案、警告和约束输出严格 JSON，不要输出 Markdown。
            JSON 结构如下：
            {
              "summary": "排班方案摘要",
              "warnings": ["管理员需要关注的问题"],
              "unmetDemands": ["无法满足的排班需求"]
            }
            只做草案说明，不要宣称已经正式生效。
            """;
        try {
            String content = chatJson(AiPurpose.SCHEDULING, prompt, request, null);
            Map<String, Object> parsed = parseJsonObject(content);
            parsed.put("disclaimer", fallback.get("disclaimer"));
            parsed.put("available", true);
            parsed.put("message", "");
            parsed.put("mock", false);
            return parsed;
        } catch (Exception ignored) {
            fallback.put("mock", true);
            return fallback;
        }
    }

    private String callOpenAiCompatible(AiPurpose purpose, AiDtos.AiRequest request, String systemPrompt) {
        try {
            AiRuntimeProvider provider = aiProviderSettingsService.resolveProvider(purpose);
            List<Map<String, String>> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content", systemPrompt));
            messages.add(Map.of("role", "user", "content", "当前页面上下文 JSON：" + objectMapper.writeValueAsString(request.pageContext())));
            if (request.currentRecord() != null && !request.currentRecord().isEmpty()) {
                messages.add(Map.of("role", "user", "content", "当前病历草稿 JSON：" + objectMapper.writeValueAsString(request.currentRecord())));
            }
            if (request.messages() != null) {
                for (AiDtos.ChatMessage message : request.messages()) {
                    messages.add(Map.of(
                        "role", message.role() == null ? "user" : message.role(),
                        "content", message.content() == null ? "" : message.content()
                    ));
                }
            }
            return openAiCompatibleClient.chat(provider, purpose, messages, request.model());
        } catch (AiProviderConfigurationException ex) {
            throw ex;
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("AI 服务调用异常：" + ex.getMessage(), ex);
        }
    }

    private String chatJson(AiPurpose purpose, String systemPrompt, Map<String, Object> pageContext, Map<String, Object> currentRecord) throws Exception {
        AiRuntimeProvider provider = aiProviderSettingsService.resolveProvider(AiConfigScope.forPurpose(purpose), purpose);
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt + "\n" + GENERAL_SAFETY_PROMPT));
        messages.add(Map.of("role", "user", "content", "当前上下文 JSON：" + objectMapper.writeValueAsString(pageContext)));
        if (currentRecord != null && !currentRecord.isEmpty()) {
            messages.add(Map.of("role", "user", "content", "当前病历 JSON：" + objectMapper.writeValueAsString(currentRecord)));
        }
        return openAiCompatibleClient.chat(provider, purpose, messages, null);
    }

    private boolean currentAiEnabled(AiPurpose purpose) {
        try {
            return aiProviderSettingsService.resolveProvider(AiConfigScope.forPurpose(purpose), purpose).enabled();
        } catch (AiProviderConfigurationException ex) {
            if ("AI_PROVIDER_CONFLICT".equals(ex.code())) {
                throw ex;
            }
            return false;
        }
    }

    private AiDtos.AiRequest appendUserInstruction(AiDtos.AiRequest request, String instruction) {
        List<AiDtos.ChatMessage> messages = new ArrayList<>();
        if (request.messages() != null) {
            messages.addAll(request.messages());
        }
        messages.add(new AiDtos.ChatMessage("user", instruction));
        return new AiDtos.AiRequest(
            request.caseId(),
            request.contextKey(),
            request.recordId(),
            request.studyId(),
            request.sessionId(),
            request.model(),
            request.message(),
            messages,
            request.visionImages(),
            request.pageContext(),
            request.currentRecord()
        );
    }

    private AnalysisDraft buildAnalysisDraft(Map<String, Object> context) {
        List<Map<String, Object>> consensus = listValue(context, "consensus");
        Map<String, Object> probabilities = mapValue(context, "probabilities");
        boolean lumbarMode = Boolean.TRUE.equals(context == null ? false : context.get("lumbarMode")) || isLumbarContext(context);
        String bodyPart = lumbarMode ? "腰椎/脊柱" : stringOrDefault(context == null ? "" : context.get("bodyPart"), "当前部位");
        Map<String, Object> window = mapValue(context, "window");
        Map<String, Object> volumeInfo = mapValue(context, "volumeInfo");
        List<AiDtos.Finding> findings = new ArrayList<>();

        for (Map<String, Object> item : consensus) {
            boolean positive = Boolean.TRUE.equals(item.get("positive"));
            int positiveVotes = intValue(item.get("positiveVotes"));
            int totalVotes = intValue(item.get("totalVotes"));
            if (positive || positiveVotes > 0) {
                String field = stringValue(item, "field");
                String name = stringValue(item, "labelCn");
                Double probability = doubleValue(probabilities.get(field));
                String basis = "读片共识阳性数 %d/%d%s".formatted(
                    positiveVotes,
                    totalVotes,
                    probability == null ? "" : "，预测概率 " + field + "=" + String.format("%.2f", probability)
                );
                findings.add(new AiDtos.Finding(name.isBlank() ? field : name, basis, positive ? "中" : "低"));
            }
        }

        if (findings.isEmpty()) {
            probabilities.entrySet().stream()
                .map(entry -> Map.entry(entry.getKey(), doubleValue(entry.getValue())))
                .filter(entry -> entry.getValue() != null)
                .sorted(Map.Entry.<String, Double>comparingByValue(Comparator.reverseOrder()))
                .limit(2)
                .filter(entry -> entry.getValue() >= 0.25)
                .forEach(entry -> findings.add(new AiDtos.Finding(
                    entry.getKey(),
                    "无阳性共识，但预测概率 " + entry.getKey() + "=" + String.format("%.2f", entry.getValue()),
                    entry.getValue() >= 0.5 ? "中" : "低"
                )));
        }

        boolean hasAbnormality = !findings.isEmpty();
        double maxProbability = probabilities.values().stream()
            .map(this::doubleValue)
            .filter(value -> value != null)
            .mapToDouble(Double::doubleValue)
            .max()
            .orElse(0.0);
        long positiveConsensus = consensus.stream().filter(item -> Boolean.TRUE.equals(item.get("positive"))).count();
        String riskLevel = "证据不足";
        boolean hasEvidenceForLow = !probabilities.isEmpty() || !consensus.isEmpty();
        if (positiveConsensus > 0 || maxProbability >= 0.65) {
            riskLevel = "高风险";
        } else if (hasAbnormality || maxProbability >= 0.35) {
            riskLevel = "中风险";
        } else if (hasEvidenceForLow) {
            riskLevel = "低风险";
        }

        String caseId = stringValue(context, "caseId");
        String summary = switch (riskLevel) {
            case "高风险" -> "当前病例 " + caseId + "（" + bodyPart + "）的结构化数据提示存在需要重点复核的阳性风险。";
            case "中风险" -> "当前病例 " + caseId + "（" + bodyPart + "）存在部分阳性票数或较高预测概率，建议结合原始切片复核。";
            case "证据不足" -> "当前页面上下文不足以形成稳定辅助判断。";
            default -> lumbarMode
                ? "当前病例 " + caseId + " 为腰椎/脊柱影像，结构化数据未提示明确阳性共识，仍需重点复核矢状位 MPR 与轴位椎间盘层面。"
                : "当前病例 " + caseId + " 未见明确阳性共识，预测概率整体偏低。";
        };

        List<String> suggestions = lumbarMode ? List.of(
            "建议以 Sagittal 矢状位为主视图，结合 Axial 轴位逐层复核椎间盘、椎管、侧隐窝和神经孔。",
            "当前窗宽窗位 WW " + stringOrDefault(window.get("ww"), "") + " / WL " + stringOrDefault(window.get("wl"), "") + "，窗源：" + stringOrDefault(window.get("source"), "未提供") + "；如为非 HU NIfTI，应优先结合自动窗宽复核。",
            "结合 shape/spacing/intensity range 判断数据质量；若提示 mask/label，不应按原始 CT 诊断。",
            "请同步关注病历中的腰痛、下肢麻木、椎间盘突出、椎管狭窄等相关描述。"
        ) : List.of(
            "建议结合原始轴位图像和 MPR 图像复核可疑高密度影。",
            "必要时结合临床症状、既往影像和随访检查。",
            "AI 输出为辅助参考，病历和报告保存前需由医生审核。"
        );
        if (Boolean.TRUE.equals(volumeInfo.get("labelLike"))) {
            findings.add(new AiDtos.Finding("疑似 mask/label 数据", "强度值离散且数量很少，当前 volumeInfo 标记 labelLike=true", "中"));
        }
        return new AnalysisDraft(riskLevel, hasAbnormality, summary, findings, suggestions);
    }

    private boolean isLumbarContext(Map<String, Object> context) {
        if (context == null) {
            return false;
        }
        String text = (
            stringValue(context, "bodyPart") + " " +
            stringValue(context, "imageFilePath") + " " +
            stringValue(context, "selectedSequence") + " " +
            stringValue(mapValue(context, "imagingStudy"), "studyDescription")
        ).toLowerCase(Locale.ROOT);
        return containsAny(text, "lumbar", "spine", "vertebra", "vertebral", "腰椎", "脊柱", "椎体", "椎间盘");
    }

    private String stringValue(Map<String, Object> map, String key) {
        if (map == null || map.get(key) == null) {
            return "";
        }
        return String.valueOf(map.get(key));
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private boolean booleanValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        return "true".equalsIgnoreCase(stringValue(value));
    }

    private int intValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (Exception ignored) {
            return 0;
        }
    }

    private Double doubleValue(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (Exception ignored) {
            return null;
        }
    }

    private Map<String, Object> mapValue(Map<String, Object> map, String key) {
        if (map == null || !(map.get(key) instanceof Map<?, ?> raw)) {
            return Map.of();
        }
        return objectMapper.convertValue(raw, new TypeReference<>() {
        });
    }

    private List<Map<String, Object>> listValue(Map<String, Object> map, String key) {
        if (map == null || !(map.get(key) instanceof List<?> raw)) {
            return List.of();
        }
        return objectMapper.convertValue(raw, new TypeReference<>() {
        });
    }

    private List<String> stringList(Object raw) {
        if (raw instanceof List<?> list) {
            return list.stream().filter(Objects::nonNull).map(String::valueOf).toList();
        }
        return List.of();
    }

    private List<String> stringListOrFallback(Object raw, Object fallback) {
        List<String> values = stringList(raw);
        return values.isEmpty() ? stringList(fallback) : values;
    }

    private String stringOrDefault(Object value, String fallback) {
        String text = value == null ? "" : String.valueOf(value).trim();
        return text.isBlank() ? fallback : text;
    }

    private String missingPurposeMessage(AiPurpose purpose) {
        return "当前用途未配置可用 AI 服务，请先在设置页配置并启用：" + purpose.label();
    }

    private Map<String, Object> parseJsonObject(String content) throws Exception {
        String normalized = content == null ? "{}" : content.trim();
        if (normalized.startsWith("```")) {
            normalized = normalized.replaceFirst("^```[a-zA-Z]*", "").replaceFirst("```$", "").trim();
        }
        return objectMapper.readValue(normalized, new TypeReference<>() {
        });
    }

    private Map<String, Object> normalizeMedicalRecordCompletion(Map<String, Object> parsed) {
        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("chiefComplaint", stringOrDefault(parsed.get("chiefComplaint"), ""));
        draft.put("presentIllness", stringOrDefault(parsed.get("presentIllness"), ""));
        draft.put("pastHistory", stringOrDefault(parsed.get("pastHistory"), ""));
        draft.put("allergy", stringOrDefault(firstNonBlank(parsed.get("allergy"), parsed.get("allergyHistory")), ""));
        draft.put("presentTreat", stringOrDefault(firstNonBlank(parsed.get("presentTreat"), parsed.get("currentTreatment")), ""));
        draft.put("physique", stringOrDefault(firstNonBlank(parsed.get("physique"), parsed.get("physicalExam"), parsed.get("specialistExam")), ""));
        draft.put("diagnosis", stringOrDefault(firstNonBlank(parsed.get("diagnosis"), parsed.get("preliminaryDiagnosis")), ""));
        draft.put("proposal", stringOrDefault(firstNonBlank(parsed.get("proposal"), parsed.get("auxiliaryExam"), parsed.get("examSuggestion")), ""));
        draft.put("cure", stringOrDefault(firstNonBlank(parsed.get("cure"), parsed.get("treatmentPlan"), parsed.get("treatmentAdvice")), ""));
        draft.put("prescriptionText", stringOrDefault(firstNonBlank(parsed.get("prescriptionText"), parsed.get("prescriptionSummary")), ""));
        draft.put("careful", stringOrDefault(firstNonBlank(parsed.get("careful"), parsed.get("notes"), parsed.get("doctorAdvice")), ""));
        return draft;
    }

    private Object firstNonBlank(Object... values) {
        for (Object value : values) {
            if (!stringValue(value).isBlank()) {
                return value;
            }
        }
        return "";
    }

    private Map<String, Integer> recordCompletionFieldLengths(Map<String, Object> record) {
        Map<String, Integer> fields = new LinkedHashMap<>();
        for (String field : List.of("chiefComplaint", "presentIllness", "pastHistory", "allergy", "presentTreat", "physique", "diagnosis", "proposal", "cure", "prescriptionText", "careful")) {
            fields.put(field, stringValue(record.get(field)).length());
        }
        return fields;
    }

    private boolean isMostlyCopied(Map<String, Object> original, Map<String, Object> draft) {
        List<String> comparable = new ArrayList<>();
        int copied = 0;
        for (String field : List.of("chiefComplaint", "presentIllness", "pastHistory", "allergy", "presentTreat", "physique", "diagnosis", "proposal", "cure", "prescriptionText", "careful")) {
            String source = stringValue(original.get(field));
            String generated = stringValue(draft.get(field));
            if (source.isBlank() || generated.isBlank()) {
                continue;
            }
            comparable.add(field);
            if (similarityRatio(source, generated) >= 0.92 && normalizeForSimilarity(generated).length() <= normalizeForSimilarity(source).length() * 1.15) {
                copied += 1;
            }
        }
        return !comparable.isEmpty() && copied >= Math.max(2, (int) Math.ceil(comparable.size() * 0.65));
    }

    private double similarityRatio(String left, String right) {
        String a = normalizeForSimilarity(left);
        String b = normalizeForSimilarity(right);
        if (a.isBlank() || b.isBlank()) {
            return 0;
        }
        if (a.equals(b)) {
            return 1;
        }
        String shorter = a.length() <= b.length() ? a : b;
        String longer = a.length() > b.length() ? a : b;
        if (longer.contains(shorter)) {
            return shorter.length() / (double) longer.length();
        }
        long overlap = shorter.chars().distinct().filter(ch -> longer.indexOf(ch) >= 0).count();
        long total = shorter.chars().distinct().count();
        return total == 0 ? 0 : overlap / (double) total;
    }

    private String normalizeForSimilarity(String value) {
        return stringValue(value)
            .replaceAll("\\s+", "")
            .replaceAll("[，。；、:：“”\"'\\-—（）()]", "")
            .toLowerCase(Locale.ROOT);
    }

    private Map<String, Object> buildTriageFallback(String transcript, List<Map<String, Object>> departments, List<String> emergencyWarnings) {
        Map<String, Object> recommendation = matchDepartmentRecommendation(transcript, departments);
        String stage;
        String reply;
        String departmentName = stringOrDefault(recommendation.get("departmentName"), "");
        String reason = stringOrDefault(recommendation.get("reason"), "");
        List<String> triageQuestions = buildTriageQuestions(transcript);
        boolean insufficient = isTriageInformationInsufficient(transcript);
        String riskLevel = insufficient ? "" : (!emergencyWarnings.isEmpty() ? "HIGH" : stringOrDefault(recommendation.get("riskLevel"), "MEDIUM"));
        boolean emergencySuggested = !emergencyWarnings.isEmpty();
        String urgencyLevel = emergencySuggested ? "EMERGENCY" : defaultTriageUrgency(riskLevel);
        String recommendedRegistrationLevel = emergencySuggested ? "EMERGENCY" : defaultTriageRegistrationLevel(riskLevel);
        String riskReason = "";
        String suggestedVisitTime = defaultTriageVisitTime(urgencyLevel, riskLevel);
        String registrationReason = defaultTriageRegistrationReason(recommendedRegistrationLevel, riskLevel, emergencySuggested);
        if (!emergencyWarnings.isEmpty()) {
            stage = "EMERGENCY";
            if (departmentName.isBlank()) {
                departmentName = firstDepartmentName(departments, "急诊科", "急诊", "骨科", "外科");
            }
            riskReason = "当前描述包含急诊危险信号，需要优先排除急性严重疾病。";
            reply = "根据您当前描述，存在需要尽快线下处理的高危情况，建议优先前往急诊或立即就医，再由患者自行确认后续挂号。";
        } else if (insufficient) {
            stage = "RECOMMENDED";
            departmentName = departmentName.isBlank() ? "建议咨询人工导诊" : departmentName;
            reason = "现有信息不足以稳定完成风险评估，建议继续补充症状、部位、持续时间和伴随表现。";
            reply = "目前信息不足，暂无法完成风险评估，请继续补充症状细节后再选择挂号科室。";
        } else if (!departmentName.isBlank()) {
            stage = "RECOMMENDED";
            riskReason = defaultTriageRiskReason(riskLevel, reason);
            reply = "根据您目前的症状描述，建议优先考虑「" + departmentName + "」就诊。最终仍请由患者自行确认并手动预选科室。";
        } else {
            stage = "RECOMMENDED";
            departmentName = "建议咨询人工导诊";
            reason = "现有信息不足以稳定匹配系统科室，建议人工导诊进一步分诊。";
            riskLevel = "";
            urgencyLevel = "";
            recommendedRegistrationLevel = "";
            suggestedVisitTime = "";
            registrationReason = "";
            reply = "目前还无法稳定匹配到系统科室，建议先咨询人工导诊，再由患者自行确认挂号科室。";
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("reply", reply);
        payload.put("stage", stage);
        payload.put("recommendedDepartmentName", departmentName);
        payload.put("reason", reason);
        payload.put("riskLevel", riskLevel);
        payload.put("riskLabel", riskLevelLabel(riskLevel));
        payload.put("riskReason", riskReason);
        payload.put("urgencyLevel", urgencyLevel);
        payload.put("suggestedVisitTime", suggestedVisitTime);
        payload.put("recommendedRegistrationLevel", recommendedRegistrationLevel);
        payload.put("registrationReason", registrationReason);
        payload.put("emergencySuggested", emergencySuggested);
        payload.put("questionsToAsk", triageQuestions);
        payload.put("followUpQuestions", triageQuestions);
        payload.put("emergencyWarnings", emergencyWarnings);
        payload.put("preselectable", !departmentName.isBlank() && !"建议咨询人工导诊".equals(departmentName));
        payload.put("recommendation", recommendation.isEmpty() ? Map.of(
            "departmentName", departmentName,
            "reason", reason,
            "riskLevel", riskLevel,
            "riskLabel", riskLevelLabel(riskLevel),
            "riskReason", riskReason,
            "urgencyLevel", urgencyLevel,
            "suggestedVisitTime", suggestedVisitTime,
            "recommendedRegistrationLevel", recommendedRegistrationLevel,
            "registrationReason", registrationReason,
            "emergencySuggested", emergencySuggested
        ) : recommendation);
        payload.put("disclaimer", "AI 风险评估仅用于辅助导诊，不构成医学诊断。若症状突然加重或出现胸痛、呼吸困难、意识障碍、肢体无力、大量出血等情况，请立即前往急诊。");
        return payload;
    }

    private boolean isTriageInformationInsufficient(String transcript) {
        String text = transcript == null ? "" : transcript.replaceAll("\\s+", "");
        if (text.length() < 12) {
            return true;
        }
        return containsAny(text, "不舒服", "难受") && !containsAny(text,
            "痛", "发热", "发烧", "咳", "晕", "麻", "吐", "腹泻", "胸闷", "呼吸", "无力", "出血", "咽", "腰", "腿");
    }

    private String defaultTriageUrgency(String riskLevel) {
        return switch (riskLevel) {
            case "HIGH" -> "URGENT";
            case "MEDIUM" -> "SOON";
            case "LOW" -> "ROUTINE";
            default -> "";
        };
    }

    private String defaultTriageRegistrationLevel(String riskLevel) {
        return switch (riskLevel) {
            case "HIGH" -> "SPECIALIST";
            case "MEDIUM" -> "ASSOCIATE_SPECIALIST";
            case "LOW" -> "GENERAL";
            default -> "";
        };
    }

    private String defaultTriageVisitTime(String urgencyLevel, String riskLevel) {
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

    private String defaultTriageRegistrationReason(String registrationLevel, String riskLevel, boolean emergencySuggested) {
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

    private String defaultTriageRiskReason(String riskLevel, String reason) {
        return switch (riskLevel) {
            case "HIGH" -> "症状严重、进展或伴随表现提示需要尽快由相关专科评估；当前未识别为必须急诊时，仍需警惕病情变化。";
            case "MEDIUM" -> reason.isBlank()
                ? "症状持续、反复或影响功能，可能需要进一步检查评估，但当前未发现明确急诊危险信号。"
                : reason + "，当前未发现明确急诊危险信号。";
            case "LOW" -> "症状较轻、病程较短且当前未见明显危险信号，可先按常规门诊评估。";
            default -> "";
        };
    }

    private String riskLevelLabel(String riskLevel) {
        return switch (riskLevel) {
            case "HIGH" -> "高风险";
            case "MEDIUM" -> "中风险";
            case "LOW" -> "低风险";
            default -> "";
        };
    }

    private List<String> detectEmergencyWarnings(String transcript) {
        String text = transcript == null ? "" : transcript.toLowerCase(Locale.ROOT);
        List<String> warnings = new ArrayList<>();
        if (containsAny(text, "胸痛", "呼吸困难", "气促")) {
            warnings.add("存在胸痛或呼吸困难描述，请及时急诊评估。");
        }
        if (containsAny(text, "意识障碍", "昏迷", "抽搐")) {
            warnings.add("存在意识障碍相关描述，请及时急诊评估。");
        }
        if (containsAny(text, "大量出血", "大出血", "便血不止", "骨头外露")) {
            warnings.add("存在大量出血风险，请及时急诊评估。");
        }
        if (containsAny(text, "偏瘫", "一侧肢体无力", "肢体无力", "口角歪", "口角歪斜", "说话不清", "言语不清")) {
            warnings.add("存在疑似卒中表现，请尽快急诊评估。");
        }
        if (containsAny(text, "会阴麻木", "大小便异常", "尿潴留", "大小便失禁") && containsAny(text, "腰", "背", "腿")) {
            warnings.add("腰背痛伴大小便或会阴区异常，请尽快急诊评估。");
        }
        if (containsAny(text, "剧烈腹痛", "高热不退", "剧烈疼痛")) {
            warnings.add("症状较重，请尽快线下就医或急诊评估。");
        }
        if (containsAny(text, "车祸", "出车祸", "高处坠落", "坠落", "骨折", "不能走路")) {
            warnings.add("存在外伤或疑似骨折描述，建议尽快急诊或外伤专科评估。");
        }
        if (containsAny(text, "孕妇", "怀孕") && containsAny(text, "出血", "腹痛", "剧痛")) {
            warnings.add("孕期合并严重不适，请尽快急诊或妇产科评估。");
        }
        if (containsAny(text, "老人", "老年", "儿童", "小孩", "宝宝") && containsAny(text, "高烧", "呼吸困难", "意识不清")) {
            warnings.add("特殊人群伴严重症状，请尽快急诊评估。");
        }
        return warnings;
    }

    private Map<String, Object> matchDepartmentRecommendation(String transcript, List<Map<String, Object>> departments) {
        String raw = transcript == null ? "" : transcript.toLowerCase(Locale.ROOT);
        // 否定表述（“没有发热”“无呕吐”等）是鉴别信息，不能当作症状命中，否则会把头痛误判成呼吸内科
        String text = raw.replaceAll("(没有|无明显|无|否认|未出现|不伴|无任何)[^，。；,;\\s]{0,4}?(发热|发烧|咳嗽|气喘|胸闷|呼吸困难|呕吐|恶心|头痛|头晕|腹痛|腹泻|咽痛|皮疹|瘙痒|骨折|外伤)", " ");
        String departmentName = "";
        String reason = "";
        String riskLevel = "MEDIUM";
        boolean emergencySuggested = false;
        if (containsAny(text, "车祸", "出车祸", "高处坠落", "骨折", "不能走路", "明显外伤")) {
            departmentName = firstDepartmentName(departments, "急诊科", "急诊", "骨科", "外科");
            reason = "存在外伤或疑似骨折表现，需要优先进行急诊或创伤评估。";
            riskLevel = "HIGH";
            emergencySuggested = true;
        } else if (containsAny(text, "咳嗽", "发烧", "发热", "气喘", "胸闷", "呼吸", "咽痛")) {
            departmentName = firstDepartmentName(departments, "呼吸内科", "内科");
            reason = "症状以呼吸道或发热相关描述为主。";
            riskLevel = containsAny(text, "轻微", "一天", "无发热", "无呼吸困难", "不影响进食") ? "LOW" : "MEDIUM";
        } else if (containsAny(text, "头痛", "头晕", "偏头痛", "麻木")) {
            departmentName = firstDepartmentName(departments, "神经内科", "内科");
            reason = "症状涉及头痛头晕或神经系统不适。";
            riskLevel = containsAny(text, "反复加重", "呕吐", "视物模糊", "剧烈头痛") ? "HIGH" : "MEDIUM";
        } else if (containsAny(text, "腹痛", "腹泻", "恶心", "呕吐", "胃")) {
            departmentName = firstDepartmentName(departments, "消化内科", "内科");
            reason = "症状以消化系统不适为主。";
            riskLevel = containsAny(text, "剧烈", "持续加重", "黑便", "便血") ? "HIGH" : "MEDIUM";
        } else if (containsAny(text, "关节", "扭伤", "骨折", "腰腿痛", "腰痛", "放射痛", "左腿", "右腿")) {
            departmentName = firstDepartmentName(departments, "骨科");
            reason = "症状偏向骨关节或运动系统问题。";
            riskLevel = containsAny(text, "三个月", "放射", "走路后加重", "影响行走") ? "MEDIUM" : riskLevel;
        } else if (containsAny(text, "月经", "白带", "怀孕", "孕")) {
            departmentName = firstDepartmentName(departments, "妇产科", "妇科");
            reason = "症状涉及妇科或妊娠相关问题。";
        } else if (containsAny(text, "儿童", "小孩", "宝宝")) {
            departmentName = firstDepartmentName(departments, "儿科");
            reason = "就诊对象为儿童，优先建议儿科。";
        } else if (containsAny(text, "皮疹", "瘙痒", "过敏")) {
            departmentName = firstDepartmentName(departments, "皮肤科");
            reason = "症状涉及皮肤或过敏相关问题。";
        } else if (containsAny(text, "耳鸣", "鼻塞", "咽痛", "嗓子")) {
            departmentName = firstDepartmentName(departments, "耳鼻喉科");
            reason = "症状涉及耳鼻喉部位。";
        }
        if (departmentName.isBlank()) {
            return Map.of();
        }
        return new LinkedHashMap<>(Map.of(
            "departmentName", departmentName,
            "reason", reason,
            "riskLevel", riskLevel,
            "emergencySuggested", emergencySuggested,
            "preselectable", !"建议咨询人工导诊".equals(departmentName)
        ));
    }

    private String buildTriageSummary(String symptomDescription, String discomfortLocation, String durationText, String additionalDetails, String transcript) {
        List<String> parts = new ArrayList<>();
        if (!symptomDescription.isBlank()) {
            parts.add("初始症状：" + symptomDescription);
        }
        if (!discomfortLocation.isBlank()) {
            parts.add("不适部位：" + discomfortLocation);
        }
        if (!durationText.isBlank()) {
            parts.add("持续时间/发生时间：" + durationText);
        }
        if (!additionalDetails.isBlank()) {
            parts.add("补充说明：" + additionalDetails);
        }
        if (!transcript.isBlank()) {
            parts.add("完整对话：" + transcript);
        }
        return String.join("\n", parts);
    }

    private List<String> buildTriageQuestions(String transcript) {
        String text = transcript == null ? "" : transcript.toLowerCase(Locale.ROOT);
        if (containsAny(text, "车祸", "骨折", "扭伤", "跌倒")) {
            return List.of(
                "具体是哪个部位受伤或骨折？",
                "是否有明显出血、骨头外露或严重畸形？",
                "是否伴有头晕、呼吸困难或意识不清？"
            );
        }
        return List.of(
            "是否还有发热、出血、胸闷、呼吸困难等伴随症状？",
            "是否属于儿童、孕妇、老人或有慢性基础疾病？"
        );
    }

    private List<String> buildPrescriptionFallback(String chiefComplaint, String diagnosis, List<Map<String, Object>> prescriptions) {
        if (!prescriptions.isEmpty()) {
            return List.of("当前已存在处方记录，请医生重点核对是否需要续方、停药或调整剂量。");
        }
        if (containsAny((chiefComplaint + diagnosis).toLowerCase(Locale.ROOT), "咳嗽", "发热")) {
            return List.of("如考虑呼吸道感染，可评估对症退热、止咳化痰方案；处方前请核对过敏史、年龄、合并症和剂量。");
        }
        return List.of("当前信息不足以直接给出具体用药，建议结合过敏史、诊断、肝肾功能和并用药后由医生决定处方。");
    }

    private List<String> buildMissingInfo(Map<String, Object> record) {
        List<String> missing = new ArrayList<>();
        if (stringValue(record, "chiefComplaint").isBlank()) {
            missing.add("缺少主诉。");
        }
        if (stringValue(record, "presentIllness").isBlank()) {
            missing.add("缺少现病史。");
        }
        if (stringValue(record, "allergy").isBlank()) {
            missing.add("缺少过敏史，开药前需补充。");
        }
        if (stringValue(record, "physique").isBlank()) {
            missing.add("缺少体格检查信息。");
        }
        return missing;
    }

    private List<String> detectClinicalRiskAlerts(String text) {
        List<String> alerts = new ArrayList<>();
        for (String warning : detectEmergencyWarnings(text)) {
            alerts.add(warning);
        }
        if (containsAny(text.toLowerCase(Locale.ROOT), "过敏", "青霉素过敏")) {
            alerts.add("患者可能存在过敏风险，处方前请再次核对过敏史。");
        }
        return alerts;
    }

    private String imagingSummaryText(Map<String, Object> study) {
        Map<String, Object> aiReport = mapValue(study, "aiReport");
        String impression = stringValue(aiReport, "impression");
        if (!impression.isBlank()) {
            return impression;
        }
        String findings = stringValue(aiReport, "findings");
        if (!findings.isBlank()) {
            return findings;
        }
        return stringValue(study, "studyDescription");
    }

    private String firstDepartmentName(List<Map<String, Object>> departments, String... candidates) {
        for (String candidate : candidates) {
            for (Map<String, Object> department : departments) {
                String deptName = stringValue(department, "deptName");
                if (deptName.contains(candidate)) {
                    return deptName;
                }
            }
        }
        return Arrays.stream(candidates).findFirst().orElse("");
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private record AnalysisDraft(
        String riskLevel,
        boolean hasAbnormality,
        String summary,
        List<AiDtos.Finding> findings,
        List<String> suggestions
    ) {
    }
}
