package com.neusoft.vo;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;

@Data
public class ExamItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long examItemId;

    private String techCode;

    private String examName;

    private String examType;

    private String bodyPart;

    private BigDecimal price;

    private String priceType;

    private Integer deptmentId;

    private String preparation;
}
