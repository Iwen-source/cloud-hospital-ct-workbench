package com.neusoft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;

@Data
@TableName("exam_item")
public class ExamItem implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    @TableId(type = IdType.AUTO)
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
