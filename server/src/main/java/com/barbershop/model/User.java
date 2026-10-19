package com.barbershop.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** A staff login. Customers never have accounts. */
@Document("users")
public class User {

    @Id
    private String id;
    @Indexed(unique = true)
    private String username;
    private String passwordHash;
    private Role role;
    /** The barber this login belongs to; null for the admin. Each barber has at most one login. */
    @Indexed(unique = true, sparse = true)
    private String barberId;
    private boolean active = true;
    /** Tokens issued before this moment are no longer accepted (set when the password changes). */
    private Instant passwordChangedAt;

    public User() {
    }

    public User(String username, String passwordHash, Role role, String barberId) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.barberId = barberId;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public String getBarberId() { return barberId; }
    public void setBarberId(String barberId) { this.barberId = barberId; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Instant getPasswordChangedAt() { return passwordChangedAt; }
    public void setPasswordChangedAt(Instant passwordChangedAt) { this.passwordChangedAt = passwordChangedAt; }
}
