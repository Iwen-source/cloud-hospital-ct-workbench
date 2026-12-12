package com.bababoyi.ctrebuild.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ct")
public class CtProperties {
    private String dataRoot = "/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data";
    private String pythonServiceUrl = "http://127.0.0.1:8018";
    private String frontendDevUrl = "http://127.0.0.1:5173";
    private boolean exposeLocalPaths = false;

    public String getDataRoot() {
        return dataRoot;
    }

    public void setDataRoot(String dataRoot) {
        this.dataRoot = dataRoot;
    }

    public String getPythonServiceUrl() {
        return pythonServiceUrl;
    }

    public void setPythonServiceUrl(String pythonServiceUrl) {
        this.pythonServiceUrl = pythonServiceUrl;
    }

    public String getFrontendDevUrl() {
        return frontendDevUrl;
    }

    public void setFrontendDevUrl(String frontendDevUrl) {
        this.frontendDevUrl = frontendDevUrl;
    }

    public boolean isExposeLocalPaths() {
        return exposeLocalPaths;
    }

    public void setExposeLocalPaths(boolean exposeLocalPaths) {
        this.exposeLocalPaths = exposeLocalPaths;
    }
}
