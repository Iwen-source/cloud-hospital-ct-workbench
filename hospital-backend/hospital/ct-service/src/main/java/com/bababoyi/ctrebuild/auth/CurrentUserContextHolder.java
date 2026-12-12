package com.bababoyi.ctrebuild.auth;

public final class CurrentUserContextHolder {
    private static final ThreadLocal<CurrentUserContext> CONTEXT = new ThreadLocal<>();

    private CurrentUserContextHolder() {
    }

    public static CurrentUserContext get() {
        CurrentUserContext context = CONTEXT.get();
        return context == null ? CurrentUserContext.anonymous() : context;
    }

    public static void set(CurrentUserContext context) {
        CONTEXT.set(context);
    }

    public static void clear() {
        CONTEXT.remove();
    }
}
