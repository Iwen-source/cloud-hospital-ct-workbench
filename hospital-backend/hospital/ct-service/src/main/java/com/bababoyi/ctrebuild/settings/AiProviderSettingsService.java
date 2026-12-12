package com.bababoyi.ctrebuild.settings;

import com.bababoyi.ctrebuild.ai.AiProperties;
import com.bababoyi.ctrebuild.ai.AiConfigScope;
import com.bababoyi.ctrebuild.ai.AiProviderConfigurationException;
import com.bababoyi.ctrebuild.ai.AiPurpose;
import com.bababoyi.ctrebuild.ai.OpenAiCompatibleClient;
import com.bababoyi.ctrebuild.ai.OpenAiGatewaySupport;
import com.bababoyi.ctrebuild.settings.AiProviderDtos.AiProviderRecord;
import com.bababoyi.ctrebuild.settings.AiProviderDtos.AiProviderRequest;
import com.bababoyi.ctrebuild.settings.AiProviderDtos.AiProviderResponse;
import com.bababoyi.ctrebuild.settings.AiProviderDtos.AiProviderStore;
import com.bababoyi.ctrebuild.settings.AiProviderDtos.AiProviderTestResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

@Service
public class AiProviderSettingsService {
    private static final Logger log = LoggerFactory.getLogger(AiProviderSettingsService.class);
    private static final Pattern BEARER_PATTERN = Pattern.compile("(?i)bearer\\s+[a-z0-9._\\-]+");
    private static final Pattern SK_PATTERN = Pattern.compile("sk-[a-zA-Z0-9_\\-]{6,}");
    private static final String ENCRYPTED_PREFIX = "enc:v1:";

    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final OpenAiCompatibleClient openAiCompatibleClient;
    private final Path configPath;
    private final Path localSecretPath;
    private final Path legacyConfigPath = Path.of("config", "ai-providers.local.json");
    private List<AiProviderRecord> providers = new ArrayList<>();

    public AiProviderSettingsService(
        ObjectMapper objectMapper,
        AiProperties properties,
        OpenAiCompatibleClient openAiCompatibleClient,
        @Value("${ct.ai-provider.config-path:${CT_AI_PROVIDER_CONFIG_PATH:}}") String configuredConfigPath,
        @Value("${ct.ai-provider.secret-path:${CT_AI_PROVIDER_SECRET_PATH:}}") String configuredSecretPath
    ) {
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.openAiCompatibleClient = openAiCompatibleClient;
        this.configPath = resolvePath(configuredConfigPath, "ai-providers.local.json");
        this.localSecretPath = resolvePath(configuredSecretPath, "ai-providers.secret");
        load();
    }

    public synchronized List<AiProviderResponse> list() {
        return list(AiConfigScope.CT_WORKBENCH);
    }

    public synchronized List<AiProviderResponse> list(AiConfigScope scope) {
        return providersForScope(scope).stream().map(this::toResponse).toList();
    }

    public synchronized AiProviderResponse create(AiProviderRequest request) {
        return create(AiConfigScope.CT_WORKBENCH, request);
    }

    public synchronized AiProviderResponse create(AiConfigScope scope, AiProviderRequest request) {
        Instant now = Instant.now();
        AiProviderRecord record = new AiProviderRecord();
        record.setId(uniqueId(scope, request.name()));
        record.setCreatedAt(now);
        apply(scope, record, request, true);
        record.setUpdatedAt(now);
        if (record.isEnabled()) {
            removeOverlappingEnabledScopes(scope, record);
        }
        providers.add(record);
        save();
        return toResponse(record);
    }

    public synchronized AiProviderResponse update(String id, AiProviderRequest request) {
        return update(AiConfigScope.CT_WORKBENCH, id, request);
    }

    public synchronized AiProviderResponse update(AiConfigScope scope, String id, AiProviderRequest request) {
        AiProviderRecord record = findOrThrow(scope, id);
        apply(scope, record, request, false);
        record.setUpdatedAt(Instant.now());
        if (record.isEnabled()) {
            removeOverlappingEnabledScopes(scope, record);
        }
        save();
        return toResponse(record);
    }

    public synchronized void delete(String id) {
        delete(AiConfigScope.CT_WORKBENCH, id);
    }

    public synchronized void delete(AiConfigScope scope, String id) {
        providers.remove(findOrThrow(scope, id));
        save();
    }

    public synchronized AiProviderResponse enable(String id) {
        return enable(AiConfigScope.CT_WORKBENCH, id);
    }

    public synchronized AiProviderResponse enable(AiConfigScope scope, String id) {
        AiProviderRecord record = findOrThrow(scope, id);
        if (record.getUsageScopes() == null || record.getUsageScopes().isEmpty()) {
            record.setUsageScopes(allPurposeScopes(scope));
        }
        record.setEnabled(true);
        record.setUpdatedAt(Instant.now());
        removeOverlappingEnabledScopes(scope, record);
        save();
        return toResponse(record);
    }

    public synchronized AiProviderResponse disable(String id) {
        return disable(AiConfigScope.CT_WORKBENCH, id);
    }

    public synchronized AiProviderResponse disable(AiConfigScope scope, String id) {
        AiProviderRecord record = findOrThrow(scope, id);
        record.setEnabled(false);
        record.setUpdatedAt(Instant.now());
        save();
        return toResponse(record);
    }

    public synchronized Optional<AiRuntimeProvider> activeProvider() {
        return activeProvider(AiConfigScope.CT_WORKBENCH);
    }

    public synchronized Optional<AiRuntimeProvider> activeProvider(AiConfigScope scope) {
        return providersForScope(scope).stream()
            .filter(AiProviderRecord::isEnabled)
            .findFirst()
            .map(this::toRuntime);
    }

    public AiRuntimeProvider environmentProvider() {
        return new AiRuntimeProvider(
            "environment",
            "environment",
            properties.getProvider(),
            properties.isEnabled(),
            properties.getBaseUrl(),
            properties.getModel(),
            properties.getApiKey(),
            properties.hasApiKey(),
            properties.getTemperature(),
            properties.getTimeoutSeconds(),
            allPurposeScopes(AiConfigScope.CT_WORKBENCH)
        );
    }

    public AiRuntimeProvider resolveProvider() {
        return activeProvider(AiConfigScope.CT_WORKBENCH).orElseGet(this::environmentProvider);
    }

    public AiRuntimeProvider resolveProvider(AiPurpose purpose) {
        return resolveProvider(AiConfigScope.forPurpose(purpose), purpose);
    }

    public AiRuntimeProvider resolveProvider(AiConfigScope scope, AiPurpose purpose) {
        Optional<AiRuntimeProvider> configured = resolveSettingsProvider(scope, purpose);
        if (configured.isPresent()) {
            return configured.get();
        }
        AiRuntimeProvider environment = scope == AiConfigScope.CT_WORKBENCH ? environmentProvider() : null;
        if (environment != null && environment.enabled()) {
            return environment;
        }
        throw new AiProviderConfigurationException(
            "AI_PROVIDER_NOT_CONFIGURED",
            purpose,
            "当前用途未配置可用 AI 服务，请先在设置页配置并启用：" + purpose.label()
        );
    }

    public synchronized Map<AiPurpose, Optional<AiRuntimeProvider>> purposeProviders() {
        return purposeProviders(AiConfigScope.CT_WORKBENCH);
    }

    public synchronized Map<AiPurpose, Optional<AiRuntimeProvider>> purposeProviders(AiConfigScope scope) {
        Map<AiPurpose, Optional<AiRuntimeProvider>> result = new LinkedHashMap<>();
        for (AiPurpose purpose : scope.purposes()) {
            result.put(purpose, resolveSettingsProvider(scope, purpose));
        }
        return result;
    }

    public AiProviderTestResponse test(String id) {
        return test(AiConfigScope.CT_WORKBENCH, id);
    }

    public AiProviderTestResponse test(AiConfigScope scope, String id) {
        AiProviderRecord record;
        AiRuntimeProvider provider;
        synchronized (this) {
            record = findOrThrow(scope, id);
            provider = toRuntimeForTest(record);
        }
        AiProviderTestResponse result = testProvider(provider);
        synchronized (this) {
            record.setTestStatus(result.success() ? "SUCCESS" : "FAILED");
            record.setTestStatusCode(result.statusCode());
            record.setTestMessage(result.message());
            record.setUpdatedAt(Instant.now());
            save();
        }
        return result;
    }

    public AiProviderTestResponse test(AiProviderRequest request) {
        return test(AiConfigScope.CT_WORKBENCH, request);
    }

    public AiProviderTestResponse test(AiConfigScope scope, AiProviderRequest request) {
        AiProviderRecord record = new AiProviderRecord();
        record.setId("unsaved-provider-test");
        apply(scope, record, request, true);
        record.setEnabled(true);
        return testProvider(toRuntimeForTest(record));
    }

    public AiProviderTestResponse testProvider(AiRuntimeProvider provider) {
        if (provider.baseUrl() == null || provider.baseUrl().isBlank()) {
            return testResponse(false, "服务地址为空，请填写 AI 服务地址。", provider, null, null, null, "");
        }
        if (provider.model() == null || provider.model().isBlank()) {
            return testResponse(false, "模型名称为空，请填写要使用的模型。", provider, null, null, null, "");
        }
        long start = System.nanoTime();
        try {
            String normalizedBaseUrl = OpenAiGatewaySupport.normalizeBaseUrl(provider.baseUrl());
            URI requestUri = OpenAiGatewaySupport.chatCompletionsUri(normalizedBaseUrl);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", provider.model());
            body.put("temperature", provider.temperature());
            body.put("max_tokens", 20);
            body.put("messages", List.of(
                Map.of("role", "user", "content", "ping")
            ));

            HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(requestUri)
                .timeout(Duration.ofSeconds(Math.max(5, provider.timeoutSeconds())))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)));
            if (provider.apiKeyConfigured() && provider.apiKey() != null && !provider.apiKey().isBlank()) {
                builder.header("Authorization", "Bearer " + OpenAiGatewaySupport.normalizeApiKey(provider.apiKey()));
            }

            HttpResponse<String> response = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.min(30, Math.max(5, provider.timeoutSeconds()))))
                .build()
                .send(builder.build(), HttpResponse.BodyHandlers.ofString());
            long durationMs = elapsedMs(start);
            int status = response.statusCode();
            String contentType = response.headers().firstValue("Content-Type").orElse("");
            String detail = responseDetail(response.body());

            log.info(
                "AI provider test completed. provider={}, model={}, url={}, status={}, durationMs={}, detail={}",
                provider.provider(),
                provider.model(),
                requestUri,
                status,
                durationMs,
                sanitizeError(detail)
            );

            if (status == 401) {
                return testResponse(false, "连接测试失败：401，API Key 错误或无权限。", provider, status, durationMs, requestUri, detail);
            }
            if (status == 403) {
                return testResponse(false, "连接测试失败：403，API Key无权限、模型不可用或服务拒绝访问。", provider, status, durationMs, requestUri, detail);
            }
            if (status == 404) {
                return testResponse(false, "连接测试失败：404，Base URL 或模型名称错误。", provider, status, durationMs, requestUri, detail);
            }
            if (status == 429) {
                return testResponse(false, "连接测试失败：429，第三方 API 额度不足或请求被限流。", provider, status, durationMs, requestUri, detail);
            }
            if (status >= 400 && status < 500) {
                return testResponse(false, "连接测试失败：" + status + "，请求未被 AI 服务接受，请检查服务地址、模型名称或账号权限。", provider, status, durationMs, requestUri, detail);
            }
            if (status >= 500) {
                return testResponse(false, "连接测试失败：" + status + "，AI 服务暂时不可用，请稍后再试。", provider, status, durationMs, requestUri, detail);
            }
            if (!OpenAiGatewaySupport.isJsonContentType(contentType)) {
                return testResponse(false, "连接测试失败：服务返回非 JSON 内容，请检查接口地址是否填写正确。", provider, status, durationMs, requestUri, detail);
            }
            var root = objectMapper.readTree(response.body());
            if (!root.has("choices") || !root.path("choices").isArray() || root.path("choices").isEmpty()) {
                return testResponse(false, "连接测试失败：服务返回内容格式不符合 OpenAI Compatible 对话接口要求。", provider, status, durationMs, requestUri, detail);
            }
            return testResponse(true, "连接成功，AI 服务可用。", provider, status, durationMs, requestUri, root.path("choices").path(0).path("message").path("content").asText(""));
        } catch (IllegalArgumentException ex) {
            return testResponse(false, "连接测试失败：服务地址格式不正确，请检查后重新填写。", provider, null, elapsedMs(start), null, ex.getMessage());
        } catch (java.net.http.HttpTimeoutException ex) {
            return testResponse(false, "连接测试失败：请求超时，请检查服务地址或网络连接。", provider, null, elapsedMs(start), null, ex.getMessage());
        } catch (java.net.ConnectException ex) {
            return testResponse(false, "连接测试失败：后端无法连接第三方 API，请检查服务地址或网络连接。", provider, null, elapsedMs(start), null, ex.getMessage());
        } catch (Exception ex) {
            log.warn(
                "AI provider test failed. provider={}, model={}, baseUrl={}, error={}",
                provider.provider(),
                provider.model(),
                OpenAiGatewaySupport.normalizeBaseUrl(provider.baseUrl()),
                sanitizeError(ex.getMessage())
            );
            return testResponse(false, "连接测试失败：请检查服务地址、密钥和模型名称。", provider, null, elapsedMs(start), null, ex.getMessage());
        }
    }

    private AiProviderTestResponse testResponse(
        boolean success,
        String message,
        AiRuntimeProvider provider,
        Integer statusCode,
        Long durationMs,
        URI finalUri,
        String detail
    ) {
        return new AiProviderTestResponse(
            success,
            detail == null || detail.isBlank() ? message : message + "（" + sanitizeError(detail) + "）",
            provider.provider(),
            provider.model(),
            statusCode,
            durationMs,
            finalUri == null ? safeFinalUrl(provider.baseUrl()) : finalUri.toString(),
            sanitizeError(detail)
        );
    }

    private String safeFinalUrl(String baseUrl) {
        try {
            return OpenAiGatewaySupport.chatCompletionsUri(baseUrl).toString();
        } catch (Exception ex) {
            return "";
        }
    }

    private String responseDetail(String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        try {
            var root = objectMapper.readTree(body);
            String message = root.path("error").path("message").asText("");
            if (!message.isBlank()) {
                return message;
            }
            message = root.path("message").asText("");
            if (!message.isBlank()) {
                return message;
            }
        } catch (Exception ignored) {
            // Fall back to a compact response preview below.
        }
        return OpenAiGatewaySupport.responsePreview(body);
    }

    private long elapsedMs(long start) {
        return Duration.ofNanos(System.nanoTime() - start).toMillis();
    }

    private void apply(AiConfigScope configScope, AiProviderRecord record, AiProviderRequest request, boolean creating) {
        record.setServiceScope(configScope.name());
        record.setName(required(request.name(), "AI 服务名称"));
        record.setType(normalizeProviderType(defaultValue(request.type(), request.providerType())));
        record.setBaseUrl(trimTrailingChatCompletions(required(request.baseUrl(), "服务地址")));
        record.setModel(required(request.model(), "模型名称"));
        record.setTemperature(clamp(request.temperature() == null ? 0.2 : request.temperature(), 0, 1));
        record.setTimeoutSeconds(Math.max(5, request.timeoutSeconds() == null ? 120 : request.timeoutSeconds()));
        record.setUsageScopes(normalizeScopes(configScope, resolveRequestedScopes(configScope, request)));
        record.setEnabled(Boolean.TRUE.equals(request.enabled()));
        boolean shouldReplaceKey = creating || Boolean.TRUE.equals(request.replaceApiKey());
        if (shouldReplaceKey && request.apiKey() != null && !request.apiKey().startsWith("sk-****")) {
            record.setApiKey(protectApiKey(OpenAiGatewaySupport.normalizeApiKey(request.apiKey())));
            record.setTestStatus("NOT_TESTED");
            record.setTestStatusCode(null);
            record.setTestMessage("未测试");
        }
        if (creating && request.apiKey() == null) {
            record.setApiKey("");
        }
    }

    private AiProviderRecord findOrThrow(AiConfigScope scope, String id) {
        return providersForScope(scope).stream()
            .filter(item -> item.getId().equals(id))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("AI 服务配置不存在：" + id));
    }

    private AiProviderResponse toResponse(AiProviderRecord record) {
        String apiKey = revealApiKey(record.getApiKey());
        boolean configured = apiKey != null && !apiKey.isBlank();
        return new AiProviderResponse(
            record.getId(),
            record.getName(),
            record.getType(),
            record.getBaseUrl(),
            record.getModel(),
            configured ? mask(apiKey) : "",
            configured,
            record.isEnabled(),
            record.getTemperature(),
            record.getTimeoutSeconds(),
            normalizeScopes(scopeOf(record), record.getUsageScopes()),
            defaultValue(record.getTestStatus(), "NOT_TESTED"),
            record.getTestStatusCode(),
            defaultValue(record.getTestMessage(), "未测试"),
            record.getCreatedAt(),
            record.getUpdatedAt()
        );
    }

    private AiRuntimeProvider toRuntime(AiProviderRecord record) {
        String apiKey = revealApiKey(record.getApiKey());
        return new AiRuntimeProvider(
            record.getId(),
            "settings",
            record.getName(),
            record.isEnabled(),
            record.getBaseUrl(),
            record.getModel(),
            apiKey,
            apiKey != null && !apiKey.isBlank(),
            record.getTemperature(),
            record.getTimeoutSeconds(),
            normalizeScopes(scopeOf(record), record.getUsageScopes())
        );
    }

    private AiRuntimeProvider toRuntimeForTest(AiProviderRecord record) {
        String apiKey = revealApiKey(record.getApiKey());
        return new AiRuntimeProvider(
            record.getId(),
            "settings",
            record.getName(),
            true,
            record.getBaseUrl(),
            record.getModel(),
            apiKey,
            apiKey != null && !apiKey.isBlank(),
            record.getTemperature(),
            record.getTimeoutSeconds(),
            normalizeScopes(scopeOf(record), record.getUsageScopes())
        );
    }

    private synchronized Optional<AiRuntimeProvider> resolveSettingsProvider(AiConfigScope scope, AiPurpose purpose) {
        List<AiProviderRecord> matches = providersForScope(scope).stream()
            .filter(AiProviderRecord::isEnabled)
            .filter(record -> normalizeScopes(scope, record.getUsageScopes()).contains(purpose.scope()))
            .toList();
        if (matches.isEmpty()) {
            return Optional.empty();
        }
        if (matches.size() > 1) {
            String names = matches.stream().map(AiProviderRecord::getName).reduce((left, right) -> left + "、" + right).orElse("");
            throw new AiProviderConfigurationException(
                "AI_PROVIDER_CONFLICT",
                purpose,
                "AI 服务配置冲突：用途 " + purpose.label() + " 下存在多个启用服务（" + names + "），请在设置页仅保留一个默认服务。"
            );
        }
        return Optional.of(toRuntime(matches.get(0)));
    }

    private void removeOverlappingEnabledScopes(AiConfigScope scope, AiProviderRecord selected) {
        Set<String> selectedScopes = new LinkedHashSet<>(normalizeScopes(scope, selected.getUsageScopes()));
        if (selectedScopes.isEmpty()) {
            return;
        }
        for (AiProviderRecord provider : providersForScope(scope)) {
            if (provider == selected || provider.getId().equals(selected.getId()) || !provider.isEnabled()) {
                continue;
            }
            List<String> remainingScopes = normalizeScopes(scope, provider.getUsageScopes()).stream()
                .filter(itemScope -> !selectedScopes.contains(itemScope))
                .toList();
            if (remainingScopes.size() != normalizeScopes(scope, provider.getUsageScopes()).size()) {
                provider.setUsageScopes(remainingScopes);
                provider.setUpdatedAt(Instant.now());
            }
            if (remainingScopes.isEmpty()) {
                provider.setEnabled(false);
            }
        }
    }

    private void load() {
        try {
            Path sourcePath = existingConfigPath();
            if (sourcePath == null) {
                providers = new ArrayList<>();
                return;
            }
            AiProviderStore store = objectMapper.readValue(sourcePath.toFile(), AiProviderStore.class);
            providers = new ArrayList<>(store.providers() == null ? List.of() : store.providers());
            boolean removedPlainKeys = false;
            boolean migratedScopes = false;
            List<AiProviderRecord> migratedProviders = new ArrayList<>();
            for (AiProviderRecord provider : providers) {
                String key = provider.getApiKey();
                if (key != null && !key.isBlank() && !key.startsWith(ENCRYPTED_PREFIX)) {
                    provider.setApiKey("");
                    provider.setEnabled(false);
                    removedPlainKeys = true;
                }
                if (provider.getServiceScope() == null || provider.getServiceScope().isBlank()) {
                    migratedProviders.addAll(migrateLegacyProvider(provider));
                    migratedScopes = true;
                } else {
                    migratedProviders.add(provider);
                }
            }
            providers = migratedProviders;
            if (removedPlainKeys) {
                save();
                log.warn("Removed plaintext AI provider keys from local config. Reconfigure AI provider credentials.");
            } else if (migratedScopes) {
                save();
                log.info("Migrated AI provider config to scoped storage model at {}", configPath.toAbsolutePath());
            } else if (!sourcePath.equals(configPath)) {
                save();
                log.info("Migrated AI provider config from {} to {}", sourcePath.toAbsolutePath(), configPath.toAbsolutePath());
            }
        } catch (IOException ex) {
            providers = new ArrayList<>();
            log.warn("Failed to load AI provider config from {}: {}", configPath.toAbsolutePath(), sanitizeError(ex.getMessage()));
        }
    }

    private synchronized void save() {
        try {
            Files.createDirectories(configPath.getParent());
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(configPath.toFile(), new AiProviderStore(providers));
        } catch (IOException ex) {
            log.error("Failed to save AI provider config to {}.", configPath.toAbsolutePath(), ex);
            throw new IllegalStateException("保存 AI 服务配置失败。", ex);
        }
    }

    private Path existingConfigPath() {
        if (Files.exists(configPath)) {
            return configPath;
        }
        if (!configPath.equals(legacyConfigPath) && Files.exists(legacyConfigPath)) {
            return legacyConfigPath;
        }
        return null;
    }

    private Path resolvePath(String configuredPath, String fileName) {
        if (configuredPath != null && !configuredPath.isBlank()) {
            return Path.of(configuredPath.trim()).toAbsolutePath().normalize();
        }
        return Path.of(System.getProperty("user.home"), ".ct-rebuild", fileName).toAbsolutePath().normalize();
    }

    private String uniqueId(AiConfigScope scope, String name) {
        String slug = defaultValue(name, "provider").toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9\\u4e00-\\u9fa5]+", "-")
            .replaceAll("^-|-$", "");
        if (slug.isBlank()) {
            slug = "provider";
        }
        String candidate = slug;
        while (idExists(scope, candidate)) {
            candidate = slug + "-" + UUID.randomUUID().toString().substring(0, 6);
        }
        return candidate;
    }

    private boolean idExists(AiConfigScope scope, String candidate) {
        return providersForScope(scope).stream().anyMatch(item -> item.getId().equals(candidate));
    }

    private String mask(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) return "";
        String suffix = apiKey.length() <= 4 ? apiKey : apiKey.substring(apiKey.length() - 4);
        String prefix = apiKey.startsWith("sk-") ? "sk-" : "";
        return prefix + "****" + suffix;
    }

    private String sanitizeError(String value) {
        if (value == null || value.isBlank()) return "未知错误。";
        return SK_PATTERN.matcher(BEARER_PATTERN.matcher(value).replaceAll("Bearer ****")).replaceAll("sk-****");
    }

    private String protectApiKey(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            return "";
        }
        String secret = encryptionSecret();
        try {
            byte[] iv = new byte[12];
            new SecureRandom().nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey(secret), new GCMParameterSpec(128, iv));
            byte[] encrypted = cipher.doFinal(apiKey.getBytes(StandardCharsets.UTF_8));
            return ENCRYPTED_PREFIX + Base64.getEncoder().encodeToString(iv) + ":" + Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception ex) {
            throw new IllegalStateException("保存 AI 服务密钥失败。", ex);
        }
    }

    private String revealApiKey(String stored) {
        if (stored == null || stored.isBlank()) {
            return "";
        }
        if (!stored.startsWith(ENCRYPTED_PREFIX)) {
            return "";
        }
        String secret = encryptionSecretIfAvailable();
        if (secret == null) {
            return "";
        }
        try {
            String[] parts = stored.substring(ENCRYPTED_PREFIX.length()).split(":", 2);
            byte[] iv = Base64.getDecoder().decode(parts[0]);
            byte[] encrypted = Base64.getDecoder().decode(parts[1]);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey(secret), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            return "";
        }
    }

    private SecretKeySpec secretKey(String secret) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(hash, "AES");
    }

    private String encryptionSecret() {
        String envSecret = System.getenv("CT_AI_PROVIDER_SECRET");
        if (envSecret != null && envSecret.length() >= 16) {
            return envSecret;
        }
        try {
            Files.createDirectories(localSecretPath.getParent());
            if (Files.exists(localSecretPath)) {
                String existing = Files.readString(localSecretPath, StandardCharsets.UTF_8).trim();
                if (existing.length() >= 16) {
                    return existing;
                }
            }
            byte[] random = new byte[32];
            ThreadLocalRandom.current().nextBytes(random);
            String generated = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
            Files.writeString(localSecretPath, generated, StandardCharsets.UTF_8);
            return generated;
        } catch (IOException ex) {
            throw new IllegalStateException("保存 AI 服务密钥失败，请检查后端配置目录权限。", ex);
        }
    }

    private String encryptionSecretIfAvailable() {
        String envSecret = System.getenv("CT_AI_PROVIDER_SECRET");
        if (envSecret != null && envSecret.length() >= 16) {
            return envSecret;
        }
        try {
            if (Files.exists(localSecretPath)) {
                String existing = Files.readString(localSecretPath, StandardCharsets.UTF_8).trim();
                if (existing.length() >= 16) {
                    return existing;
                }
            }
            return null;
        } catch (IOException ex) {
            return null;
        }
    }

    private String trimTrailingChatCompletions(String value) {
        return OpenAiGatewaySupport.normalizeBaseUrl(value);
    }

    private List<String> allPurposeScopes(AiConfigScope scope) {
        return scope.purposes().stream().map(AiPurpose::scope).toList();
    }

    private List<String> normalizeScopes(AiConfigScope configScope, List<String> scopes) {
        if (scopes == null || scopes.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String scope : scopes) {
            AiPurpose purpose = mapRequestedPurpose(configScope, scope);
            if (configScope.supports(purpose)) {
                result.add(purpose.scope());
            }
        }
        return List.copyOf(result);
    }

    private String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "不能为空。");
        }
        return value.trim();
    }

    private String defaultValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private String normalizeProviderType(String value) {
        String normalized = defaultValue(value, "openai-compatible")
            .toLowerCase(Locale.ROOT)
            .replace('_', '-');
        if ("openai-compatible".equals(normalized) || "openai".equals(normalized) || "ollama-local".equals(normalized) || "other".equals(normalized)) {
            return normalized;
        }
        return "custom".equals(normalized) ? "openai-compatible" : normalized;
    }

    private List<String> resolveRequestedScopes(AiConfigScope scope, AiProviderRequest request) {
        if (request.usageScopes() != null && !request.usageScopes().isEmpty()) {
            return request.usageScopes();
        }
        List<String> scopes = new ArrayList<>();
        if (scope == AiConfigScope.CT_WORKBENCH && Boolean.TRUE.equals(request.defaultForAiDiagnosis())) {
            scopes.add(AiPurpose.DIAGNOSIS.scope());
        }
        if (scope == AiConfigScope.CT_WORKBENCH && Boolean.TRUE.equals(request.defaultForMedicalRecord())) {
            scopes.add(AiPurpose.MEDICAL_RECORD.scope());
        }
        if (scope == AiConfigScope.CT_WORKBENCH && Boolean.TRUE.equals(request.defaultForReport())) {
            scopes.add(AiPurpose.REPORT.scope());
        }
        if (scope == AiConfigScope.CT_WORKBENCH && Boolean.TRUE.equals(request.defaultForChat())) {
            scopes.add(AiPurpose.CHAT.scope());
        }
        return scopes.isEmpty() ? allPurposeScopes(scope) : scopes;
    }

    private List<AiProviderRecord> providersForScope(AiConfigScope scope) {
        return providers.stream().filter(item -> scopeOf(item) == scope).toList();
    }

    private AiConfigScope scopeOf(AiProviderRecord record) {
        try {
            return record.getServiceScope() == null || record.getServiceScope().isBlank()
                ? AiConfigScope.CT_WORKBENCH
                : AiConfigScope.valueOf(record.getServiceScope());
        } catch (Exception ignored) {
            return AiConfigScope.CT_WORKBENCH;
        }
    }

    private AiPurpose mapRequestedPurpose(AiConfigScope scope, String value) {
        return AiPurpose.fromScope(value);
    }

    private List<AiProviderRecord> migrateLegacyProvider(AiProviderRecord provider) {
        List<String> rawScopes = provider.getUsageScopes() == null ? List.of() : provider.getUsageScopes();
        List<String> ctScopes = normalizeScopes(AiConfigScope.CT_WORKBENCH, rawScopes);
        List<String> hospitalScopes = normalizeScopes(AiConfigScope.HOSPITAL_ADMIN, rawScopes);
        boolean mixedHospitalLegacy = rawScopes.stream().map(String::valueOf).anyMatch(scope -> {
            try {
                AiPurpose purpose = AiPurpose.fromScope(scope);
                return purpose == AiPurpose.TRIAGE || purpose == AiPurpose.SCHEDULING || purpose == AiPurpose.PRESCRIPTION;
            } catch (Exception ignored) {
                return false;
            }
        });
        if (mixedHospitalLegacy && ctScopes.contains(AiPurpose.MEDICAL_RECORD.scope()) && !hospitalScopes.contains(AiPurpose.HOSPITAL_MEDICAL_RECORD.scope())) {
            hospitalScopes = new ArrayList<>(hospitalScopes);
            hospitalScopes.add(AiPurpose.HOSPITAL_MEDICAL_RECORD.scope());
        }

        List<AiProviderRecord> migrated = new ArrayList<>();
        if (!ctScopes.isEmpty()) {
            AiProviderRecord ctCopy = copyRecord(provider);
            ctCopy.setServiceScope(AiConfigScope.CT_WORKBENCH.name());
            ctCopy.setUsageScopes(ctScopes);
            migrated.add(ctCopy);
        }
        if (!hospitalScopes.isEmpty()) {
            AiProviderRecord hospitalCopy = copyRecord(provider);
            hospitalCopy.setServiceScope(AiConfigScope.HOSPITAL_ADMIN.name());
            if (!migrated.isEmpty()) {
                hospitalCopy.setId(provider.getId() + "-hospital");
            }
            hospitalCopy.setUsageScopes(hospitalScopes);
            migrated.add(hospitalCopy);
        }
        if (migrated.isEmpty()) {
            provider.setServiceScope(AiConfigScope.CT_WORKBENCH.name());
            provider.setUsageScopes(allPurposeScopes(AiConfigScope.CT_WORKBENCH));
            migrated.add(provider);
        }
        return migrated;
    }

    private AiProviderRecord copyRecord(AiProviderRecord source) {
        AiProviderRecord target = new AiProviderRecord();
        target.setId(source.getId());
        target.setName(source.getName());
        target.setType(source.getType());
        target.setBaseUrl(source.getBaseUrl());
        target.setModel(source.getModel());
        target.setApiKey(source.getApiKey());
        target.setEnabled(source.isEnabled());
        target.setTemperature(source.getTemperature());
        target.setTimeoutSeconds(source.getTimeoutSeconds());
        target.setUsageScopes(source.getUsageScopes());
        target.setTestStatus(source.getTestStatus());
        target.setTestStatusCode(source.getTestStatusCode());
        target.setTestMessage(source.getTestMessage());
        target.setCreatedAt(source.getCreatedAt());
        target.setUpdatedAt(source.getUpdatedAt());
        return target;
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public record AiRuntimeProvider(
        String id,
        String source,
        String provider,
        boolean enabled,
        String baseUrl,
        String model,
        String apiKey,
        boolean apiKeyConfigured,
        double temperature,
        int timeoutSeconds,
        List<String> usageScopes
    ) {
    }
}
