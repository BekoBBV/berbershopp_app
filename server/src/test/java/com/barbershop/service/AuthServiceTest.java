package com.barbershop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import com.barbershop.dto.RegisterRequest;
import com.barbershop.error.ApiException;
import com.barbershop.error.ErrorCode;
import com.barbershop.model.Role;
import com.barbershop.model.User;
import com.barbershop.repository.BarberRepository;
import com.barbershop.repository.UserRepository;

/** Sign-up details that the API tests can't see. */
class AuthServiceTest {

    @Test
    void aTakenEmailIsRefusedBeforeThePasswordIsHashed() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode(anyString())).thenReturn("hash");
        when(users.findByUsername("taken@example.com"))
                .thenReturn(Optional.of(new User("taken@example.com", "hash", Role.USER, null)));
        AuthService auth = new AuthService(users, mock(BarberRepository.class), encoder, mock(JwtEncoder.class),
                mock(MongoTemplate.class), Clock.systemUTC(), Duration.ofHours(12), 5);
        clearInvocations(encoder); // the constructor hashes its dummy password once

        // Hashing is the slow part: a taken email must not cost the server one
        assertThatThrownBy(() -> auth.register(
                new RegisterRequest("Alex", "0888 123 456", " Taken@Example.com", "customer-password"), "10.0.0.1"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo(ErrorCode.CONFLICT));
        verify(encoder, never()).encode(anyString());
    }
}
