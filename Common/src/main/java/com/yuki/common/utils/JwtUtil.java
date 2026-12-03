package com.yuki.common.utils;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import lombok.extern.slf4j.Slf4j;

import java.security.Key;
import java.util.Date;
import java.util.concurrent.TimeUnit;

import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.apache.commons.lang3.StringUtils;
/**
 * JWT工具类（优化点：完善异常日志、统一过期时间配置）
 */
@Slf4j
@Component
@Lazy
public final class JwtUtil {
    private final Key signingKey;

    public JwtUtil(@Value("${security.jwt.secret:${JWT_SECRET:}}") String secret) {
        if (StringUtils.isBlank(secret) || secret.startsWith("${")) {
            throw new IllegalArgumentException("Configure security.jwt.secret or JWT_SECRET");
        }
        try {
            this.signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("JWT secret must be Base64 encoded and decode to at least 32 bytes");
        }
    }

    /**
     * 生成JWT（支持自定义过期时间）
     */
    public String generate(String userId, long timeout, TimeUnit unit) {
        Date now = new Date();
        //设置过期时间
        Date expiration = new Date(now.getTime() + unit.toMillis(timeout));
        return Jwts.builder()
                .setSubject(userId) // 存储用户唯一标识（如手机号/用户ID）
                .setIssuedAt(now) // 签发时间
                .setExpiration(expiration) // JWT自身过期时间长一点
                .signWith(getSignInKey(), SignatureAlgorithm.HS256) // 签名算法
                .compact();
    }
    
    /**
     * 获取签名密钥（从外部配置初始化并校验）
     */
    public Key getSignInKey() {
        return signingKey;
    }
    
    /**
     * 解析JWT（区分不同异常类型，便于排查）
     */
    public Claims parse(String token) {
        if (StringUtils.isEmpty(token)) {
            log.warn("解析JWT失败：token 为空");
            return null;
        }
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(getSignInKey())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (ExpiredJwtException e) {
            log.warn("JWT 已过期");
            return null;
        } catch (JwtException e) {
            log.warn("JWT 签名无效或格式错误");
            return null;
        } catch (Exception e) {
            log.error("JWT 解析发生未知错误：", e);
            return null;
        }
    }
    
}

