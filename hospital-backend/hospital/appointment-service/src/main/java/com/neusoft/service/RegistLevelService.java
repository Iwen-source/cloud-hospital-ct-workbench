package com.neusoft.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.neusoft.entity.RegistLevel;
import com.neusoft.mapper.RegistLevelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class RegistLevelService {

    @Autowired
    private RegistLevelMapper registLevelMapper;

    public List<RegistLevel> listAll() {
        return registLevelMapper.selectList(null);
    }

    /**
     * 根据医生职称查询可用的挂号级别
     */
    public List<RegistLevel> listByDoctorTitle(String doctorTitle) {
        LambdaQueryWrapper<RegistLevel> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RegistLevel::getDelmark, 1);
        wrapper.orderByAsc(RegistLevel::getSequenceNo);
        List<RegistLevel> allLevels = registLevelMapper.selectList(wrapper);

        if (doctorTitle == null || doctorTitle.isBlank()) {
            return allLevels;
        }

        return allLevels.stream()
                .filter(level -> {
                    String titleStr = level.getTitle();
                    if (titleStr == null || titleStr.isBlank()) {
                        return true;
                    }
                    String[] titles = titleStr.split(",");
                    for (String t : titles) {
                        if (t.trim().equals(doctorTitle)) {
                            return true;
                        }
                    }
                    return false;
                })
                .collect(Collectors.toList());
    }
}
