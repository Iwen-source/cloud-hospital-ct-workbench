package com.bababoyi.ctrebuild.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ct")
public class CtProperties {
    private String dataRoot = "/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data";
    private String pythonDataRoot = "/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data";
    private String pythonServiceUrl = "http://127.0.0.1:8018";
    private String pythonPublicUrl = "http://127.0.0.1:8018";
    private String frontendDevUrl = "http://127.0.0.1:5173";
    private boolean exposeLocalPaths = false;
    private boolean niftiAutoBindEnabled = true;

    public String getDataRoot() {
        return dataRoot;
    }

    public void setDataRoot(String dataRoot) {
        this.dataRoot = dataRoot;
    }

    public String getPythonDataRoot() {
        return pythonDataRoot;
    }

    public void setPythonDataRoot(String pythonDataRoot) {
        this.pythonDataRoot = pythonDataRoot;
    }

    public String getPythonServiceUrl() {
        return pythonServiceUrl;
    }

    public void setPythonServiceUrl(String pythonServiceUrl) {
        this.pythonServiceUrl = pythonServiceUrl;
    }

    public String getPythonPublicUrl() {
        return pythonPublicUrl;
    }

    public void setPythonPublicUrl(String pythonPublicUrl) {
        this.pythonPublicUrl = pythonPublicUrl;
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

    public boolean isNiftiAutoBindEnabled() {
        return niftiAutoBindEnabled;
    }

    public void setNiftiAutoBindEnabled(boolean niftiAutoBindEnabled) {
        this.niftiAutoBindEnabled = niftiAutoBindEnabled;
    }
}
