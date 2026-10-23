package com.barbershop.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * Works out when a barber is free. Every appointment takes one fixed slot (60 min by default).
 *
 * A start time is free when:
 * 1. it falls inside the barber's working hours for that date (a date exception wins over the weekly hours),
 *    counting in whole slots from the barber's start time (10:00, 11:00, 12:00…),
 * 2. the whole slot ends before closing,
 * 3. the barber has no active booking in that slot,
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

    /** A working period on one date, e.g. 10:00–20:00. */
    record Window(LocalTime start, LocalTime end) {
    }

    /** Free start times for one barber on one date, in time order. */
    public List<Instant> freeStarts(Barber barber, LocalDate date) {
        return freeStarts(barber, date, takenSlots(barber.getId(), date));
    }

    /**
     * Free start times for one barber, or for any barber when {@code barber} is null, for
     * {@code days} dates starting at {@code from}. Each time maps to how many barbers are free then.
     * Loads the bookings for all barbers and days with a single query.
     */
    public Map<LocalDate, TreeMap<Instant, Integer>> freeStartsForDays(Barber barber, List<Barber> allBarbers,
            LocalDate from, int days) {
        List<Barber> barbers = barber == null ? allBarbers : List.of(barber);
        Map<String, List<Booking>> booked = activeBookings(barbers, from, days);

        Map<LocalDate, TreeMap<Instant, Integer>> result = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            LocalDate date = from.plusDays(i);
            TreeMap<Instant, Integer> free = new TreeMap<>();
            for (Barber b : barbers) {
                for (Instant start : freeStarts(b, date, slotsOf(booked.get(b.getId())))) {
                    free.merge(start, 1, Integer::sum);
                }
            }
            result.put(date, free);
        }
        return result;
    }

    /**
     * The barbers free at {@code start}, least busy that day first (for "any barber").
     * Loads that day's bookings for all of them with a single query.
     */
    public List<Barber> freeAt(List<Barber> barbers, Instant start) {
        LocalDate date = start.atZone(rules.timezone()).toLocalDate();
        Map<String, List<Booking>> booked = activeBookings(barbers, date, 1);
        return barbers.stream()
                .filter(b -> freeStarts(b, date, slotsOf(booked.get(b.getId()))).contains(start))
                .sorted(Comparator.comparingInt(b -> booked.getOrDefault(b.getId(), List.of()).size()))
                .toList();
    }

    /** Booked appointments of these barbers on {@code days} dates from {@code from}, by barber id (one query). */
    private Map<String, List<Booking>> activeBookings(List<Barber> barbers, LocalDate from, int days) {
        Instant rangeStart = from.atStartOfDay(rules.timezone()).toInstant();
        Instant rangeEnd = from.plusDays(days).atStartOfDay(rules.timezone()).toInstant();
        Map<String, List<Booking>> byBarber = new HashMap<>();
        for (Booking b : bookings.findActiveOverlapping(barbers.stream().map(Barber::getId).toList(), rangeStart, rangeEnd)) {
            byBarber.computeIfAbsent(b.getBarberId(), id -> new ArrayList<>()).add(b);
        }
        return byBarber;
    }

    private static Set<Instant> slotsOf(List<Booking> booked) {
        Set<Instant> taken = new HashSet<>();
        if (booked != null) {
            booked.forEach(b -> taken.addAll(b.getSlots()));
        }
        return taken;
    }

    private List<Instant> freeStarts(Barber barber, LocalDate date, Set<Instant> taken) {
        if (!isWithinBookingWindow(date)) {
            return List.of();
        }
        Instant earliest = clock.instant().plus(rules.minNotice());

        int slotMin = (int) rules.slotLength().toMinutes();
        List<Instant> free = new ArrayList<>();
        for (Window window : workingWindows(barber, date)) {
            int openMin = window.start().toSecondOfDay() / 60;
            int closeMin = window.end().toSecondOfDay() / 60;
            // One slot after another from the start of the shift, as long as the slot ends by closing time
            for (int m = openMin; m + slotMin <= closeMin; m += slotMin) {
                Instant start = toInstant(date, LocalTime.ofSecondOfDay(m * 60L));
                if (!start.isBefore(earliest) && !overlapsTaken(start, taken)) {
                    free.add(start);
                }
            }
        }
        return free.stream().distinct().sorted().toList();
    }

    public boolean isFree(Barber barber, Instant start) {
        LocalDate date = start.atZone(rules.timezone()).toLocalDate();
        return freeStarts(barber, date).contains(start);
    }

    /**
     * True if a slot starting at {@code start} overlaps a taken slot. Hours are kept on the slot grid,
     * so normally this is an exact match; comparing ranges also covers bookings made under old hours.
     */
    private boolean overlapsTaken(Instant start, Set<Instant> taken) {
        Instant end = start.plus(rules.slotLength());
        for (Instant t : taken) {
            if (start.isBefore(t.plus(rules.slotLength())) && t.isBefore(end)) {
                return true;
            }
        }
        return false;
    }

    /** True if [start, end) lies inside the barber's working hours that day (date exceptions included). */
    public boolean withinWorkingHours(Barber barber, Instant start, Instant end) {
        ZonedDateTime from = start.atZone(rules.timezone());
        ZonedDateTime to = end.atZone(rules.timezone());
        if (!from.toLocalDate().equals(to.toLocalDate()) && !to.toLocalTime().equals(LocalTime.MIDNIGHT)) {
            return false;
        }
        LocalTime startTime = from.toLocalTime();
        LocalTime endTime = to.toLocalDate().equals(from.toLocalDate()) ? to.toLocalTime() : LocalTime.MAX;
        return workingWindows(barber, from.toLocalDate()).stream()
                .anyMatch(w -> !startTime.isBefore(w.start()) && !endTime.isAfter(w.end()));
    }

    public Instant endOf(Instant start) {
        return start.plus(rules.slotLength());
    }

    public boolean isWithinBookingWindow(LocalDate date) {
        LocalDate today = today();
        return !date.isBefore(today) && !date.isAfter(today.plusDays(rules.maxDaysAhead()));
    }

    public LocalDate today() {
        return LocalDate.now(clock.withZone(rules.timezone()));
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
        return slotsOf(bookings.findByBarberIdAndStatusAndStartsAtLessThanAndEndsAtGreaterThan(
                barberId, BookingStatus.BOOKED, dayEnd, dayStart));
    }
}
