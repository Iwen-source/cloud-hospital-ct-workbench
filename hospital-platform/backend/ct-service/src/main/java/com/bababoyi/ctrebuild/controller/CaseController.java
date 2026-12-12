package com.bababoyi.ctrebuild.controller;

import com.bababoyi.ctrebuild.model.ApiResponse;
import com.bababoyi.ctrebuild.model.CaseDetail;
import com.bababoyi.ctrebuild.model.CaseSummary;
import com.bababoyi.ctrebuild.model.PageResponse;
import com.bababoyi.ctrebuild.service.Cq500CatalogService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/cases")
public class CaseController {
    private final Cq500CatalogService catalogService;

    public CaseController(Cq500CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public ApiResponse<PageResponse<CaseSummary>> listCases(
        @RequestParam(defaultValue = "") String keyword,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "30") int size
    ) {
        return ApiResponse.ok(catalogService.listCases(keyword, page, size));
    }

    @GetMapping("/{caseId}")
    public ApiResponse<CaseDetail> getCase(@PathVariable String caseId) {
        return ApiResponse.ok(catalogService.getCase(caseId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "case not found: " + caseId)));
    }
}
