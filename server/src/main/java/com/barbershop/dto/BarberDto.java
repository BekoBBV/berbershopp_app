package com.barbershop.dto;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import com.barbershop.model.Barber;
import com.barbershop.model.DayException;
import com.barbershop.model.WorkingHours;

/**
 * A barber as shown to customers: profile, regular weekly hours (Monday first) and upcoming
 * date exceptions, so the booking page can say "Day off" or show special hours.
 */
public record BarberDto(String id, String name, String handle, String specialty, String bio, String photoUrl,
        String accent, List<WorkingHours> weeklyHours, List<DayException> exceptions) {

    public static BarberDto from(Barber b, LocalDate today) {
        List<WorkingHours> hours = b.getWeeklyHours().stream()
                .sorted(Comparator.comparing(WorkingHours::day))
                .toList();
        List<DayException> upcoming = b.getExceptions().stream()
                .filter(e -> !e.date().isBefore(today))
                .sorted(Comparator.comparing(DayException::date))
                .toList();
        return new BarberDto(b.getId(), b.getName(), b.getHandle(), b.getSpecialty(), b.getBio(), b.getPhotoUrl(),
                b.getAccent(), hours, upcoming);
    }
}
