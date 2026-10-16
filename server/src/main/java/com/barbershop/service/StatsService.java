package com.barbershop.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.barbershop.config.BookingRules;
import com.barbershop.dto.StatsDto;
import com.barbershop.dto.StatsDto.BarberStats;
import com.barbershop.dto.StatsDto.BusiestBarber;
import com.barbershop.error.ApiException;
import com.barbershop.error.ErrorCode;
import com.barbershop.model.Barber;
import com.barbershop.model.Booking;
import com.barbershop.model.BookingStatus;
import com.barbershop.repository.BarberRepository;

/** Numbers for the admin overview. A small shop has few bookings, so they are counted in memory. */
@Service
public class StatsService {

    private static final int MAX_RANGE_DAYS = 366;

    private final MongoTemplate mongo;
    private final BarberRepository barbers;
    private final BookingRules rules;
    private final Clock clock;

    public StatsService(MongoTemplate mongo, BarberRepository barbers, BookingRules rules, Clock clock) {
        this.mongo = mongo;
        this.barbers = barbers;
        this.rules = rules;
        this.clock = clock;
    }

    /** Stats for bookings starting from..to (inclusive). Default: this week, Monday to Sunday. */
    public StatsDto stats(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock.withZone(rules.timezone()));
        LocalDate start = from != null ? from : today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate end = to != null ? to : start.plusDays(6);
        if (end.isBefore(start) || start.plusDays(MAX_RANGE_DAYS).isBefore(end)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED,
                    "Pick a date range of at most " + MAX_RANGE_DAYS + " days, with 'from' before 'to'");
        }
        List<Booking> found = mongo.find(Query.query(Criteria.where("startsAt")
                .gte(start.atStartOfDay(rules.timezone()).toInstant())
                .lt(end.plusDays(1).atStartOfDay(rules.timezone()).toInstant())), Booking.class);

        Map<String, List<Booking>> byBarber = found.stream().collect(Collectors.groupingBy(Booking::getBarberId));
        List<BarberStats> perBarber = new ArrayList<>();
        // Every active barber, plus inactive ones who still had bookings in this period
        for (Barber barber : barbers.findAll().stream().sorted(Comparator.comparingInt(Barber::getSortOrder)).toList()) {
            List<Booking> own = byBarber.getOrDefault(barber.getId(), List.of());
            if (barber.isActive() || !own.isEmpty()) {
                perBarber.add(new BarberStats(barber.getId(), barber.getName(), countNotCancelled(own),
                        count(own, BookingStatus.DONE), count(own, BookingStatus.NO_SHOW), revenue(own)));
            }
        }
        BusiestBarber busiest = perBarber.stream()
                .filter(s -> s.bookings() > 0)
                .max(Comparator.comparingLong(BarberStats::bookings))
                .map(s -> new BusiestBarber(s.barberId(), s.name(), s.bookings()))
                .orElse(null);

        return new StatsDto(start, end, countNotCancelled(found), count(found, BookingStatus.DONE),
                count(found, BookingStatus.NO_SHOW), count(found, BookingStatus.CANCELLED), revenue(found),
                busiest, perBarber);
    }

    private static long count(List<Booking> list, BookingStatus status) {
        return list.stream().filter(b -> b.getStatus() == status).count();
    }

    private static long countNotCancelled(List<Booking> list) {
        return list.stream().filter(b -> b.getStatus() != BookingStatus.CANCELLED).count();
    }

    /** Revenue counts finished (DONE) appointments only, at the price when they were booked. */
    private static BigDecimal revenue(List<Booking> list) {
        return list.stream()
                .filter(b -> b.getStatus() == BookingStatus.DONE && b.getPriceAtBooking() != null)
                .map(Booking::getPriceAtBooking)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
