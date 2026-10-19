package com.barbershop.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.barbershop.dto.AuthUserDto;
import com.barbershop.dto.LoginRequest;
import com.barbershop.dto.LoginResponse;
import com.barbershop.security.StaffUser;
import com.barbershop.service.AuthService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Staff login", description = "Sign in and get a token for the staff API")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in", description = "Returns a token valid for 12 hours. Send it as 'Authorization: Bearer <token>'.")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return auth.login(request.username(), request.password(), http.getRemoteAddr());
    }

    @GetMapping("/me")
    @Operation(summary = "Who is signed in")
    public AuthUserDto me(@AuthenticationPrincipal Jwt jwt) {
        StaffUser user = StaffUser.from(jwt);
        return new AuthUserDto(user.username(), user.role(), user.barberId());
    }
}
