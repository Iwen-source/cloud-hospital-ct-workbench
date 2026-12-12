package com.bababoyi.ctrebuild.settings;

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
        return ApiResponse.ok(aiProviderSettingsService.list());
    }

    @PostMapping("/ai-providers")
    public ApiResponse<AiProviderResponse> createAiProvider(@RequestBody AiProviderRequest request) {
        return ApiResponse.ok(aiProviderSettingsService.create(request));
    }

    @PutMapping("/ai-providers/{id}")
    public ApiResponse<AiProviderResponse> updateAiProvider(@PathVariable String id, @RequestBody AiProviderRequest request) {
        return ApiResponse.ok(aiProviderSettingsService.update(id, request));
    }

    @DeleteMapping("/ai-providers/{id}")
    public ApiResponse<Void> deleteAiProvider(@PathVariable String id) {
        aiProviderSettingsService.delete(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/ai-providers/{id}/test")
    public ApiResponse<AiProviderTestResponse> testAiProvider(@PathVariable String id) {
        return ApiResponse.ok(aiProviderSettingsService.test(id));
    }

    @PostMapping("/ai-providers/{id}/enable")
    public ApiResponse<AiProviderResponse> enableAiProvider(@PathVariable String id) {
        return ApiResponse.ok(aiProviderSettingsService.enable(id));
    }

    @PostMapping("/ai-providers/{id}/disable")
    public ApiResponse<AiProviderResponse> disableAiProvider(@PathVariable String id) {
        return ApiResponse.ok(aiProviderSettingsService.disable(id));
    }
}
