package com.neusoft.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ExamOrderResultRequest {

    @NotNull(message = "申请ID不能为空")
    private Long examOrderId;

    @NotBlank(message = "结果不能为空")
    private String result;

    @NotNull(message = "录入人员ID不能为空")
    private Long resultEmployeeId;

    /**
     * 检查部位（详细）
     */
    private String examPosition;

    /**
     * 备注
     */
    private String remark;
}
