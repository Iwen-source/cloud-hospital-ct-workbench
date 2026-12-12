package com.neusoft.controller;

import com.neusoft.common.Result;
import com.neusoft.entity.RegistLevel;
import com.neusoft.service.RegistLevelService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/appointment-service")
public class RegistLevelController {

    @Autowired
    private RegistLevelService registLevelService;

    @GetMapping("/regist-level/list")
    public Result<List<RegistLevel>> list() {
        return Result.success(registLevelService.listAll());
    }

    @GetMapping("/regist-level/list/by-title")
    public Result<List<RegistLevel>> listByTitle(@RequestParam("doctorTitle") String doctorTitle) {
        return Result.success(registLevelService.listByDoctorTitle(doctorTitle));
    }
}
