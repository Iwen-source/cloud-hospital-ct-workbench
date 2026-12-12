package com.bababoyi.ctrebuild.model;

public record AppConfigResponse(
    String dataRoot,
    String cq500Root,
    String artifactRoot,
    String pythonServiceUrl
) {
}
