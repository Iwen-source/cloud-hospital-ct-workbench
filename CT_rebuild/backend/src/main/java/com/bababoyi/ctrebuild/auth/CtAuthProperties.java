package com.bababoyi.ctrebuild.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ct.auth")
public class CtAuthProperties {
    private boolean enabled = false;
    private boolean allowDevHeaders = true;
    private String tokenPrefix = "Bearer ";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isAllowDevHeaders() {
        return allowDevHeaders;
    }

    public void setAllowDevHeaders(boolean allowDevHeaders) {
        this.allowDevHeaders = allowDevHeaders;
    }

    public String getTokenPrefix() {
        return tokenPrefix;
    }

    public void setTokenPrefix(String tokenPrefix) {
        this.tokenPrefix = tokenPrefix;
    }
}
