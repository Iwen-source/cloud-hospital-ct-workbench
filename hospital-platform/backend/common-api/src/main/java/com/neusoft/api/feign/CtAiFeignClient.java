package com.neusoft.api.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

@FeignClient(name = "ct-service", path = "/ct-service/internal/ai")
public interface CtAiFeignClient {

    @PostMapping("/status")
    Map<String, Object> status(@RequestBody Map<String, Object> request);

    @PostMapping("/triage")
    Map<String, Object> triage(@RequestBody Map<String, Object> request);

    @PostMapping("/clinical-assist")
    Map<String, Object> clinicalAssist(@RequestBody Map<String, Object> request);

    @PostMapping("/prescription-assist")
    Map<String, Object> prescriptionAssist(@RequestBody Map<String, Object> request);

    @PostMapping("/schedule-plan")
    Map<String, Object> schedulePlan(@RequestBody Map<String, Object> request);
}
