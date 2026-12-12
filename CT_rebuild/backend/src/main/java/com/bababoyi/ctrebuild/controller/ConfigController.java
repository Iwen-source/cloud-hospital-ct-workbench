package com.bababoyi.ctrebuild.controller;

import com.bababoyi.ctrebuild.config.CtProperties;
import com.bababoyi.ctrebuild.model.ApiResponse;
import com.bababoyi.ctrebuild.model.AppConfigResponse;
import com.bababoyi.ctrebuild.service.Cq500CatalogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/config")
public class ConfigController {
    private final CtProperties properties;
    private final Cq500CatalogService catalogService;

    public ConfigController(CtProperties properties, Cq500CatalogService catalogService) {
        this.properties = properties;
        this.catalogService = catalogService;
    }

    @GetMapping
    public ApiResponse<AppConfigResponse> config() {
        return ApiResponse.ok(new AppConfigResponse(
            properties.isExposeLocalPaths() ? catalogService.dataRoot().toString() : "",
            properties.isExposeLocalPaths() ? catalogService.cq500Root().toString() : "",
            properties.isExposeLocalPaths() ? catalogService.artifactRoot().toString() : "",
            properties.getPythonServiceUrl()
        ));
    }
}
