package com.bababoyi.ctrebuild.settings;

import java.time.Instant;
import java.util.List;

public final class AiProviderDtos {
    private AiProviderDtos() {
    }

    public record AiProviderRequest(
        String name,
        String type,
        String providerType,
        String baseUrl,
        String model,
        String apiKey,
        Boolean replaceApiKey,
        Boolean enabled,
        Double temperature,
        Integer timeoutSeconds,
        List<String> usageScopes,
        Boolean defaultForAiDiagnosis,
        Boolean defaultForMedicalRecord,
        Boolean defaultForReport,
        Boolean defaultForChat
    ) {
    }

    public record AiProviderResponse(
        String id,
        String name,
        String type,
        String baseUrl,
        String model,
        String apiKeyMasked,
        boolean apiKeyConfigured,
        boolean enabled,
        double temperature,
        int timeoutSeconds,
        List<String> usageScopes,
        String testStatus,
        Integer testStatusCode,
        String testMessage,
        Instant createdAt,
        Instant updatedAt
    ) {
    }

    public record AiProviderTestResponse(
        boolean success,
        String message,
        String provider,
        String model,
        Integer statusCode,
        Long durationMs,
        String finalUrl,
        String detail
    ) {
    }

    public record AiProviderStore(List<AiProviderRecord> providers) {
    }

    public static class AiProviderRecord {
        private String id;
        private String name;
        private String type;
        private String serviceScope;
        private String baseUrl;
        private String model;
        private String apiKey;
        private boolean enabled;
        private double temperature = 0.2;
        private int timeoutSeconds = 120;
        private List<String> usageScopes = List.of("diagnosis", "record", "report", "chat");
        private String testStatus = "NOT_TESTED";
        private Integer testStatusCode;
        private String testMessage = "未测试";
        private Instant createdAt;
        private Instant updatedAt;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public String getServiceScope() {
            return serviceScope;
        }

        public void setServiceScope(String serviceScope) {
            this.serviceScope = serviceScope;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public double getTemperature() {
            return temperature;
        }

        public void setTemperature(double temperature) {
            this.temperature = temperature;
        }

        public int getTimeoutSeconds() {
            return timeoutSeconds;
        }

        public void setTimeoutSeconds(int timeoutSeconds) {
            this.timeoutSeconds = timeoutSeconds;
        }

        public List<String> getUsageScopes() {
            return usageScopes;
        }

        public void setUsageScopes(List<String> usageScopes) {
            this.usageScopes = usageScopes;
        }

        public String getTestStatus() {
            return testStatus;
        }

        public void setTestStatus(String testStatus) {
            this.testStatus = testStatus;
        }

        public Integer getTestStatusCode() {
            return testStatusCode;
        }

        public void setTestStatusCode(Integer testStatusCode) {
            this.testStatusCode = testStatusCode;
        }

        public String getTestMessage() {
            return testMessage;
        }

        public void setTestMessage(String testMessage) {
            this.testMessage = testMessage;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(Instant createdAt) {
            this.createdAt = createdAt;
        }

        public Instant getUpdatedAt() {
            return updatedAt;
        }

        public void setUpdatedAt(Instant updatedAt) {
            this.updatedAt = updatedAt;
        }
    }
}
