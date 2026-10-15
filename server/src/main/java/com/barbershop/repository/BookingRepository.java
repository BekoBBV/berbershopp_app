package com.barbershop.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.barbershop.model.Booking;
import com.barbershop.model.BookingStatus;

public interface BookingRepository extends MongoRepository<Booking, String> {

    Optional<Booking> findByCode(String code);

    boolean existsByCode(String code);

    /** Bookings of one barber that overlap the time range [from, to). */
    List<Booking> findByBarberIdAndStatusAndStartsAtLessThanAndEndsAtGreaterThan(
            String barberId, BookingStatus status, Instant to, Instant from);

    /** Bookings whose customer data is due to be wiped. */
    List<Booking> findByAnonymizedFalseAndEndsAtBefore(Instant cutoff);
}
