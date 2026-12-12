package com.bababoyi.ctrebuild.ai;

import com.bababoyi.ctrebuild.model.ApiResponse;
import com.bababoyi.ctrebuild.settings.AiProviderDtos.AiProviderRequest;
import com.bababoyi.ctrebuild.settings.AiProviderDtos.AiProviderResponse;
import com.bababoyi.ctrebuild.settings.AiProviderDtos.AiProviderTestResponse;
import com.bababoyi.ctrebuild.settings.AiProviderSettingsService;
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
@RequestMapping("/api/ai/services")
public class AiServiceConfigController {
    private final AiProviderSettingsService aiProviderSettingsService;

    public AiServiceConfigController(AiProviderSettingsService aiProviderSettingsService) {
        this.aiProviderSettingsService = aiProviderSettingsService;
    }

    @GetMapping
    public ApiResponse<List<AiProviderResponse>> listAiServices() {
        return ApiResponse.ok(aiProviderSettingsService.list());
    }

    @PostMapping
    public ApiResponse<AiProviderResponse> createAiService(@RequestBody AiProviderRequest request) {
        return ApiResponse.ok(aiProviderSettingsService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<AiProviderResponse> updateAiService(@PathVariable String id, @RequestBody AiProviderRequest request) {
        return ApiResponse.ok(aiProviderSettingsService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteAiService(@PathVariable String id) {
        aiProviderSettingsService.delete(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/test")
    public ApiResponse<AiProviderTestResponse> testAiService(@RequestBody AiProviderRequest request) {
        return ApiResponse.ok(aiProviderSettingsService.test(request));
    }

    @PostMapping("/{id}/test")
    public ApiResponse<AiProviderTestResponse> testSavedAiService(@PathVariable String id) {
        return ApiResponse.ok(aiProviderSettingsService.test(id));
    }

    @PutMapping("/{id}/default")
    public ApiResponse<AiProviderResponse> setDefaultAiService(@PathVariable String id) {
        return ApiResponse.ok(aiProviderSettingsService.enable(id));
    }

    @PostMapping("/{id}/disable")
    public ApiResponse<AiProviderResponse> disableAiService(@PathVariable String id) {
        return ApiResponse.ok(aiProviderSettingsService.disable(id));
    }
}
