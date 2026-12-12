package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@TableName("regist_level")
public class RegistLevel implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Integer id;

    private String registCode;

    private String registName;

    private BigDecimal registFee;

    private Integer registQuota;

    private Integer sequenceNo;

    private Integer delmark;

    /**
     * 适用职称（逗号分隔，如：主任医师,副主任医师）
     */
    private String title;
}
