package com.bababoyi.ctrebuild.auth;

public final class AdminAccess {
    private AdminAccess() {
    }

    public static void requireAdmin() {
        CurrentUserContext context = CurrentUserContextHolder.get();
        if (!"ADMIN".equalsIgnoreCase(context.userType()) && !"DEV".equalsIgnoreCase(context.userType())) {
            throw new SecurityException("只有管理员可以管理 AI 服务配置。");
        }
    }
}
