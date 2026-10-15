package com.barbershop.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import com.barbershop.model.Booking;
import com.barbershop.model.BookingStatus;

public interface BookingRepository extends MongoRepository<Booking, String> {

    Optional<Booking> findByCode(String code);

    /** Bookings of one barber that overlap the time range [from, to). */
    List<Booking> findByBarberIdAndStatusAndStartsAtLessThanAndEndsAtGreaterThan(
            String barberId, BookingStatus status, Instant to, Instant from);

    /** How many bookings with this status a barber has starting in [from, to). */
    @Query(value = "{ 'barberId': ?0, 'status': ?1, 'startsAt': { $gte: ?2, $lt: ?3 } }", count = true)
    long countStartingBetween(String barberId, BookingStatus status, Instant from, Instant to);

    /** Upcoming bookings of one customer, used for the per-phone limit. */
    long countByPhoneAndStatusAndStartsAtAfter(String phone, BookingStatus status, Instant after);
}
