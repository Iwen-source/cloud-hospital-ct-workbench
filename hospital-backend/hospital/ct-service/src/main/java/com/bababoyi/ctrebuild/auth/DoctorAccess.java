package com.bababoyi.ctrebuild.auth;

public final class DoctorAccess {
    private DoctorAccess() {
    }

    public static void requireDoctorOrAdmin() {
        CurrentUserContext context = CurrentUserContextHolder.get();
        if (!"DOCTOR".equalsIgnoreCase(context.userType())
            && !"ADMIN".equalsIgnoreCase(context.userType())
            && !"DEV".equalsIgnoreCase(context.userType())) {
            throw new SecurityException("只有医生或管理员可以管理 CT 工作台 AI 配置。");
        }
    }
}
