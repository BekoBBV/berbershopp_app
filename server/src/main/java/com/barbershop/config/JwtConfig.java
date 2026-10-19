package com.barbershop.config;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

/**
 * Signs and checks staff login tokens (JWT, HMAC-SHA256) with a secret from
 * app.jwt.secret in secrets.properties. Without one, a random secret is used, which
 * means everyone has to sign in again after a server restart.
 */
@Configuration
public class JwtConfig {

    public static final String ISSUER = "fade-street";
    private static final Logger log = LoggerFactory.getLogger(JwtConfig.class);

    private final SecretKey key;

    public JwtConfig(@Value("${app.jwt.secret:}") String secret,
            @Value("${app.jwt.require-secret:false}") boolean requireSecret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32 && requireSecret) {
            // Production: a random secret would silently sign everyone out on every restart
            throw new IllegalStateException("Set app.jwt.secret (APP_JWT_SECRET) to at least 32 characters");
        }
        if (bytes.length < 32) {
            if (!secret.isEmpty()) {
                log.warn("app.jwt.secret is shorter than 32 characters; using a random secret instead");
            } else {
                log.warn("app.jwt.secret is not set; using a random secret (staff must sign in again after a restart)");
            }
            bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
        }
        this.key = new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    JwtDecoder jwtDecoder(Clock clock) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        JwtTimestampValidator expiry = new JwtTimestampValidator();
        expiry.setClock(clock); // same clock as the rest of the app (tests control it)
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(expiry, new JwtIssuerValidator(ISSUER)));
        return decoder;
    }
}
