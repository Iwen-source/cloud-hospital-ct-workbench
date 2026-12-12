package com.bababoyi.ctrebuild.ai;

import java.net.URI;
import java.util.Locale;

public final class OpenAiGatewaySupport {
    private static final int RESPONSE_PREVIEW_LIMIT = 500;

    private OpenAiGatewaySupport() {
    }

    public static String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null) {
            return "";
        }
        String normalized = baseUrl.trim()
            .replaceAll("/chat/completions/?$", "")
            .replaceAll("/$", "");
        if (normalized.isBlank()) {
            return normalized;
        }
        URI uri = URI.create(normalized);
        String path = uri.getPath();
        if (path == null || path.isBlank() || "/".equals(path)) {
            return normalized + "/v1";
        }
        return normalized;
    }

    public static URI chatCompletionsUri(String baseUrl) {
        return URI.create(normalizeBaseUrl(baseUrl).replaceAll("/$", "") + "/chat/completions");
    }

    public static boolean isJsonContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return false;
        }
        String lower = contentType.toLowerCase(Locale.ROOT);
        return lower.contains("application/json") || lower.endsWith("+json") || lower.contains("+json;");
    }

    public static String responsePreview(String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        String compact = body.replaceAll("\\s+", " ").trim();
        return compact.length() <= RESPONSE_PREVIEW_LIMIT ? compact : compact.substring(0, RESPONSE_PREVIEW_LIMIT);
    }

    public static String maskApiKey(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            return "未配置";
        }
        String trimmed = normalizeApiKey(apiKey);
        String suffix = trimmed.length() <= 4 ? trimmed : trimmed.substring(trimmed.length() - 4);
        String prefix = trimmed.startsWith("sk-") ? "sk-" : "";
        return prefix + "****" + suffix;
    }

    public static String normalizeApiKey(String apiKey) {
        if (apiKey == null) {
            return "";
        }
        return apiKey.trim().replaceFirst("(?i)^Bearer\\s+", "").trim();
    }
}
