package com.bababoyi.ctrebuild.medical;

import com.bababoyi.ctrebuild.model.ApiResponse;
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
@RequestMapping("/api")
public class MedicalRecordController {
    private final MedicalRecordService service;

    public MedicalRecordController(MedicalRecordService service) {
        this.service = service;
    }

    @GetMapping("/medical-records/{caseId}")
    public ApiResponse<MedicalRecord> get(@PathVariable String caseId) {
        return ApiResponse.ok(service.get(caseId));
    }

    @PostMapping("/medical-records/{caseId}")
    public ApiResponse<MedicalRecord> save(@PathVariable String caseId, @RequestBody MedicalRecord record) {
        return ApiResponse.ok(service.save(caseId, record));
    }

    @PutMapping("/medical-records/{caseId}")
    public ApiResponse<MedicalRecord> update(@PathVariable String caseId, @RequestBody MedicalRecord record) {
        return ApiResponse.ok(service.save(caseId, record));
    }

    @GetMapping("/medical-record-templates")
    public ApiResponse<List<RecordTemplate>> templates() {
        return ApiResponse.ok(service.templates());
    }

    @PostMapping("/medical-record-templates")
    public ApiResponse<RecordTemplate> addTemplate(@RequestBody RecordTemplate template) {
        return ApiResponse.ok(service.addTemplate(template));
    }

    @PutMapping("/medical-record-templates/{id}")
    public ApiResponse<RecordTemplate> updateTemplate(@PathVariable long id, @RequestBody RecordTemplate template) {
        return ApiResponse.ok(service.updateTemplate(id, template));
    }

    @DeleteMapping("/medical-record-templates/{id}")
    public ApiResponse<Boolean> deleteTemplate(@PathVariable long id) {
        service.deleteTemplate(id);
        return ApiResponse.ok(true);
    }
}
