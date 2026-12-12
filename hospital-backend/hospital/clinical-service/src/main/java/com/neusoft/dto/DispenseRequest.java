package com.neusoft.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DispenseRequest {

    @NotNull(message = "处方ID不能为空")
    private Long prescriptionId;

    @NotNull(message = "发药人员ID不能为空")
    private Long dispensedBy;
}
