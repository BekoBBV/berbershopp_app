package com.barbershop.controller;

import java.time.LocalDate;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.barbershop.dto.ListQuery;
import com.barbershop.dto.PageDto;
import com.barbershop.dto.ScheduleDto;
import com.barbershop.dto.ScheduleResponse;
import com.barbershop.dto.StaffBookingDto;
import com.barbershop.dto.StatusUpdateRequest;
import com.barbershop.error.ApiException;
import com.barbershop.error.ErrorCode;
import com.barbershop.model.Barber;
import com.barbershop.model.BookingStatus;
import com.barbershop.repository.BarberRepository;
import com.barbershop.security.StaffUser;
import com.barbershop.service.ScheduleService;
import com.barbershop.service.StaffBookingService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** A barber's own bookings and hours. Everything here is scoped to the signed-in barber. */
@RestController
@RequestMapping("/api/staff")
@Tag(name = "Barber", description = "The signed-in barber's own bookings and working hours")
@SecurityRequirement(name = "bearer")
public class StaffController {

    private final StaffBookingService staffBookings;
    private final ScheduleService schedules;
    private final BarberRepository barbers;

    public StaffController(StaffBookingService staffBookings, ScheduleService schedules, BarberRepository barbers) {
        this.staffBookings = staffBookings;
        this.schedules = schedules;
        this.barbers = barbers;
    }

    @GetMapping("/bookings")
    @Operation(summary = "My bookings", description = "Dates are inclusive. Default: the last 7 days and the next 30. "
            + "Search by customer, phone, email, code, service or notes; sort by date, service, customer, price or status.")
    public PageDto<StaffBookingDto> bookings(@AuthenticationPrincipal Jwt jwt, @Valid @ParameterObject ListQuery list,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) BookingStatus status) {
        return staffBookings.list(barberId(jwt), from, to, status, list);
    }

    @PatchMapping("/bookings/{id}")
    @Operation(summary = "Mark one of my bookings Done, No-show or Cancelled")
    public StaffBookingDto updateStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
            @Valid @RequestBody StatusUpdateRequest request) {
        barberId(jwt); // the admin has no own bookings and uses /api/admin/bookings
        return staffBookings.updateStatus(id, request.status(), StaffUser.from(jwt));
    }

    @GetMapping("/schedule")
    @Operation(summary = "My weekly hours and upcoming date exceptions", description = "conflicts lists upcoming bookings outside these hours.")
    public ScheduleResponse schedule(@AuthenticationPrincipal Jwt jwt) {
        return schedules.get(barberId(jwt));
    }

    @PutMapping("/schedule")
    @Operation(summary = "Replace my weekly hours and date exceptions")
    public ScheduleResponse updateSchedule(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ScheduleDto schedule) {
        return schedules.update(barberId(jwt), schedule);
    }

    /** The signed-in, active barber; the admin login is not a barber and has no own bookings or hours. */
    private String barberId(Jwt jwt) {
        String barberId = StaffUser.from(jwt).barberId();
        if (barberId == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                    "This login is not linked to a barber. Use the admin pages instead.");
        }
        if (!barbers.findById(barberId).map(Barber::isActive).orElse(false)) {
            // Deactivated after this token was issued
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, "This barber account is no longer active.");
        }
        return barberId;
    }
}
