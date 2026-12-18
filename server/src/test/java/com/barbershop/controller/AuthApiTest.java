package com.barbershop.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.barbershop.model.User;
import com.barbershop.support.ApiTest;

/** Staff sign-in, tokens and who may call which part of the API. */
class AuthApiTest extends ApiTest {

    @Test
    void adminSignsInAndSeesWhoTheyAre() throws Exception {
        login("Admin", "test-admin-password") // usernames are not case-sensitive
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.user.username").value("admin"))
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.user.barberId").doesNotExist());

        mvc.perform(get("/api/auth/me").header("Authorization", bearer("admin", "test-admin-password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void barberTokenCarriesTheirBarberId() throws Exception {
        createBarberLogin("test-nia", "Nia");
        login("test-nia", "barber-password")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("BARBER"))
                .andExpect(jsonPath("$.user.barberId").value(barber("Nia").getId()));
    }

    @Test
    void wrongPasswordAndUnknownUserGetTheSameAnswer() throws Exception {
        createBarberLogin("test-sol", "Sol");
        login("test-sol", "wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_LOGIN"));
        login("test-nobody", "whatever-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_LOGIN"));
    }

    @Test
    void deactivatedLoginCannotSignIn() throws Exception {
        createBarberLogin("test-cruz", "Cruz");
        User user = users.findByUsername("test-cruz").orElseThrow();
        user.setActive(false);
        users.save(user);
        login("test-cruz", "barber-password").andExpect(status().isUnauthorized());
    }

    @Test
    void fiveWrongPasswordsBlockTheUsernameOnThatDeviceFor5Minutes() throws Exception {
        createBarberLogin("test-rook", "Rook");
        for (int i = 0; i < 5; i++) {
            login("test-rook", "wrong-password").andExpect(status().isUnauthorized());
        }
        // Even the right password is refused on this device while blocked...
        login("test-rook", "barber-password")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"));
        clock.advance(Duration.ofMinutes(4));
        login("test-rook", "barber-password").andExpect(status().isTooManyRequests());
        // ...but only for 5 minutes
        clock.advance(Duration.ofMinutes(2));
        login("test-rook", "barber-password").andExpect(status().isOk());
    }

    @Test
    void someoneTypingWrongPasswordsCantLockTheRealPersonOut() throws Exception {
        createBarberLogin("test-melo", "Melo");
        for (int i = 0; i < 5; i++) {
            loginFrom("10.9.9.9", "test-melo", "wrong-password").andExpect(status().isUnauthorized());
        }
        loginFrom("10.9.9.9", "test-melo", "barber-password").andExpect(status().isTooManyRequests());
        // The barber, on their own device, signs in as usual
        login("test-melo", "barber-password").andExpect(status().isOk());
    }

    @Test
    void guessingFromManyDevicesBlocksTheUsernameEverywhereFor15Minutes() throws Exception {
        createBarberLogin("test-sol2", "Sol");
        // 100 wrong passwords from 25 addresses, 4 each: under every per-device limit
        for (int device = 0; device < 25; device++) {
            for (int i = 0; i < 4; i++) {
                loginFrom("10.200.0." + (device + 1), "test-sol2", "wrong-password").andExpect(status().isUnauthorized());
            }
        }
        // Now even the right password from a new device is refused...
        loginFrom("10.201.0.1", "test-sol2", "barber-password")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").value("Too many wrong passwords for this account. Please wait 15 minutes and try again."));
        // ...until the wrong tries are older than 15 minutes
        clock.advance(Duration.ofMinutes(16));
        loginFrom("10.201.0.1", "test-sol2", "barber-password").andExpect(status().isOk());
    }

    @Test
    void tenFailedSignInsFromOneDeviceBlockItFor15Minutes() throws Exception {
        createBarberLogin("test-jax", "Jax");
        // Trying one password on many usernames (never 5 on the same one)
        for (int i = 0; i < 10; i++) {
            login("test-guess-" + (i % 3), "wrong-password").andExpect(status().isUnauthorized());
        }
        login("test-jax", "barber-password")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"))
                .andExpect(jsonPath("$.detail").value("Too many failed sign-ins from this device. Please wait 15 minutes and try again."));
        // Other devices can still sign in
        loginFrom("10.9.9.8", "test-jax", "barber-password").andExpect(status().isOk());

        clock.advance(Duration.ofMinutes(16));
        login("test-jax", "barber-password").andExpect(status().isOk());
    }

    @Test
    void staffRoutesNeedAValidToken() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(get("/api/admin/stats"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void tokensExpireAfter12Hours() throws Exception {
        String token = bearer("admin", "test-admin-password");
        clock.advance(Duration.ofHours(11));
        mvc.perform(get("/api/auth/me").header("Authorization", token)).andExpect(status().isOk());
        clock.advance(Duration.ofHours(2));
        mvc.perform(get("/api/auth/me").header("Authorization", token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void barbersCannotUseAdminRoutes() throws Exception {
        createBarberLogin("test-melo", "Melo");
        String token = bearer("test-melo", "barber-password");
        mvc.perform(get("/api/admin/stats").header("Authorization", token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void publicSiteStaysOpen() throws Exception {
        mvc.perform(get("/api/services")).andExpect(status().isOk());
    }
}
