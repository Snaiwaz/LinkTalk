package com.yuki.common.utils;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Encoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.Date;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtUtilTest {
    private final String secret = Encoders.BASE64.encode(
            Keys.secretKeyFor(SignatureAlgorithm.HS256).getEncoded());

    @Test
    void configuredServicesCanVerifyEachOthersTokens() {
        JwtUtil issuer = new JwtUtil(secret);
        JwtUtil verifier = new JwtUtil(secret);
        String token = issuer.generate("123", 5, TimeUnit.MINUTES);
        assertThat(verifier.parse(token).getSubject()).isEqualTo("123");
    }

    @Test
    void preservesCompatibilityWithExistingHs256Tokens() {
        JwtUtil verifier = new JwtUtil(secret);
        String token = Jwts.builder().setSubject("existing-user")
                .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(verifier.getSignInKey(), SignatureAlgorithm.HS256).compact();
        assertThat(verifier.parse(token).getSubject()).isEqualTo("existing-user");
    }

    @Test
    void rejectsExpiredAndInvalidTokens() {
        JwtUtil jwt = new JwtUtil(secret);
        assertThat(jwt.parse(jwt.generate("123", -1, TimeUnit.MINUTES))).isNull();
        assertThat(jwt.parse("not-a-token")).isNull();
        assertThat(jwt.parse("")).isNull();
        assertThat(jwt.parse(null)).isNull();
        JwtUtil other = new JwtUtil(Encoders.BASE64.encode(
                Keys.secretKeyFor(SignatureAlgorithm.HS256).getEncoded()));
        assertThat(other.parse(jwt.generate("123", 5, TimeUnit.MINUTES))).isNull();
    }

    @Test
    void rejectsMissingAndWeakConfigurationWithoutExposingSecret() {
        assertThatThrownBy(() -> new JwtUtil(""))
                .isInstanceOf(IllegalArgumentException.class);
        String weakSecret = Encoders.BASE64.encode(new byte[8]);
        assertThatThrownBy(() -> new JwtUtil(weakSecret))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageNotContaining(weakSecret);
    }

    @Test
    void springInjectsExternalConfiguration() {
        new ApplicationContextRunner().withBean(JwtUtil.class)
                .withPropertyValues("security.jwt.secret=" + secret)
                .run(context -> assertThat(context.getBean(JwtUtil.class)
                        .parse(context.getBean(JwtUtil.class)
                                .generate("configured-user", 5, TimeUnit.MINUTES))
                        .getSubject()).isEqualTo("configured-user"));
    }

    @Test
    void springAcceptsEnvironmentVariableProperty() {
        new ApplicationContextRunner().withBean(JwtUtil.class)
                .withPropertyValues("JWT_SECRET=" + secret)
                .run(context -> assertThat(context.getBean(JwtUtil.class)).isNotNull());
    }
}
