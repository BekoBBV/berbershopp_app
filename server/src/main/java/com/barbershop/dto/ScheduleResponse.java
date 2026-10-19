package com.barbershop.dto;

import java.util.List;

import com.barbershop.model.DayException;
import com.barbershop.model.WorkingHours;

/**
 * A barber's schedule plus {@code conflicts}: upcoming bookings that fall outside it (e.g. after
 * adding a day off). They stay booked; the barber or admin decides whether to cancel them.
 */
public record ScheduleResponse(List<WorkingHours> weeklyHours, List<DayException> exceptions,
        List<StaffBookingDto> conflicts) {
}
