package com.barbershop.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.barbershop.dto.CreateBookingRequest;
import com.barbershop.model.Barber;
import com.barbershop.model.DayException;
import com.barbershop.support.IntegrationTest;

class AvailabilityServiceTest extends IntegrationTest {

    @Autowired
    AvailabilityService availability;
    @Autowired
    BookingService bookingService;

    @Test
    void freeTimesFollowWorkingHours() {
        Barber jax = barber("Jax"); // Tuesday 10:00–19:00
        List<Instant> free = availability.freeStarts(jax, TUESDAY, 45);

        assertThat(free.get(0)).isEqualTo(at(TUESDAY, "10:00"));
        assertThat(free.get(free.size() - 1)).isEqualTo(at(TUESDAY, "18:15")); // 18:15 + 45 min = closing
        assertThat(free).hasSize(34);
    }

    @Test
    void noTimesOnADayOff() {
        assertThat(availability.freeStarts(barber("Jax"), MONDAY.plusWeeks(1), 45)).isEmpty();
    }

    @Test
    void dateExceptionOverridesWeeklyHours() {
        Barber jax = barber("Jax");
        jax.getExceptions().add(DayException.customHours(TUESDAY, LocalTime.of(12, 0), LocalTime.of(14, 0), "Dentist"));
        barbers.save(jax);
        List<Instant> free = availability.freeStarts(jax, TUESDAY, 60);
        assertThat(free).containsExactly(at(TUESDAY, "12:00"), at(TUESDAY, "12:15"), at(TUESDAY, "12:30"),
                at(TUESDAY, "12:45"), at(TUESDAY, "13:00"));

        jax.getExceptions().set(0, DayException.dayOff(TUESDAY, "Holiday"));
        barbers.save(jax);
        assertThat(availability.freeStarts(jax, TUESDAY, 60)).isEmpty();
    }

    @Test
    void nothingSoonerThanOneHourFromNow() {
        clock.set(at(TUESDAY, "12:10"));
        List<Instant> free = availability.freeStarts(barber("Jax"), TUESDAY, 45);
        assertThat(free.get(0)).isEqualTo(at(TUESDAY, "13:15"));
    }

    @Test
    void nothingMoreThanThirtyDaysAhead() {
        assertThat(availability.freeStarts(barber("Jax"), TUESDAY.plusWeeks(4), 45)).isNotEmpty();
        assertThat(availability.freeStarts(barber("Jax"), TUESDAY.plusWeeks(5), 45)).isEmpty();
    }

    @Test
    void bookingBlocksOverlappingStartTimes() {
        book("Skin Fade", "Jax", "10:00"); // 60 min: 10:00–11:00
        List<Instant> free = availability.freeStarts(barber("Jax"), TUESDAY, 45);
        assertThat(free).doesNotContain(at(TUESDAY, "10:00"), at(TUESDAY, "10:30"), at(TUESDAY, "10:45"));
        assertThat(free.get(0)).isEqualTo(at(TUESDAY, "11:00"));
    }

    @Test
    void twentyFiveMinuteServiceBlocksThirtyMinutes() {
        book("Line-Up", "Jax", "10:00"); // 25 min → blocks 10:00 and 10:15
        List<Instant> free = availability.freeStarts(barber("Jax"), TUESDAY, 15);
        assertThat(free).doesNotContain(at(TUESDAY, "10:00"), at(TUESDAY, "10:15")).contains(at(TUESDAY, "10:30"));
    }

    @Test
    void anyBarberCountsHowManyAreFree() {
        var anyBarber = availability.freeStartsAnyBarber(barbers.findByActiveTrueOrderBySortOrderAsc(), TUESDAY, 45);
        assertThat(anyBarber.get(at(TUESDAY, "10:00"))).isEqualTo(3); // Jax, Nia, Rook
        assertThat(anyBarber.get(at(TUESDAY, "11:00"))).isEqualTo(4); // + Melo
    }

    private void book(String service, String barber, String time) {
        bookingService.create(new CreateBookingRequest(service(service).getId(), barber(barber).getId(), TUESDAY,
                LocalTime.parse(time), "Test Customer", "0888123456", null));
    }
}
