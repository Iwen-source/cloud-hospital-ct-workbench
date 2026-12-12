package com.bababoyi.ctrebuild.ai;

import com.bababoyi.ctrebuild.settings.AiProviderSettingsService.AiRuntimeProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class OpenAiCompatibleClient {
    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleClient.class);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OpenAiCompatibleClient(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();
    }

    public String chat(AiRuntimeProvider provider, AiPurpose purpose, List<Map<String, String>> messages) {
        return chatRaw(provider, purpose, new ArrayList<>(messages), null, false, 0);
    }

    public String chat(AiRuntimeProvider provider, AiPurpose purpose, List<Map<String, String>> messages, String modelOverride) {
        return chatRaw(provider, purpose, new ArrayList<>(messages), modelOverride, false, 0);
    }

    public String chatMultimodal(AiRuntimeProvider provider, AiPurpose purpose, List<Map<String, Object>> messages, String modelOverride, int imageCount) {
        return chatRaw(provider, purpose, messages, modelOverride, false, imageCount);
    }

    public String test(AiRuntimeProvider provider) {
        return chatRaw(
            provider,
            AiPurpose.CHAT,
            new ArrayList<>(List.of(
                Map.of("role", "system", "content", "你是 CT 工作站连接测试助手。"),
                Map.of("role", "user", "content", "请只回复 OK。")
            )),
            null,
            true,
            0
        );
    }

    public AiDtos.ModelListResponse models(AiRuntimeProvider provider) {
        validateProvider(provider);
        String defaultModel = provider.model();
        List<AiDtos.ModelOption> fallback = List.of(new AiDtos.ModelOption(defaultModel, defaultModel));
        try {
            String normalizedBaseUrl = OpenAiGatewaySupport.normalizeBaseUrl(provider.baseUrl());
            URI requestUri = URI.create(normalizedBaseUrl.replaceAll("/$", "") + "/models");
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(requestUri)
                .timeout(Duration.ofSeconds(Math.max(5, provider.timeoutSeconds())))
                .header("Accept", "application/json")
                .GET();
            if (provider.apiKeyConfigured() && provider.apiKey() != null && !provider.apiKey().isBlank()) {
                builder.header("Authorization", "Bearer " + OpenAiGatewaySupport.normalizeApiKey(provider.apiKey()));
            }
            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                return new AiDtos.ModelListResponse(false, fallback, defaultModel, "当前 AI 服务暂不支持模型列表读取，已使用默认模型");
            }
            JsonNode root = objectMapper.readTree(response.body());
            List<AiDtos.ModelOption> models = new ArrayList<>();
            for (JsonNode item : root.path("data")) {
                String id = item.path("id").asText("");
                if (!id.isBlank()) {
                    models.add(new AiDtos.ModelOption(id, id));
                }
            }
            if (models.isEmpty()) {
                return new AiDtos.ModelListResponse(false, fallback, defaultModel, "当前 AI 服务未返回可用模型，已使用默认模型");
            }
            return new AiDtos.ModelListResponse(true, models, defaultModel, "");
        } catch (Exception ex) {
            log.warn(
                "AI model list fetch failed. provider={}, baseUrl={}, error={}",
                provider.provider(),
                OpenAiGatewaySupport.normalizeBaseUrl(provider.baseUrl()),
                ex.getMessage()
            );
            return new AiDtos.ModelListResponse(false, fallback, defaultModel, "当前 AI 服务暂不支持模型列表读取，已使用默认模型");
        }
    }

    private String chatRaw(AiRuntimeProvider provider, AiPurpose purpose, List<? extends Map<String, ?>> messages, String modelOverride, boolean testCall, int imageCount) {
        validateProvider(provider);
        try {
            String normalizedBaseUrl = OpenAiGatewaySupport.normalizeBaseUrl(provider.baseUrl());
            URI requestUri = OpenAiGatewaySupport.chatCompletionsUri(normalizedBaseUrl);
            String model = modelOverride == null || modelOverride.isBlank() ? provider.model() : modelOverride;
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("temperature", provider.temperature());
            body.put("messages", messages);

            log.info(
                "[AI] purpose={} provider={} baseUrl={} model={} apiKey={} finalUrl={} test={} visionImages={}",
                purpose.name(),
                provider.provider(),
                normalizedBaseUrl,
                model,
                OpenAiGatewaySupport.maskApiKey(provider.apiKey()),
                requestUri,
                testCall,
                imageCount
            );

            HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(requestUri)
                .timeout(Duration.ofSeconds(Math.max(5, provider.timeoutSeconds())))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)));
            if (provider.apiKeyConfigured() && provider.apiKey() != null && !provider.apiKey().isBlank()) {
                builder.header("Authorization", "Bearer " + OpenAiGatewaySupport.normalizeApiKey(provider.apiKey()));
            }

            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            String contentType = response.headers().firstValue("Content-Type").orElse("");
            if (response.statusCode() >= 300) {
                log.warn(
                    "AI gateway returned non-success status. purpose={}, provider={}, url={}, status={}, contentType={}, model={}, baseUrl={}, bodyPreview={}",
                    purpose.name(),
                    provider.provider(),
                    requestUri,
                    response.statusCode(),
                    contentType,
                    model,
                    normalizedBaseUrl,
                    OpenAiGatewaySupport.responsePreview(response.body())
                );
                throw new IllegalStateException("AI 服务调用失败，请检查服务地址、密钥、用途绑定和模型名称。");
            }
            if (!OpenAiGatewaySupport.isJsonContentType(contentType)) {
                log.warn(
                    "AI gateway returned non-JSON response. purpose={}, provider={}, url={}, status={}, contentType={}, model={}, baseUrl={}, bodyPreview={}",
                    purpose.name(),
                    provider.provider(),
                    requestUri,
                    response.statusCode(),
                    contentType,
                    model,
                    normalizedBaseUrl,
                    OpenAiGatewaySupport.responsePreview(response.body())
                );
                throw new IllegalStateException("AI 服务返回内容异常，请检查服务地址、密钥、模型名称或用途绑定。");
            }

            JsonNode root = objectMapper.readTree(response.body());
            return root.path("choices").path(0).path("message").path("content").asText("AI 服务未返回有效内容。");
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn(
                "AI gateway call failed. purpose={}, provider={}, model={}, baseUrl={}, error={}",
                purpose.name(),
                provider.provider(),
                provider.model(),
                OpenAiGatewaySupport.normalizeBaseUrl(provider.baseUrl()),
                ex.getMessage(),
                ex
            );
            throw new IllegalStateException("AI 服务调用异常：" + ex.getMessage(), ex);
        }
    }

    private void validateProvider(AiRuntimeProvider provider) {
        if (provider == null || !provider.enabled()) {
            throw new IllegalStateException("AI 服务暂未启用，当前仅显示结构化分析结果。");
        }
        if (provider.baseUrl() == null || provider.baseUrl().isBlank()) {
            throw new IllegalStateException("AI 服务配置错误：服务地址为空。");
        }
        if (provider.model() == null || provider.model().isBlank()) {
            throw new IllegalStateException("AI 服务配置错误：模型名称为空。");
        }
    }
}
