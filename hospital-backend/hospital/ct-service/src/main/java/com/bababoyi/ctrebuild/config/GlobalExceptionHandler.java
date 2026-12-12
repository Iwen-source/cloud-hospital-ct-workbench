package com.bababoyi.ctrebuild.config;

import com.bababoyi.ctrebuild.model.HospitalResult;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    public HospitalResult<Void> handleResponseStatus(ResponseStatusException ex) {
        return HospitalResult.error(ex.getStatusCode().value(), ex.getReason());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public HospitalResult<Void> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
            .findFirst()
            .map(error -> error.getDefaultMessage() == null ? "参数校验失败" : error.getDefaultMessage())
            .orElse("参数校验失败");
        return HospitalResult.error(400, message);
    }

    @ExceptionHandler(DataAccessException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public HospitalResult<Void> handleDataAccess(DataAccessException ex) {
        return HospitalResult.error(503, "数据库不可用或尚未初始化，请检查 PostgreSQL 连接并执行 database/schema.sql 与 database/data.sql");
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public HospitalResult<Void> handleException(Exception ex) {
        return HospitalResult.error(500, "系统错误，请联系管理员");
    }
}
