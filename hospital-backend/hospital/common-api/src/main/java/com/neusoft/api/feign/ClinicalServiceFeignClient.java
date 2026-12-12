package com.neusoft.api.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * clinical-service remote client for cross-service read-only admin statistics.
 */
@FeignClient(name = "clinical-service", path = "/clinical-service/internal")
public interface ClinicalServiceFeignClient {

    @GetMapping("/drug/count")
    Long countDrugs();
}
