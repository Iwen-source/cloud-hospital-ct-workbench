package com.bababoyi.ctrebuild.model;

public record HospitalResult<T>(Integer code, String message, T data) {
    public static <T> HospitalResult<T> success(T data) {
        return new HospitalResult<>(200, "success", data);
    }

    public static <T> HospitalResult<T> success(String message, T data) {
        return new HospitalResult<>(200, message, data);
    }

    public static <T> HospitalResult<T> error(Integer code, String message) {
        return new HospitalResult<>(code, message, null);
    }
}
