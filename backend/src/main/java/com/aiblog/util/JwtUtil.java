package com.aiblog.util;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具类
 * 用于生成、解析、验证 JWT 令牌（登录鉴权核心）
 */
// 交给 Spring 管理，可被 @Autowired 注入
@Component
public class JwtUtil {
    // 从配置文件 application.yml 读取 jwt.secret 密钥
    @Value("${jwt.secret}")
    private String secret;
    // 从配置文件读取 token 过期时间（毫秒）
    @Value("${jwt.expiration}")
    private Long expiration;

    /**
     * 获取签名密钥
     * 把配置的字符串密钥转成 JJWT 需要的 SecretKey 格式
     *
     * @return
     */
    private SecretKey getSigningKey() {
        // 把密钥字符串转成 UTF-8 字节数组
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        // 生成 HMAC-SHA 加密密钥（JJWT 规范）
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(String username, Long userId) {
        return Jwts.builder().subject(username).claim("uid", userId)
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getSigningKey()).compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(getSigningKey()).build()
                .parseSignedClaims(token).getPayload();
    }
}
