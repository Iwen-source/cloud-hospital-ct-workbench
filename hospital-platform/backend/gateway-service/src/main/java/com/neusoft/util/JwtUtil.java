package com.neusoft.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    private SecretKey getSignKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public Claims getClaimsFromToken(String token) {
        return Jwts.parser()
                .verifyWith(getSignKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public Long getUserIdFromToken(String token) {
        return Long.parseLong(getClaimsFromToken(token).getSubject());
    }

    public String getUserTypeFromToken(String token) {
        return getClaimsFromToken(token).get("userType", String.class);
    }

    public String getRealNameFromToken(String token) {
        return getClaimsFromToken(token).get("realName", String.class);
    }

    public String getStringClaimFromToken(String token, String claimName) {
        Object value = getClaimsFromToken(token).get(claimName);
        return value == null ? null : String.valueOf(value);
    }

    public boolean validateToken(String token) {
        try {
            return !getClaimsFromToken(token).getExpiration().before(new java.util.Date());
        } catch (Exception e) {
            return false;
        }
    }
}
