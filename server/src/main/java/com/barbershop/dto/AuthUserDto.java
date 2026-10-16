package com.barbershop.dto;

import com.barbershop.model.Role;

/** Who is signed in; barberId is null for the admin. */
public record AuthUserDto(String username, Role role, String barberId) {
}
