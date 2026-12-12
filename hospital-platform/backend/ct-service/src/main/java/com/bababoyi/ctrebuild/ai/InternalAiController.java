package com.bababoyi.ctrebuild.ai;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/ct-service/internal/ai")
public class InternalAiController {
    private final AiService aiService;

    public InternalAiController(AiService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/status")
    public Map<String, Object> status(@RequestBody Map<String, Object> request) {
        return aiService.purposeStatus(String.valueOf(request.get("purpose")));
    }

    @PostMapping("/triage")
    public Map<String, Object> triage(@RequestBody Map<String, Object> request) {
        return aiService.triageAssist(request);
    }

    @PostMapping("/clinical-assist")
    public Map<String, Object> clinicalAssist(@RequestBody Map<String, Object> request) {
        return aiService.clinicalAssist(request);
    }

    @PostMapping("/prescription-assist")
    public Map<String, Object> prescriptionAssist(@RequestBody Map<String, Object> request) {
        return aiService.prescriptionAssist(request);
    }

    @PostMapping("/schedule-plan")
    public Map<String, Object> schedulePlan(@RequestBody Map<String, Object> request) {
        return aiService.schedulePlan(request);
    }
}
