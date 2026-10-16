package com.barbershop.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.barbershop.model.Review;
import com.barbershop.model.Role;
import com.barbershop.model.User;
import com.barbershop.repository.UserRepository;
import com.barbershop.support.IntegrationTest;

class DataSeederTest extends IntegrationTest {

    @Autowired
    DataSeeder seeder;
    @Autowired
    UserRepository users;
    @Autowired
    MongoTemplate mongo;
    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void deletedDemoDataDoesNotComeBackOnRestart() {
        List<Review> saved = reviews.findAll();
        try {
            reviews.deleteAll();
            seeder.run(null); // what happens on the next server start
            assertThat(reviews.count()).isZero();
        } finally {
            reviews.saveAll(saved);
        }
    }

    @Test
    void demoPasswordGivesEveryBarberALoginOnce() {
        DataSeeder withDemoLogins = new DataSeeder(services, barbers, reviews, users, mongo, passwordEncoder,
                "admin", "test-admin-password", "demo-password");
        try {
            // A barber who already has a login (e.g. reset by the admin) keeps it
            users.save(new User("test-nia", passwordEncoder.encode("own-password"), Role.BARBER, barber("Nia").getId()));

            withDemoLogins.run(null);
            withDemoLogins.run(null); // restarting does not create duplicates

            List<User> barberLogins = users.findAll().stream().filter(u -> u.getRole() == Role.BARBER).toList();
            assertThat(barberLogins).extracting(User::getUsername)
                    .containsExactlyInAnyOrder("jax", "melo", "sol", "test-nia", "cruz", "rook");
            User jax = users.findByUsername("jax").orElseThrow();
            assertThat(jax.getBarberId()).isEqualTo(barber("Jax").getId());
            assertThat(passwordEncoder.matches("demo-password", jax.getPasswordHash())).isTrue();
            assertThat(passwordEncoder.matches("own-password",
                    users.findByUsername("test-nia").orElseThrow().getPasswordHash())).isTrue();
        } finally {
            users.deleteAll(users.findAll().stream().filter(u -> u.getRole() == Role.BARBER).toList());
        }
    }

    @Test
    void noDemoLoginsWithoutADemoPassword() {
        seeder.run(null); // the test profile leaves app.demo.barber-password empty
        assertThat(users.findAll()).noneMatch(u -> u.getRole() == Role.BARBER);
    }
}
