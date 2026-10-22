package com.barbershop.dto;

import java.time.Instant;

import com.barbershop.model.Role;
import com.barbershop.model.User;

/** One login as the admin sees it on the users & rights page (never the password hash). */
public record AdminUserDto(
        String id,
        String username,
        Role role,
        boolean active,
        String name,
        String email,
        String phone,
        String barberId,
        String barberName,
        Instant createdAt,
        Instant lastLoginAt,
        int loginCount) {

    public static AdminUserDto from(User u, String barberName) {
        return new AdminUserDto(u.getId(), u.getUsername(), u.getRole(), u.isActive(), u.getName(), u.getEmail(),
                u.getPhone(), u.getBarberId(), barberName, u.getCreatedAt(), u.getLastLoginAt(), u.getLoginCount());
    }
}
