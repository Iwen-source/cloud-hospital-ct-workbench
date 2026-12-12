package com.neusoft.filter;

import com.neusoft.util.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Slf4j
@Component
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Value("${jwt.header}")
    private String header;

    @Value("${jwt.prefix}")
    private String prefix;

    @Value("#{'${gateway.excluded-paths}'.split(',')}")
    private List<String> excludedPaths;

    private static final String BLACKLIST_PREFIX = "token:blacklist:";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        if (isExcluded(path)) {
            return chain.filter(exchange);
        }

        String token = request.getHeaders().getFirst(header);

        if (token == null || !token.startsWith(prefix)) {
            return unauthorized(exchange, "未登录或Token无效");
        }

        token = token.substring(prefix.length());

        if (isTokenBlacklisted(token)) {
            return unauthorized(exchange, "Token已失效，请重新登录");
        }

        if (!jwtUtil.validateToken(token)) {
            return unauthorized(exchange, "Token已过期或无效");
        }

        Long userId = jwtUtil.getUserIdFromToken(token);
        String userType = jwtUtil.getUserTypeFromToken(token);
        String realName = jwtUtil.getRealNameFromToken(token);
        String doctorId = jwtUtil.getStringClaimFromToken(token, "doctorId");
        if ((doctorId == null || doctorId.isBlank()) && "DOCTOR".equals(userType)) {
            doctorId = userId.toString();
        }
        String departmentId = jwtUtil.getStringClaimFromToken(token, "departmentId");
        if (departmentId == null || departmentId.isBlank()) {
            departmentId = jwtUtil.getStringClaimFromToken(token, "deptId");
        }

        ServerHttpRequest.Builder requestBuilder = request.mutate()
                .header("X-User-Id", userId.toString())
                .header("X-User-Type", userType)
                .header("X-Real-Name", realName);

        if (doctorId != null && !doctorId.isBlank()) {
            requestBuilder.header("X-Doctor-Id", doctorId);
        }
        if (departmentId != null && !departmentId.isBlank()) {
            requestBuilder.header("X-Department-Id", departmentId);
        }

        ServerHttpRequest mutatedRequest = requestBuilder.build();

        return chain.filter(exchange.mutate().request(mutatedRequest).build());
    }

    private boolean isTokenBlacklisted(String token) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_PREFIX + token));
        } catch (Exception e) {
            log.warn("Redis 查询失败，跳过黑名单检查: {}", e.getMessage());
            return false;
        }
    }

    private boolean isExcluded(String path) {
        if (excludedPaths == null) {
            return false;
        }
        for (String excludedPath : excludedPaths) {
            if (excludedPath == null || excludedPath.isBlank()) {
                continue;
            }
            String normalized = excludedPath.trim();
            if (normalized.endsWith("/**") && path.startsWith(normalized.substring(0, normalized.length() - 3))) {
                return true;
            }
            if (normalized.equals(path)) {
                return true;
            }
        }
        return false;
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = String.format("{\"code\":401,\"message\":\"%s\",\"data\":null}", message);
        DataBuffer buffer = response.bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
