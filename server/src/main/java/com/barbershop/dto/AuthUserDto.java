package com.barbershop.dto;

import com.barbershop.model.Role;

/** Who is signed in; barberId is set for barbers only, name for customers only. */
public record AuthUserDto(String username, Role role, String barberId, String name) {
}
