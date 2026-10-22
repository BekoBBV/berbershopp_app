package com.barbershop.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.barbershop.model.Role;
import com.barbershop.model.User;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByUsername(String username);

    /** The login of a barber (each barber has at most one). */
    Optional<User> findByBarberId(String barberId);

    /** The logins of these barbers. */
    List<User> findByBarberIdIn(Collection<String> barberIds);

    boolean existsByRole(Role role);
}
