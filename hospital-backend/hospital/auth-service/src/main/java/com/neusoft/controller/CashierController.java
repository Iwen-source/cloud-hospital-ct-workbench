package com.neusoft.controller;

import com.neusoft.common.Result;
import com.neusoft.dto.CashierLoginRequest;
import com.neusoft.dto.LoginResponse;
import com.neusoft.service.CashierService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth-service/cashier")
public class CashierController {

    @Autowired
    private CashierService cashierService;

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody CashierLoginRequest request) {
        return Result.success(cashierService.login(request));
    }
}
