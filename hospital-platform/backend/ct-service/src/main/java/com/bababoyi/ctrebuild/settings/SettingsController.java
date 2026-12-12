package com.bababoyi.ctrebuild.settings;

import com.bababoyi.ctrebuild.ai.AiConfigScope;
import com.bababoyi.ctrebuild.auth.DoctorAccess;
import com.bababoyi.ctrebuild.model.ApiResponse;
import com.bababoyi.ctrebuild.settings.AiProviderDtos.AiProviderRequest;
import com.bababoyi.ctrebuild.settings.AiProviderDtos.AiProviderResponse;
import com.bababoyi.ctrebuild.settings.AiProviderDtos.AiProviderTestResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {
    private final AiProviderSettingsService aiProviderSettingsService;

    public SettingsController(AiProviderSettingsService aiProviderSettingsService) {
        this.aiProviderSettingsService = aiProviderSettingsService;
    }

    @GetMapping("/ai-providers")
    public ApiResponse<List<AiProviderResponse>> listAiProviders() {
        DoctorAccess.requireDoctorOrAdmin();
        return ApiResponse.ok(aiProviderSettingsService.list(AiConfigScope.CT_WORKBENCH));
    }

    @PostMapping("/ai-providers")
    public ApiResponse<AiProviderResponse> createAiProvider(@RequestBody AiProviderRequest request) {
        DoctorAccess.requireDoctorOrAdmin();
        return ApiResponse.ok(aiProviderSettingsService.create(AiConfigScope.CT_WORKBENCH, request));
    }

    @PutMapping("/ai-providers/{id}")
    public ApiResponse<AiProviderResponse> updateAiProvider(@PathVariable String id, @RequestBody AiProviderRequest request) {
        DoctorAccess.requireDoctorOrAdmin();
        return ApiResponse.ok(aiProviderSettingsService.update(AiConfigScope.CT_WORKBENCH, id, request));
    }

    @DeleteMapping("/ai-providers/{id}")
    public ApiResponse<Void> deleteAiProvider(@PathVariable String id) {
        DoctorAccess.requireDoctorOrAdmin();
        aiProviderSettingsService.delete(AiConfigScope.CT_WORKBENCH, id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/ai-providers/test")
    public ApiResponse<AiProviderTestResponse> testAiProviderConfig(@RequestBody AiProviderRequest request) {
        DoctorAccess.requireDoctorOrAdmin();
        return ApiResponse.ok(aiProviderSettingsService.test(AiConfigScope.CT_WORKBENCH, request));
    }

    @PostMapping("/ai-providers/{id}/test")
    public ApiResponse<AiProviderTestResponse> testAiProvider(@PathVariable String id) {
        DoctorAccess.requireDoctorOrAdmin();
        return ApiResponse.ok(aiProviderSettingsService.test(AiConfigScope.CT_WORKBENCH, id));
    }

    @PutMapping("/ai-providers/{id}/default")
    public ApiResponse<AiProviderResponse> enableAiProvider(@PathVariable String id) {
        DoctorAccess.requireDoctorOrAdmin();
        return ApiResponse.ok(aiProviderSettingsService.enable(AiConfigScope.CT_WORKBENCH, id));
    }

    @PostMapping("/ai-providers/{id}/disable")
    public ApiResponse<AiProviderResponse> disableAiProvider(@PathVariable String id) {
        DoctorAccess.requireDoctorOrAdmin();
        return ApiResponse.ok(aiProviderSettingsService.disable(AiConfigScope.CT_WORKBENCH, id));
    }
}
