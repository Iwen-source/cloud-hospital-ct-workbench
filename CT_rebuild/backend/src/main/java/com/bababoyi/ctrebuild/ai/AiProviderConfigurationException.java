package com.bababoyi.ctrebuild.ai;

public class AiProviderConfigurationException extends RuntimeException {
    private final String code;
    private final AiPurpose purpose;

    public AiProviderConfigurationException(String code, AiPurpose purpose, String message) {
        super(message);
        this.code = code;
        this.purpose = purpose;
    }

    public String code() {
        return code;
    }

    public AiPurpose purpose() {
        return purpose;
    }
}
