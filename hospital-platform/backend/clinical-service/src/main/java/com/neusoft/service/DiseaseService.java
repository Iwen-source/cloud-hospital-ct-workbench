package com.neusoft.service;

import com.neusoft.entity.Disease;
import com.neusoft.mapper.DiseaseMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DiseaseService {

    @Autowired
    private DiseaseMapper diseaseMapper;

    public List<Disease> listAll() {
        return diseaseMapper.selectList(null);
    }
}
