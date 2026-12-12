package com.neusoft.controller;

import com.neusoft.mapper.DrugItemMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/clinical-service/internal")
public class InternalDrugController {

    @Autowired
    private DrugItemMapper drugItemMapper;

    @GetMapping("/drug/count")
    public Long countDrugs() {
        return drugItemMapper.selectCount(null);
    }
}
