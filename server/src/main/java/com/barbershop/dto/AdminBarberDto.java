package com.barbershop.dto;

import java.util.List;

import com.barbershop.model.Barber;
import com.barbershop.model.DayException;
import com.barbershop.model.WorkingHours;

/** A barber as the admin sees them: profile, hours, exceptions, status and login name (null if none). */
public record AdminBarberDto(String id, String name, String handle, String specialty, String bio, String photoUrl,
        String accent, List<WorkingHours> weeklyHours, List<DayException> exceptions, int sortOrder, boolean active,
        String username) {

    public static AdminBarberDto from(Barber b, List<DayException> exceptions, String username) {
        return new AdminBarberDto(b.getId(), b.getName(), b.getHandle(), b.getSpecialty(), b.getBio(), b.getPhotoUrl(),
                b.getAccent(), b.getWeeklyHours(), exceptions, b.getSortOrder(), b.isActive(), username);
    }
}
