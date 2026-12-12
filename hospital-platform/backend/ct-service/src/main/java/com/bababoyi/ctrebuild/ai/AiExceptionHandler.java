package com.bababoyi.ctrebuild.ai;

import com.bababoyi.ctrebuild.model.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class AiExceptionHandler {
    @ExceptionHandler(AiProviderConfigurationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<AiProviderError> handleAiProviderConfiguration(AiProviderConfigurationException ex) {
        return new ApiResponse<>(
            false,
            new AiProviderError(ex.code(), ex.purpose().scope(), ex.getMessage()),
            ex.getMessage()
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<AiProviderError> handleIllegalArgument(IllegalArgumentException ex) {
        return new ApiResponse<>(
            false,
            new AiProviderError("BAD_REQUEST", "", ex.getMessage()),
            ex.getMessage()
        );
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public ApiResponse<AiProviderError> handleIllegalState(IllegalStateException ex) {
        String message = ex.getMessage() != null && ex.getMessage().contains("保存")
            ? "AI 服务配置保存失败，请稍后重试。"
            : "AI 服务调用失败，请检查模型、密钥或用途绑定。";
        return new ApiResponse<>(
            false,
            new AiProviderError("AI_PROVIDER_ERROR", "", message),
            message
        );
    }

    public record AiProviderError(String code, String purpose, String message) {
    }
}
