package com.neusoft.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.neusoft.entity.PatientInfo;
import org.apache.ibatis.annotations.Mapper;

/**
 * 患者信息Mapper接口
 */
@Mapper
public interface PatientInfoMapper extends BaseMapper<PatientInfo> {
}
