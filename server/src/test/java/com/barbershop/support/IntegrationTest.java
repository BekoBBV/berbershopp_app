package com.barbershop.support;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

import com.barbershop.model.Barber;
import com.barbershop.model.ServiceItem;
import com.barbershop.repository.BarberRepository;
import com.barbershop.repository.BookingRepository;
import com.barbershop.repository.ServiceItemRepository;

/**
 * Base for tests that need the full app and the test database (barbershop_test).
 * Time is frozen at Monday 08:00 shop time in 2030, so "tomorrow" is always a Tuesday,
 * when Jax, Nia and Rook work 10:00–19:00 and Melo 11:00–20:00 (see DataSeeder).
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(IntegrationTest.TestClockConfig.class)
public abstract class IntegrationTest {

    protected static final ZoneId SHOP_ZONE = ZoneId.of("Europe/Sofia");
    protected static final LocalDate MONDAY = LocalDate.of(2030, 1, 1).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    protected static final LocalDate TUESDAY = MONDAY.plusDays(1);
    protected static final Instant NOW = at(MONDAY, "08:00");

    @TestConfiguration
    static class TestClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(NOW);
        }
    }

    @Autowired
    protected MutableClock clock;
    @Autowired
    protected BookingRepository bookings;
    @Autowired
    protected BarberRepository barbers;
    @Autowired
    protected ServiceItemRepository services;

    @BeforeEach
    void resetState() {
        clock.set(NOW);
        bookings.deleteAll();
        // Undo any day exceptions a previous test added
        barbers.findAll().forEach(b -> {
            if (!b.getExceptions().isEmpty()) {
                b.getExceptions().clear();
                barbers.save(b);
            }
        });
    }

    protected static Instant at(LocalDate date, String time) {
        return date.atTime(LocalTime.parse(time)).atZone(SHOP_ZONE).toInstant();
    }

    protected Barber barber(String name) {
        return barbers.findAll().stream().filter(b -> b.getName().equals(name)).findFirst().orElseThrow();
    }

    protected ServiceItem service(String name) {
        return services.findAll().stream().filter(s -> s.getName().equals(name)).findFirst().orElseThrow();
    }
}
