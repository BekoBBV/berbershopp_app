package com.barbershop.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.barbershop.model.Review;
import com.barbershop.repository.ReviewRepository;
import com.barbershop.support.IntegrationTest;

class DataSeederTest extends IntegrationTest {

    @Autowired
    DataSeeder seeder;
    @Autowired
    ReviewRepository reviews;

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
}
