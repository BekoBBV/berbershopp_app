package com.barbershop.repository;

import java.time.Instant;
import java.util.Collection;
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

    /** Active bookings of the given barbers that overlap [from, to): one query for a whole availability page. */
    @Query("{ 'barberId': { $in: ?0 }, 'status': 'BOOKED', 'startsAt': { $lt: ?2 }, 'endsAt': { $gt: ?1 } }")
    List<Booking> findActiveOverlapping(Collection<String> barberIds, Instant from, Instant to);

    /** How many bookings with this status a barber has starting in [from, to). */
    @Query(value = "{ 'barberId': ?0, 'status': ?1, 'startsAt': { $gte: ?2, $lt: ?3 } }", count = true)
    long countStartingBetween(String barberId, BookingStatus status, Instant from, Instant to);

    /** Upcoming bookings of one customer, used for the per-phone limit. */
    long countByPhoneAndStatusAndStartsAtAfter(String phone, BookingStatus status, Instant after);

    /** The bookings of these barbers with this status starting after {@code after}, earliest first. */
    List<Booking> findByBarberIdInAndStatusAndStartsAtAfterOrderByStartsAtAsc(Collection<String> barberIds,
            BookingStatus status, Instant after);

    /** Bookings of a barber with this status that have not ended yet. */
    long countByBarberIdAndStatusAndEndsAtAfter(String barberId, BookingStatus status, Instant after);

    /** All bookings made from one customer account, latest appointment first. */
    List<Booking> findByUserIdOrderByStartsAtDesc(String userId);
}
