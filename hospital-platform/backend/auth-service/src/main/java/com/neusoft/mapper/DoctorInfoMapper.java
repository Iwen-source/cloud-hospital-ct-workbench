package com.neusoft.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.neusoft.entity.DoctorInfo;
import org.apache.ibatis.annotations.Mapper;

/**
 * 医生信息Mapper接口
 */
@Mapper
public interface DoctorInfoMapper extends BaseMapper<DoctorInfo> {
}
