package com.barbershop.model;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Overrides a barber's weekly hours on one date: either a day off
 * ({@code closed = true}) or custom hours for that day.
 */
public record DayException(LocalDate date, boolean closed, LocalTime start, LocalTime end, String note) {

    public static DayException dayOff(LocalDate date, String note) {
        return new DayException(date, true, null, null, note);
    }

    public static DayException customHours(LocalDate date, LocalTime start, LocalTime end, String note) {
        return new DayException(date, false, start, end, note);
    }
}
