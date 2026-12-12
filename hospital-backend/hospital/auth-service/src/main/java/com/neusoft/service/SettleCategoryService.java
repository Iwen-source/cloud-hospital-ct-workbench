package com.neusoft.service;

import com.neusoft.mapper.SettleCategoryMapper;
import com.neusoft.vo.SettleCategoryVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class SettleCategoryService {

    @Autowired
    private SettleCategoryMapper settleCategoryMapper;

    public List<SettleCategoryVO> listAll() {
        return settleCategoryMapper.selectList(null)
                .stream()
                .map(item -> {
                    SettleCategoryVO vo = new SettleCategoryVO();
                    BeanUtils.copyProperties(item, vo);
                    return vo;
                })
                .collect(Collectors.toList());
    }
}
