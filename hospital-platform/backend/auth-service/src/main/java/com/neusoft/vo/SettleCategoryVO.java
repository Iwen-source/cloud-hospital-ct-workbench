package com.neusoft.vo;

import lombok.Data;

import java.io.Serializable;

@Data
public class SettleCategoryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;

    private String settleCode;

    private String settleName;

    private Integer sequenceNo;
}
