package com.barbershop.model;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** A barber's regular hours for one day of the week, e.g. TUESDAY 10:00–19:00. */
public record WorkingHours(DayOfWeek day, LocalTime start, LocalTime end) {
}
