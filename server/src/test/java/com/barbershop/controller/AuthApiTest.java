package com.barbershop.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.barbershop.model.Role;
import com.barbershop.model.User;
import com.barbershop.repository.UserRepository;
import com.barbershop.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

/** Staff sign-in, tokens and who may call which part of the API. */
@AutoConfigureMockMvc
class AuthApiTest extends IntegrationTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    UserRepository users;
    @Autowired
    PasswordEncoder passwordEncoder;

    @AfterEach
    void removeTestLogins() {
        users.findAll().stream().filter(u -> u.getUsername().startsWith("test-")).forEach(users::delete);
    }

    private ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)));
    }

    private String token(String username, String password) throws Exception {
        String body = login(username, password).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private void createBarberLogin(String username, String firstName) {
        users.save(new User(username, passwordEncoder.encode("barber-password"), Role.BARBER, barber(firstName).getId()));
    }

    @Test
    void adminSignsInAndSeesWhoTheyAre() throws Exception {
        login("Admin", "test-admin-password") // usernames are not case-sensitive
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.user.username").value("admin"))
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.user.barberId").doesNotExist());

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token("admin", "test-admin-password")))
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
    void fiveWrongPasswordsBlockTheUsernameFor15Minutes() throws Exception {
        createBarberLogin("test-rook", "Rook");
        for (int i = 0; i < 5; i++) {
            login("test-rook", "wrong-password").andExpect(status().isUnauthorized());
        }
        // Even the right password is refused while blocked
        login("test-rook", "barber-password")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"));

        clock.advance(Duration.ofMinutes(16));
        login("test-rook", "barber-password").andExpect(status().isOk());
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
        String token = token("admin", "test-admin-password");
        clock.advance(Duration.ofHours(11));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        clock.advance(Duration.ofHours(2));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void barbersCannotUseAdminRoutes() throws Exception {
        createBarberLogin("test-melo", "Melo");
        String token = token("test-melo", "barber-password");
        mvc.perform(get("/api/admin/stats").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void publicSiteStaysOpen() throws Exception {
        mvc.perform(get("/api/services")).andExpect(status().isOk());
    }
}
