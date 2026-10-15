package com.barbershop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.barbershop.dto.BookingDto;
import com.barbershop.dto.CreateBookingRequest;
import com.barbershop.model.Booking;
import com.barbershop.model.BookingStatus;
import com.barbershop.support.IntegrationTest;

class BookingServiceTest extends IntegrationTest {

    @Autowired
    BookingService bookingService;
    @Autowired
    AvailabilityService availability;
    @Autowired
    AnonymizationJob anonymizationJob;
    @Autowired
    LookupAttemptLimiter limiter;

    // --- Creating bookings ---

    @Test
    void createsBookingWithCodeAndSnapshotOfPrice() {
        BookingDto booking = book("Skin Fade", "Jax", "10:00", "0888 123 456");

        assertThat(booking.code()).matches("FS-[A-HJKMNP-Z2-9]{6}");
        assertThat(booking.status()).isEqualTo(BookingStatus.BOOKED);
        assertThat(booking.barberName()).isEqualTo("Jax");
        assertThat(booking.price()).isEqualByComparingTo("34.00");
        assertThat(booking.durationMin()).isEqualTo(60);
        assertThat(booking.phoneMasked()).isEqualTo("+359******456");
        assertThat(bookings.findByCode(booking.code()).orElseThrow().getPhone()).isEqualTo("+359888123456");
    }

    @Test
    void sameTimeCannotBeBookedTwice() {
        book("Street Cut", "Jax", "10:00", "0888111111");
        assertStatus(() -> book("Street Cut", "Jax", "10:00", "0888222222"), HttpStatus.CONFLICT);
        assertStatus(() -> book("Street Cut", "Jax", "10:30", "0888222222"), HttpStatus.CONFLICT); // overlaps
    }

    @Test
    void databaseItselfRejectsOverlappingBookings() {
        // Bypasses all checks in BookingService: the unique slot index must still stop it
        bookings.save(rawBooking("FS-AAAAAA", at(TUESDAY, "10:00"), 4));
        assertThatThrownBy(() -> bookings.save(rawBooking("FS-BBBBBB", at(TUESDAY, "10:45"), 2)))
                .isInstanceOf(DuplicateKeyException.class);

        // A cancelled booking no longer holds its slots
        Booking first = bookings.findByCode("FS-AAAAAA").orElseThrow();
        first.setStatus(BookingStatus.CANCELLED);
        bookings.save(first);
        bookings.save(rawBooking("FS-BBBBBB", at(TUESDAY, "10:45"), 2));
    }

    @Test
    void rejectsTimesOutsideTheBookingWindow() {
        clock.set(at(TUESDAY, "09:30"));
        assertStatus(() -> book("Street Cut", "Jax", "10:00", "0888123456"), HttpStatus.BAD_REQUEST); // < 1 h ahead
        assertStatus(() -> bookingService.create(new CreateBookingRequest(service("Street Cut").getId(),
                barber("Jax").getId(), TUESDAY.plusDays(35), LocalTime.of(10, 0), "A", "0888123456", null)),
                HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsTimeOutsideWorkingHours() {
        assertStatus(() -> book("Street Cut", "Jax", "18:30", "0888123456"), HttpStatus.CONFLICT); // ends after 19:00
        assertStatus(() -> book("Street Cut", "Jax", "10:05", "0888123456"), HttpStatus.CONFLICT); // off the grid
    }

    @Test
    void rejectsInvalidPhoneNumber() {
        assertStatus(() -> book("Street Cut", "Jax", "10:00", "call me"), HttpStatus.BAD_REQUEST);
    }

    @Test
    void anyBarberGoesToTheLeastBusyFreeBarber() {
        book("Street Cut", "Jax", "12:00", "0888000001");
        book("Street Cut", "Jax", "14:00", "0888000002");
        book("Street Cut", "Nia", "12:00", "0888000003");

        BookingDto any = book("Street Cut", null, "10:00", "0888000004");
        assertThat(any.barberName()).isEqualTo("Rook"); // free at 10:00 with no bookings yet
    }

    @Test
    void anyBarberFailsWhenEveryoneIsBusy() {
        book("Street Cut", "Jax", "10:00", "0888000001");
        book("Street Cut", "Nia", "10:00", "0888000002");
        book("Street Cut", "Rook", "10:00", "0888000003");
        assertStatus(() -> book("Street Cut", null, "10:00", "0888000004"), HttpStatus.CONFLICT);
    }

    // --- Looking up and cancelling ---

    @Test
    void lookupAcceptsAnyPhoneAndCodeFormat() {
        BookingDto booking = book("Street Cut", "Jax", "10:00", "0888 123 456");
        BookingDto found = bookingService.lookup(booking.code().toLowerCase(), "+359 888 123 456", "lookup-test");
        assertThat(found.code()).isEqualTo(booking.code());
        assertThat(found.cancellable()).isTrue();
    }

    @Test
    void wrongPhoneLooksLikeUnknownCode() {
        BookingDto booking = book("Street Cut", "Jax", "10:00", "0888123456");
        assertStatus(() -> bookingService.lookup(booking.code(), "0888999999", "wrong-phone-test"), HttpStatus.NOT_FOUND);
        assertStatus(() -> bookingService.lookup("FS-ZZZZZZ", "0888123456", "wrong-phone-test"), HttpStatus.NOT_FOUND);
    }

    @Test
    void cancellingFreesTheTime() {
        BookingDto booking = book("Street Cut", "Jax", "10:00", "0888123456");
        BookingDto cancelled = bookingService.cancel(booking.code(), "0888123456", "cancel-test");

        assertThat(cancelled.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(availability.freeStarts(barber("Jax"), TUESDAY, 45)).contains(at(TUESDAY, "10:00"));
        assertStatus(() -> bookingService.cancel(booking.code(), "0888123456", "cancel-test"), HttpStatus.CONFLICT);
    }

    @Test
    void onlineCancellationClosesTwoHoursBefore() {
        BookingDto early = book("Street Cut", "Jax", "10:00", "0888123456");
        BookingDto late = book("Street Cut", "Nia", "10:00", "0888123456");

        clock.set(at(TUESDAY, "07:59"));
        assertThat(bookingService.cancel(early.code(), "0888123456", "cutoff-test").status())
                .isEqualTo(BookingStatus.CANCELLED);

        clock.set(at(TUESDAY, "08:00"));
        assertThat(bookingService.lookup(late.code(), "0888123456", "cutoff-test").cancellable()).isFalse();
        assertStatus(() -> bookingService.cancel(late.code(), "0888123456", "cutoff-test"), HttpStatus.CONFLICT);
    }

    @Test
    void tooManyWrongAttemptsAreBlockedForFifteenMinutes() {
        BookingDto booking = book("Street Cut", "Jax", "10:00", "0888123456");
        String ip = "rate-limit-test";
        for (int i = 0; i < 5; i++) {
            assertStatus(() -> bookingService.lookup(booking.code(), "0888000000", ip), HttpStatus.NOT_FOUND);
        }
        // Even the correct details are refused now
        assertStatus(() -> bookingService.lookup(booking.code(), "0888123456", ip), HttpStatus.TOO_MANY_REQUESTS);

        clock.advance(Duration.ofMinutes(16));
        assertThat(bookingService.lookup(booking.code(), "0888123456", ip).code()).isEqualTo(booking.code());
    }

    @Test
    void successfulLookupDoesNotResetTheFailureCount() {
        // An attacker mixing guesses with lookups of their own booking must still get blocked
        BookingDto own = book("Street Cut", "Jax", "10:00", "0888123456");
        String ip = "reset-bypass-test";
        for (int i = 0; i < 4; i++) {
            assertStatus(() -> bookingService.lookup("FS-ZZZZZZ", "0888123456", ip), HttpStatus.NOT_FOUND);
        }
        bookingService.lookup(own.code(), "0888123456", ip);
        assertStatus(() -> bookingService.lookup("FS-YYYYYY", "0888123456", ip), HttpStatus.NOT_FOUND);
        assertStatus(() -> bookingService.lookup(own.code(), "0888123456", ip), HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void expiredFailuresAreForgotten() {
        limiter.recordFailure("purge-test");
        assertThat(limiter.isTracking("purge-test")).isTrue();
        assertThat(limiter.isBlocked("purge-test")).isFalse();
        clock.advance(Duration.ofMinutes(16));
        limiter.purgeExpired();
        assertThat(limiter.isBlocked("purge-test")).isFalse();
        assertThat(limiter.isTracking("purge-test")).isFalse();
    }

    // --- Per-phone limit ---

    @Test
    void onePhoneCanHoldAtMostTwoUpcomingBookings() {
        book("Street Cut", "Jax", "10:00", "0888 555 555");
        BookingDto second = book("Street Cut", "Nia", "10:00", "+359888555555"); // same number, other format
        assertStatus(() -> book("Street Cut", "Rook", "12:00", "0888555555"), HttpStatus.CONFLICT);

        // Cancelling one frees a place
        bookingService.cancel(second.code(), "0888555555", "phone-limit-test");
        book("Street Cut", "Rook", "12:00", "0888555555");
    }

    @Test
    void pastBookingsDoNotCountTowardsThePhoneLimit() {
        book("Street Cut", "Jax", "10:00", "0888555555");
        book("Street Cut", "Nia", "10:00", "0888555555");

        clock.set(at(TUESDAY, "10:30")); // both appointments have started
        bookingService.create(new CreateBookingRequest(service("Street Cut").getId(), barber("Jax").getId(),
                TUESDAY, LocalTime.of(14, 0), "Test Customer", "0888555555", null));
    }

    // --- Privacy clean-up ---

    @Test
    void customerDetailsAreWiped24HoursAfterTheAppointment() {
        BookingDto booking = book("Street Cut", "Jax", "10:00", "0888123456"); // ends 10:45

        clock.set(at(TUESDAY.plusDays(1), "10:30")); // 23 h 45 min after the end
        anonymizationJob.run();
        assertThat(bookings.findByCode(booking.code()).orElseThrow().getPhone()).isNotNull();

        clock.set(at(TUESDAY.plusDays(1), "10:50")); // 24 h 5 min after the end
        anonymizationJob.run();
        Booking wiped = bookings.findByCode(booking.code()).orElseThrow();
        assertThat(wiped.isAnonymized()).isTrue();
        assertThat(wiped.getCustomerName()).isNull();
        assertThat(wiped.getPhone()).isNull();
        assertThat(wiped.getEmail()).isNull();
        // Kept for the statistics
        assertThat(wiped.getServiceName()).isEqualTo("Street Cut");
        assertThat(wiped.getPriceAtBooking()).isEqualByComparingTo("28.00");

        // And the customer can no longer look it up with their phone
        assertStatus(() -> bookingService.lookup(booking.code(), "0888123456", "anon-test"), HttpStatus.NOT_FOUND);
    }

    // --- Helpers ---

    private BookingDto book(String service, String barberName, String time, String phone) {
        String barberId = barberName == null ? null : barber(barberName).getId();
        return bookingService.create(new CreateBookingRequest(service(service).getId(), barberId, TUESDAY,
                LocalTime.parse(time), "Test Customer", phone, "test@example.com"));
    }

    private Booking rawBooking(String code, Instant start, int blocks) {
        Booking b = new Booking();
        b.setCode(code);
        b.setBarberId(barber("Jax").getId());
        b.setServiceName("Raw");
        b.setPriceAtBooking(BigDecimal.TEN);
        b.setStartsAt(start);
        b.setEndsAt(start.plus(Duration.ofMinutes(15L * blocks)));
        b.setSlots(availability.slotsFor(start, blocks));
        b.setCreatedAt(NOW);
        return b;
    }

    private static void assertStatus(Runnable action, HttpStatus expected) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(expected));
    }
}
