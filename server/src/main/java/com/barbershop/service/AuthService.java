package com.barbershop.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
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
import com.barbershop.dto.RegisterRequest;
import com.barbershop.error.ApiException;
import com.barbershop.error.ErrorCode;
import com.barbershop.model.Booking;
import com.barbershop.model.Role;
import com.barbershop.model.User;
import com.barbershop.repository.BarberRepository;
import com.barbershop.repository.UserRepository;
import com.barbershop.util.PhoneNumbers;
import com.barbershop.util.SlidingWindowCounter;

/**
 * Sign-in for everyone (staff with a username, customers with their email) and customer sign-up.
 * A token is valid for app.auth.token-lifetime (12 h).
 * Guessing is slowed down three times:
 * - one visitor (IP address) gets 10 failed sign-ins per 15 minutes, across all usernames;
 * - 5 wrong passwords for one username block that username on that visitor's device for 5 minutes.
 *   Other devices can still sign in, so nobody can lock the admin or a barber out by typing wrong
 *   passwords for their username;
 * - 100 wrong passwords for one username in 15 minutes, from any devices, block it everywhere until
 *   they get older. That stops guessing from many addresses at once; reaching it takes at least 10
 *   addresses (each gets 10 failed sign-ins per 15 minutes).
 * One visitor can create at most app.limits.signups-per-hour accounts per hour, and gets at most
 * 10 "there's already an account with this email" answers per hour, so nobody can test email after
 * email to find out who has an account.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    static final int MAX_FAILED_PER_USERNAME_ON_DEVICE = 5;
    private static final Duration USERNAME_ON_DEVICE_WINDOW = Duration.ofMinutes(5);
    static final int MAX_FAILED_PER_USERNAME = 100;
    private static final Duration USERNAME_WINDOW = Duration.ofMinutes(15);
    static final int MAX_FAILED_PER_VISITOR = 10;
    private static final Duration VISITOR_WINDOW = Duration.ofMinutes(15);
    static final int MAX_TAKEN_EMAILS_PER_VISITOR = 10;

    private final UserRepository users;
    private final BarberRepository barbers;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final MongoTemplate mongo;
    private final Clock clock;
    private final Duration tokenLifetime;
    private final int maxSignupsPerHour;
    private final SlidingWindowCounter failedByUsernameOnDevice;
    private final SlidingWindowCounter failedByUsername;
    private final SlidingWindowCounter failedByVisitor;
    private final SlidingWindowCounter signupsByVisitor;
    private final SlidingWindowCounter takenEmailsByVisitor;
    /** Checked when the username does not exist, so a wrong username takes as long as a wrong password. */
    private final String dummyHash;

    public AuthService(UserRepository users, BarberRepository barbers, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
            MongoTemplate mongo, Clock clock,
            @Value("${app.auth.token-lifetime}") Duration tokenLifetime,
            @Value("${app.limits.signups-per-hour:5}") int maxSignupsPerHour) {
        this.users = users;
        this.barbers = barbers;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.mongo = mongo;
        this.clock = clock;
        this.tokenLifetime = tokenLifetime;
        this.maxSignupsPerHour = maxSignupsPerHour;
        this.failedByUsernameOnDevice = new SlidingWindowCounter(USERNAME_ON_DEVICE_WINDOW, clock);
        this.failedByUsername = new SlidingWindowCounter(USERNAME_WINDOW, clock);
        this.failedByVisitor = new SlidingWindowCounter(VISITOR_WINDOW, clock);
        this.signupsByVisitor = new SlidingWindowCounter(Duration.ofHours(1), clock);
        this.takenEmailsByVisitor = new SlidingWindowCounter(Duration.ofHours(1), clock);
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    /** @param visitor the caller's IP address */
    public LoginResponse login(String username, String password, String visitor) {
        String key = normalize(username);
        // A visitor's address never contains "|", so each (username, address) pair gets its own key
        String onDevice = key + "|" + visitor;
        if (failedByVisitor.count(visitor) >= MAX_FAILED_PER_VISITOR) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.TOO_MANY_ATTEMPTS,
                    "Too many failed sign-ins from this device. Please wait 15 minutes and try again.");
        }
        if (failedByUsernameOnDevice.count(onDevice) >= MAX_FAILED_PER_USERNAME_ON_DEVICE) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.TOO_MANY_ATTEMPTS,
                    "Too many wrong passwords for this account. Please wait 5 minutes and try again.");
        }
        if (failedByUsername.count(key) >= MAX_FAILED_PER_USERNAME) {
            log.warn("Sign-in for '{}' paused: {} wrong passwords in 15 minutes", key, MAX_FAILED_PER_USERNAME);
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.TOO_MANY_ATTEMPTS,
                    "Too many wrong passwords for this account. Please wait 15 minutes and try again.");
        }
        User user = users.findByUsername(key).filter(this::canSignIn).orElse(null);
        boolean passwordOk = passwordEncoder.matches(password, user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !passwordOk) {
            failedByUsernameOnDevice.record(onDevice);
            failedByUsername.record(key);
            failedByVisitor.record(visitor);
            log.info("Failed login for '{}' from {}", key, visitor);
            throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_LOGIN,
                    key.contains("@") ? "Wrong email or password." : "Wrong username or password.");
        }
        // Only this field is written, so a password reset at the same moment is never undone
        mongo.updateFirst(Query.query(Criteria.where("_id").is(user.getId())),
                new Update().set("lastLoginAt", clock.instant()).inc("loginCount", 1), User.class);
        log.info("Login: {} ({})", user.getUsername(), user.getRole());
        return issueToken(user);
    }

    /**
     * Creates a customer account and signs it in. The email is the username, so there is one
     * account per email address.
     */
    public LoginResponse register(RegisterRequest request, String visitor) {
        // Only accounts actually created count, so typing mistakes don't use up the allowance
        if (signupsByVisitor.count(visitor) >= maxSignupsPerHour) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.TOO_MANY_SUBMISSIONS,
                    "Several accounts were created from this device already. Please try again in an hour.");
        }
        // Refuses every sign-up, not only taken emails, or the refusal itself would give the answer away
        if (takenEmailsByVisitor.count(visitor) >= MAX_TAKEN_EMAILS_PER_VISITOR) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.TOO_MANY_SUBMISSIONS,
                    "Too many sign-up attempts from this device. Please try again in an hour.");
        }
        try {
            PhoneNumbers.normalize(request.phone());
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_PHONE, "Please enter a valid phone number");
        }
        String email = normalize(request.email());
        // Before the password is hashed (the slow part), so a taken email costs the server almost nothing
        if (users.findByUsername(email).isPresent()) {
            throw emailTaken(visitor);
        }
        User user = new User(email, passwordEncoder.encode(request.password()), Role.USER, null);
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPhone(request.phone().trim());
        Instant now = clock.instant();
        user.setCreatedAt(now);
        user.setLastLoginAt(now);
        user.setLoginCount(1);
        try {
            users.save(user);
        } catch (DuplicateKeyException e) {
            throw emailTaken(visitor); // registered at the same moment
        }
        signupsByVisitor.record(visitor);
        log.info("New customer account {}", email);
        return issueToken(user);
    }

    /** A customer changes their own password; other devices are signed out, this one gets a new token. */
    public LoginResponse changePassword(String userId, String currentPassword, String newPassword) {
        User user = customerWithPassword(userId, currentPassword);
        Instant now = clock.instant();
        mongo.updateFirst(Query.query(Criteria.where("_id").is(user.getId())), new Update()
                .set("passwordHash", passwordEncoder.encode(newPassword))
                .set("passwordChangedAt", now), User.class);
        log.info("Customer {} changed their password", user.getUsername());
        return issueToken(user);
    }

    /**
     * A customer deletes their own account (name, email, phone, password). Their bookings stay for the
     * shop's records but leave the account; an upcoming one still works with its code + phone.
     */
    public void deleteAccount(String userId, String password) {
        User user = customerWithPassword(userId, password);
        mongo.updateMulti(Query.query(Criteria.where("userId").is(user.getId())), new Update().unset("userId"),
                Booking.class);
        users.delete(user);
        log.info("Customer {} deleted their account", user.getUsername());
    }

    private User customerWithPassword(String userId, String password) {
        User user = users.findById(userId).filter(u -> u.getRole() == Role.USER)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "Please sign in again."));
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            // 400, not 401: a typo must not sign the customer out
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED, "Your current password is not right.");
        }
        return user;
    }

    /** Counted per visitor, so one device can't check address after address (see MAX_TAKEN_EMAILS_PER_VISITOR). */
    private ApiException emailTaken(String visitor) {
        takenEmailsByVisitor.record(visitor);
        return new ApiException(HttpStatus.CONFLICT, ErrorCode.CONFLICT,
                "There's already an account with this email. Please sign in instead.");
    }

    private LoginResponse issueToken(User user) {
        Instant now = clock.instant();
        Instant expires = now.plus(tokenLifetime);
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .subject(user.getUsername())
                .issuedAt(now)
                .expiresAt(expires)
                .claim("uid", user.getId())
                .claim("role", user.getRole().name());
        if (user.getBarberId() != null) {
            claims.claim("barberId", user.getBarberId());
        }
        if (user.getName() != null) {
            claims.claim("name", user.getName());
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new LoginResponse(token, expires,
                new AuthUserDto(user.getUsername(), user.getRole(), user.getBarberId(), user.getName()));
    }

    /** Deactivated logins, and logins of deactivated barbers, cannot sign in. */
    private boolean canSignIn(User user) {
        if (!user.isActive()) {
            return false;
        }
        return user.getBarberId() == null || barbers.findById(user.getBarberId()).map(b -> b.isActive()).orElse(false);
    }

    /** Usernames (and customer emails) are stored and compared in lower case. */
    public static String normalize(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    @Scheduled(fixedRate = 15 * 60 * 1000)
    public void purgeExpired() {
        failedByUsernameOnDevice.purgeExpired();
        failedByUsername.purgeExpired();
        failedByVisitor.purgeExpired();
        signupsByVisitor.purgeExpired();
        takenEmailsByVisitor.purgeExpired();
    }
}
