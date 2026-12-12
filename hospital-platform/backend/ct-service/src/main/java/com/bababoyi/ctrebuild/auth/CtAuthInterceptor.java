package com.bababoyi.ctrebuild.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class CtAuthInterceptor implements HandlerInterceptor {
    private final CtAuthProperties properties;

    public CtAuthInterceptor(CtAuthProperties properties) {
        this.properties = properties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String authorization = request.getHeader("Authorization");
        String userId = firstPresent(request.getHeader("X-User-Id"), request.getHeader("X-CT-User-Id"));
        String userType = firstPresent(request.getHeader("X-User-Type"), request.getHeader("X-CT-User-Type"));
        String realName = firstPresent(request.getHeader("X-Real-Name"), request.getHeader("X-CT-Real-Name"));

        if (properties.isEnabled() && isBlank(userId) && isBlank(authorization)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"message\":\"未登录或Token无效\",\"data\":null}");
            return false;
        }

        CurrentUserContextHolder.set(new CurrentUserContext(
            parseLong(userId),
            parseLong(firstPresent(request.getHeader("X-Doctor-Id"), request.getHeader("X-CT-Doctor-Id"), userId)),
            parseLong(firstPresent(request.getHeader("X-Department-Id"), request.getHeader("X-CT-Department-Id"))),
            parseLong(firstPresent(request.getHeader("X-Hospital-Id"), request.getHeader("X-CT-Hospital-Id"))),
            isBlank(userType) ? "DEV" : userType,
            isBlank(realName) ? "开发模式" : realName
        ));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        CurrentUserContextHolder.clear();
    }

    private static String firstPresent(String... values) {
        for (String value : values) {
            if (!isBlank(value)) {
                return value;
            }
        }
        return null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static Long parseLong(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
