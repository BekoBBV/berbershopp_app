package com.barbershop.repository;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.barbershop.model.Role;
import com.barbershop.model.User;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByUsername(String username);

    /** The login of a barber (each barber has at most one). */
    Optional<User> findByBarberId(String barberId);

    boolean existsByRole(Role role);
}
