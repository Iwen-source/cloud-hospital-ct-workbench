package com.bababoyi.ctrebuild.auth;

public record CurrentUserContext(
    Long currentUserId,
    Long currentDoctorId,
    Long currentDepartmentId,
    Long currentHospitalId,
    String userType,
    String realName
) {
    public static CurrentUserContext anonymous() {
        return new CurrentUserContext(null, null, null, null, "DEV", "开发模式");
    }
}
