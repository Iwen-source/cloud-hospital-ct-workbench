package com.neusoft.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ExamOrderStatusRequest {

    @NotNull(message = "申请ID不能为空")
    private Long examOrderId;

    @NotBlank(message = "状态不能为空")
    private String status;

    /**
     * 备注
     */
    private String remark;
}
