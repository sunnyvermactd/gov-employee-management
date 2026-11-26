package com.gov.ems.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Component
@Slf4j
public class JwtUtils {

    @Value("${ems.jwt.secret}")
    private String jwtSecret;

    @Value("${ems.jwt.access-token-expiration-ms}")
    private long jwtExpirationMs;

    @Value("${ems.jwt.refresh-token-expiration-ms}")
    private long jwtRefreshExpirationMs;

    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(jwtSecret);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateAccessToken(UserPrincipal userPrincipal) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userPrincipal.getId());
        claims.put("fullName", userPrincipal.getFullName());
        claims.put("employeeCode", userPrincipal.getEmployeeCode() == null ? "" : userPrincipal.getEmployeeCode());
        claims.put("enabled", userPrincipal.isEnabled());
        claims.put("accountLocked", !userPrincipal.isAccountNonLocked());
        claims.put("email", userPrincipal.getEmail());
        claims.put("role", userPrincipal.getRoleCode());
        claims.put("officeType", userPrincipal.getOfficeType());
        claims.put("officeName", userPrincipal.getOfficeName());
        
        return Jwts.builder()
                .claims(claims)
                .subject(userPrincipal.getEmail())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtExpirationMs))
                .signWith(getSigningKey())
                .compact();
    }

    public String generateRefreshToken(UserPrincipal userPrincipal) {
        return Jwts.builder()
                .subject(userPrincipal.getEmail())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtRefreshExpirationMs))
                .signWith(getSigningKey())
                .compact();
    }

    public String getUsernameFromJwtToken(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }

    public long getIssuedAtEpochMs(String token) {
        return Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload().getIssuedAt().getTime();
    }

    public long getExpirationEpochMs(String token) {
        return Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload().getExpiration().getTime();
    }

    public Long getUserIdFromJwtToken(String token) {
        Object value = Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload().get("userId");
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    public String getFullNameFromJwtToken(String token) {
        Object value = Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload().get("fullName");
        return value != null ? value.toString() : null;
    }

    public String getEmployeeCodeFromJwtToken(String token) {
        Object value = Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload().get("employeeCode");
        return value != null ? value.toString() : null;
    }

    public boolean isEnabledFromJwtToken(String token) {
        Object value = Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload().get("enabled");
        return value == null || Boolean.parseBoolean(value.toString());
    }

    public boolean isAccountLockedFromJwtToken(String token) {
        Object value = Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload().get("accountLocked");
        return value != null && Boolean.parseBoolean(value.toString());
    }

    public String getRoleFromJwtToken(String token) {
        Object value = Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload().get("role");
        return value != null ? value.toString() : null;
    }

    public String getOfficeTypeFromJwtToken(String token) {
        Object value = Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload().get("officeType");
        return value != null ? value.toString() : null;
    }

    public String getOfficeNameFromJwtToken(String token) {
        Object value = Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload().get("officeName");
        return value != null ? value.toString() : null;
    }

    public boolean validateJwtToken(String authToken) {
        try {
            Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(authToken);
            return true;
        } catch (MalformedJwtException e) {
            log.error("Invalid JWT token: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            log.error("JWT token is expired: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            log.error("JWT token is unsupported: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            log.error("JWT claims string is empty: {}", e.getMessage());
        }
        return false;
    }

    public long getExpirationMs() {
        return jwtExpirationMs;
    }
}
