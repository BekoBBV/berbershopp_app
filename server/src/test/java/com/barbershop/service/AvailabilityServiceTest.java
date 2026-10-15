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
    void oneHourSlotsWithinWorkingHours() {
        List<Instant> free = availability.freeStarts(barber("Nia"), TUESDAY); // 10:00–20:00

        assertThat(free.get(0)).isEqualTo(at(TUESDAY, "10:00"));
        assertThat(free.get(free.size() - 1)).isEqualTo(at(TUESDAY, "19:00")); // 19:00 + 1 h = closing
        assertThat(free).hasSize(10);
    }

    @Test
    void noTimesOnADayOffOrWhenTheShopIsClosed() {
        assertThat(availability.freeStarts(barber("Jax"), TUESDAY)).isEmpty(); // Jax's day off
        assertThat(availability.freeStarts(barber("Nia"), MONDAY.plusWeeks(1))).isEmpty(); // shop closed
    }

    @Test
    void slotsCountFromTheBarbersStartTime() {
        Barber nia = barber("Nia");
        nia.getExceptions().add(DayException.customHours(TUESDAY, LocalTime.of(10, 30), LocalTime.of(13, 30), "Late start"));
        barbers.save(nia);
        assertThat(availability.freeStarts(nia, TUESDAY))
                .containsExactly(at(TUESDAY, "10:30"), at(TUESDAY, "11:30"), at(TUESDAY, "12:30"));
    }

    @Test
    void dayOffExceptionClosesTheDay() {
        Barber nia = barber("Nia");
        nia.getExceptions().add(DayException.dayOff(TUESDAY, "Holiday"));
        barbers.save(nia);
        assertThat(availability.freeStarts(nia, TUESDAY)).isEmpty();
    }

    @Test
    void nothingSoonerThanOneHourFromNow() {
        clock.set(at(TUESDAY, "12:10"));
        assertThat(availability.freeStarts(barber("Nia"), TUESDAY).get(0)).isEqualTo(at(TUESDAY, "14:00"));
    }

    @Test
    void nothingMoreThanThirtyDaysAhead() {
        assertThat(availability.freeStarts(barber("Nia"), TUESDAY.plusWeeks(4))).isNotEmpty();
        assertThat(availability.freeStarts(barber("Nia"), TUESDAY.plusWeeks(5))).isEmpty();
    }

    @Test
    void bookedSlotIsNoLongerFree() {
        book("Nia", "10:00");
        List<Instant> free = availability.freeStarts(barber("Nia"), TUESDAY);
        assertThat(free).doesNotContain(at(TUESDAY, "10:00"));
        assertThat(free.get(0)).isEqualTo(at(TUESDAY, "11:00"));
    }

    @Test
    void anyBarberCountsHowManyAreFree() {
        var anyBarber = availability.freeStarts(null, barbers.findByActiveTrueOrderBySortOrderAsc(), TUESDAY);
        assertThat(anyBarber.get(at(TUESDAY, "10:00"))).isEqualTo(5); // everyone except Jax

        book("Nia", "10:00");
        assertThat(availability.freeStarts(null, barbers.findByActiveTrueOrderBySortOrderAsc(), TUESDAY)
                .get(at(TUESDAY, "10:00"))).isEqualTo(4);
    }

    private void book(String barber, String time) {
        bookingService.create(new CreateBookingRequest(service("Street Cut").getId(), barber(barber).getId(), TUESDAY,
                LocalTime.parse(time), "Test Customer", "0888123456", null, null));
    }
}
