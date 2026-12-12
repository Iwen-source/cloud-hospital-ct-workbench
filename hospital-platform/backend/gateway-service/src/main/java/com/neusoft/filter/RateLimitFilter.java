package com.neusoft.filter;

import com.neusoft.util.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private JwtUtil jwtUtil;

    private static final String RATE_LIMIT_KEY = "rate:limit:";
    private static final int GENERAL_MAX_REQUESTS = 60;
    private static final int GENERAL_EXPIRE_SECONDS = 5;
    private static final int AUTH_MAX_REQUESTS = 20;
    private static final int AUTH_EXPIRE_SECONDS = 5;
    private static final int CT_SLICE_MAX_REQUESTS = 240;
    private static final int CT_SLICE_EXPIRE_SECONDS = 5;
    private static final int CT_RENDER_MAX_REQUESTS = 30;
    private static final int CT_RENDER_EXPIRE_SECONDS = 5;
    private static final int CT_API_MAX_REQUESTS = 80;
    private static final int CT_API_EXPIRE_SECONDS = 5;

    private static final String LUA_SCRIPT =
            "local key = KEYS[1] " +
            "local limit = tonumber(ARGV[1]) " +
            "local expire = tonumber(ARGV[2]) " +
            "local current = tonumber(redis.call('GET', key) or '0') " +
            "if current + 1 > limit then " +
            "  return 0 " +
            "else " +
            "  redis.call('INCRBY', key, 1) " +
            "  redis.call('EXPIRE', key, expire) " +
            "  return 1 " +
            "end";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        if (path.contains("/internal/")) {
            return chain.filter(exchange);
        }

        RateLimitPolicy policy = resolvePolicy(path);
        String clientKey = getClientKey(request);
        String redisKey = RATE_LIMIT_KEY + policy.keyPrefix() + ":" + clientKey;

        try {
            DefaultRedisScript<Long> redisScript = new DefaultRedisScript<>(LUA_SCRIPT, Long.class);
            Long result = redisTemplate.execute(redisScript, Collections.singletonList(redisKey),
                    String.valueOf(policy.maxRequests()), String.valueOf(policy.expireSeconds()));

            if (result != null && result == 0) {
                log.warn("请求限流: clientKey={}, path={}, bucket={}", clientKey, path, policy.keyPrefix());
                return tooManyRequests(exchange, policy.expireSeconds());
            }
        } catch (Exception e) {
            log.warn("Redis 限流检查失败，放行请求: {}", e.getMessage());
        }

        return chain.filter(exchange);
    }

    private String getClientKey(ServerHttpRequest request) {
        String userId = request.getHeaders().getFirst("X-User-Id");
        if (userId != null) {
            return "user:" + userId;
        }

        String authHeader = request.getHeaders().getFirst("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            try {
                Long tokenUserId = jwtUtil.getUserIdFromToken(authHeader.substring(7));
                if (tokenUserId != null) {
                    return "user:" + tokenUserId;
                }
            } catch (Exception e) {
                log.debug("限流解析 token 失败，回退到 IP: {}", e.getMessage());
            }
        }

        String ip = request.getRemoteAddress() != null ?
                request.getRemoteAddress().getAddress().getHostAddress() : "unknown";
        return "ip:" + ip;
    }

    private RateLimitPolicy resolvePolicy(String path) {
        if (path.contains("/auth-service/")) {
            return new RateLimitPolicy("auth", AUTH_MAX_REQUESTS, AUTH_EXPIRE_SECONDS);
        }
        if (path.contains("/ct-python/api/volume/slice.png")) {
            return new RateLimitPolicy("ct-slice", CT_SLICE_MAX_REQUESTS, CT_SLICE_EXPIRE_SECONDS);
        }
        if (path.contains("/ct-python/api/render/")) {
            return new RateLimitPolicy("ct-render", CT_RENDER_MAX_REQUESTS, CT_RENDER_EXPIRE_SECONDS);
        }
        if (path.contains("/ct-python/") || path.contains("/ct-service/")) {
            return new RateLimitPolicy("ct-api", CT_API_MAX_REQUESTS, CT_API_EXPIRE_SECONDS);
        }
        return new RateLimitPolicy("general", GENERAL_MAX_REQUESTS, GENERAL_EXPIRE_SECONDS);
    }

    private Mono<Void> tooManyRequests(ServerWebExchange exchange, int retryAfterSeconds) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().set("Retry-After", String.valueOf(retryAfterSeconds));
        String body = "{\"code\":429,\"message\":\"请求过于频繁，请稍后再试\",\"data\":null}";
        DataBuffer buffer = response.bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private record RateLimitPolicy(String keyPrefix, int maxRequests, int expireSeconds) {
    }

    @Override
    public int getOrder() {
        return -200;
    }
}
