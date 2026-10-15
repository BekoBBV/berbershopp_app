package com.barbershop.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Service;

import com.barbershop.config.BookingRules;
import com.barbershop.model.Barber;
import com.barbershop.model.Booking;
import com.barbershop.model.BookingStatus;
import com.barbershop.model.DayException;
import com.barbershop.model.WorkingHours;
import com.barbershop.repository.BookingRepository;

/**
 * Works out when a barber is free.
 *
 * A start time is free when:
 * 1. it falls inside the barber's working hours for that date (a date exception wins over the weekly hours),
 * 2. the whole service fits before closing,
 * 3. none of the 15-minute blocks it needs is taken by an active booking,
 * 4. it is at least 1 hour from now and at most 30 days ahead.
 */
@Service
public class AvailabilityService {

    private final BookingRepository bookings;
    private final BookingRules rules;
    private final Clock clock;

    public AvailabilityService(BookingRepository bookings, BookingRules rules, Clock clock) {
        this.bookings = bookings;
        this.rules = rules;
        this.clock = clock;
    }

    /** A working period on one date, e.g. 10:00–19:00. */
    record Window(LocalTime start, LocalTime end) {
    }

    /** Free start times for one barber on one date, in time order. */
    public List<Instant> freeStarts(Barber barber, LocalDate date, int durationMin) {
        if (!isWithinBookingWindow(date)) {
            return List.of();
        }
        int blocks = rules.blocksFor(durationMin);
        Instant earliest = clock.instant().plus(rules.minNotice());
        Set<Instant> taken = takenSlots(barber.getId(), date);

        int slotMin = (int) rules.slotLength().toMinutes();
        List<Instant> free = new ArrayList<>();
        for (Window window : workingWindows(barber, date)) {
            int openMin = window.start().toSecondOfDay() / 60;
            int closeMin = window.end().toSecondOfDay() / 60;
            // Step through the day in 15-minute steps while the whole service still fits before closing
            for (int m = openMin; m + blocks * slotMin <= closeMin; m += slotMin) {
                Instant start = toInstant(date, LocalTime.ofSecondOfDay(m * 60L));
                if (!start.isBefore(earliest) && slotsFor(start, blocks).stream().noneMatch(taken::contains)) {
                    free.add(start);
                }
            }
        }
        return free.stream().distinct().sorted().toList();
    }

    /**
     * "Any barber": every start time at which at least one of the barbers is free,
     * mapped to how many barbers are free then.
     */
    public TreeMap<Instant, Integer> freeStartsAnyBarber(List<Barber> barbers, LocalDate date, int durationMin) {
        TreeMap<Instant, Integer> result = new TreeMap<>();
        for (Barber barber : barbers) {
            for (Instant start : freeStarts(barber, date, durationMin)) {
                result.merge(start, 1, Integer::sum);
            }
        }
        return result;
    }

    /**
     * Free start times for one barber, or for any barber when {@code barber} is null,
     * mapped to how many barbers are free at each time.
     */
    public TreeMap<Instant, Integer> freeStarts(Barber barber, List<Barber> allBarbers, LocalDate date, int durationMin) {
        if (barber == null) {
            return freeStartsAnyBarber(allBarbers, date, durationMin);
        }
        TreeMap<Instant, Integer> result = new TreeMap<>();
        freeStarts(barber, date, durationMin).forEach(start -> result.put(start, 1));
        return result;
    }

    public boolean isFree(Barber barber, Instant start, int durationMin) {
        LocalDate date = start.atZone(rules.timezone()).toLocalDate();
        return freeStarts(barber, date, durationMin).contains(start);
    }

    /** The 15-minute blocks a booking starting at {@code start} occupies. */
    public List<Instant> slotsFor(Instant start, int blocks) {
        List<Instant> slots = new ArrayList<>(blocks);
        for (int i = 0; i < blocks; i++) {
            slots.add(start.plus(rules.slotLength().multipliedBy(i)));
        }
        return slots;
    }

    public boolean isWithinBookingWindow(LocalDate date) {
        LocalDate today = LocalDate.now(clock.withZone(rules.timezone()));
        return !date.isBefore(today) && !date.isAfter(today.plusDays(rules.maxDaysAhead()));
    }

    public Instant toInstant(LocalDate date, LocalTime time) {
        return ZonedDateTime.of(date, time, rules.timezone()).toInstant();
    }

    /** Working hours on a date: the date exception if there is one, otherwise the weekly hours. */
    List<Window> workingWindows(Barber barber, LocalDate date) {
        Optional<DayException> exception = barber.getExceptions().stream()
                .filter(e -> date.equals(e.date()))
                .findFirst();
        if (exception.isPresent()) {
            DayException e = exception.get();
            return e.closed() || e.start() == null || e.end() == null
                    ? List.of()
                    : List.of(new Window(e.start(), e.end()));
        }
        List<Window> windows = new ArrayList<>();
        for (WorkingHours h : barber.getWeeklyHours()) {
            if (h.day() == date.getDayOfWeek() && h.start().isBefore(h.end())) {
                windows.add(new Window(h.start(), h.end()));
            }
        }
        return windows;
    }

    private Set<Instant> takenSlots(String barberId, LocalDate date) {
        Instant dayStart = date.atStartOfDay(rules.timezone()).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(rules.timezone()).toInstant();
        Set<Instant> taken = new HashSet<>();
        for (Booking b : bookings.findByBarberIdAndStatusAndStartsAtLessThanAndEndsAtGreaterThan(
                barberId, BookingStatus.BOOKED, dayEnd, dayStart)) {
            taken.addAll(b.getSlots());
        }
        return taken;
    }
}
