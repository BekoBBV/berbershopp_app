package com.barbershop.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.barbershop.config.JwtConfig;
import com.barbershop.dto.AuthUserDto;
import com.barbershop.dto.LoginResponse;
import com.barbershop.error.ApiException;
import com.barbershop.error.ErrorCode;
import com.barbershop.model.User;
import com.barbershop.repository.BarberRepository;
import com.barbershop.repository.UserRepository;
import com.barbershop.util.SlidingWindowCounter;

/**
 * Staff sign-in: checks the password and issues a token valid for app.auth.token-lifetime (12 h).
 * Guessing is slowed down twice: one visitor (IP address) gets 10 failed sign-ins per 15 minutes
 * across all usernames, and one username is blocked for 5 minutes after 5 wrong passwords. The
 * username block is short so that someone trying on purpose can't keep a barber locked out for long.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    static final int MAX_FAILED_PER_USERNAME = 5;
    private static final Duration USERNAME_WINDOW = Duration.ofMinutes(5);
    static final int MAX_FAILED_PER_VISITOR = 10;
    private static final Duration VISITOR_WINDOW = Duration.ofMinutes(15);

    private final UserRepository users;
    private final BarberRepository barbers;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Clock clock;
    private final Duration tokenLifetime;
    private final SlidingWindowCounter failedByUsername;
    private final SlidingWindowCounter failedByVisitor;
    /** Checked when the username does not exist, so a wrong username takes as long as a wrong password. */
    private final String dummyHash;

    public AuthService(UserRepository users, BarberRepository barbers, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder, Clock clock,
            @Value("${app.auth.token-lifetime}") Duration tokenLifetime) {
        this.users = users;
        this.barbers = barbers;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
        this.tokenLifetime = tokenLifetime;
        this.failedByUsername = new SlidingWindowCounter(USERNAME_WINDOW, clock);
        this.failedByVisitor = new SlidingWindowCounter(VISITOR_WINDOW, clock);
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    /** @param visitor the caller's IP address */
    public LoginResponse login(String username, String password, String visitor) {
        String key = normalize(username);
        if (failedByVisitor.count(visitor) >= MAX_FAILED_PER_VISITOR) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.TOO_MANY_ATTEMPTS,
                    "Too many failed sign-ins from this device. Please wait 15 minutes and try again.");
        }
        if (failedByUsername.count(key) >= MAX_FAILED_PER_USERNAME) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.TOO_MANY_ATTEMPTS,
                    "Too many wrong passwords for this username. Please wait 5 minutes and try again.");
        }
        User user = users.findByUsername(key).filter(this::canSignIn).orElse(null);
        boolean passwordOk = passwordEncoder.matches(password, user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !passwordOk) {
            failedByUsername.record(key);
            failedByVisitor.record(visitor);
            log.info("Failed staff login for '{}' from {}", key, visitor);
            throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_LOGIN, "Wrong username or password.");
        }

        Instant now = clock.instant();
        Instant expires = now.plus(tokenLifetime);
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .subject(user.getUsername())
                .issuedAt(now)
                .expiresAt(expires)
                .claim("role", user.getRole().name());
        if (user.getBarberId() != null) {
            claims.claim("barberId", user.getBarberId());
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        log.info("Staff login: {} ({})", user.getUsername(), user.getRole());
        return new LoginResponse(token, expires, new AuthUserDto(user.getUsername(), user.getRole(), user.getBarberId()));
    }

    /** Deactivated logins, and logins of deactivated barbers, cannot sign in. */
    private boolean canSignIn(User user) {
        if (!user.isActive()) {
            return false;
        }
        return user.getBarberId() == null || barbers.findById(user.getBarberId()).map(b -> b.isActive()).orElse(false);
    }

    /** Usernames are stored and compared in lower case. */
    public static String normalize(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    @Scheduled(fixedRate = 15 * 60 * 1000)
    public void purgeExpired() {
        failedByUsername.purgeExpired();
        failedByVisitor.purgeExpired();
    }
}
