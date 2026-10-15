package com.barbershop.dto;

import java.util.Comparator;
import java.util.List;

import com.barbershop.model.Barber;
import com.barbershop.model.WorkingHours;

/** A barber as shown to customers: profile plus regular weekly hours (Monday first). */
public record BarberDto(String id, String name, String nickname, String bio, String photoUrl,
        List<WorkingHours> weeklyHours) {

    public static BarberDto from(Barber b) {
        List<WorkingHours> hours = b.getWeeklyHours().stream()
                .sorted(Comparator.comparing(WorkingHours::day))
                .toList();
        return new BarberDto(b.getId(), b.getName(), b.getNickname(), b.getBio(), b.getPhotoUrl(), hours);
    }
}
