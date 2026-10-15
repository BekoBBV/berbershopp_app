package com.barbershop.controller;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.barbershop.config.BookingRules;
import com.barbershop.dto.AvailabilityDto;
import com.barbershop.dto.AvailabilityDto.Slot;
import com.barbershop.model.Barber;
import com.barbershop.model.ServiceItem;
import com.barbershop.repository.BarberRepository;
import com.barbershop.repository.ServiceItemRepository;
import com.barbershop.service.AvailabilityService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/availability")
@Tag(name = "Booking", description = "Free times, booking, lookup and cancellation (public)")
public class AvailabilityController {

    private final AvailabilityService availability;
    private final ServiceItemRepository services;
    private final BarberRepository barbers;
    private final BookingRules rules;

    public AvailabilityController(AvailabilityService availability, ServiceItemRepository services,
            BarberRepository barbers, BookingRules rules) {
        this.availability = availability;
        this.services = services;
        this.barbers = barbers;
        this.rules = rules;
    }

    @GetMapping
    @Operation(summary = "Free start times for a service on a date",
            description = "Leave barberId empty for \"any barber\". Times are local shop time (Europe/Sofia).")
    public AvailabilityDto get(
            @RequestParam String serviceId,
            @Parameter(description = "Date, e.g. 2026-10-20") @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Barber id, or empty for any barber") @RequestParam(required = false) String barberId) {
        ServiceItem service = services.findById(serviceId)
                .filter(ServiceItem::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found"));

        Map<Instant, Integer> free;
        if (barberId == null || barberId.isBlank()) {
            List<Barber> active = barbers.findByActiveTrueOrderBySortOrderAsc();
            free = availability.freeStartsAnyBarber(active, date, service.getDurationMin());
        } else {
            Barber barber = barbers.findById(barberId)
                    .filter(Barber::isActive)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Barber not found"));
            free = new TreeMap<>();
            for (Instant start : availability.freeStarts(barber, date, service.getDurationMin())) {
                free.put(start, 1);
            }
        }

        List<Slot> slots = free.entrySet().stream()
                .map(e -> new Slot(e.getKey().atZone(rules.timezone()).toLocalTime(), e.getKey(), e.getValue()))
                .toList();
        return new AvailabilityDto(service.getId(), barberId == null || barberId.isBlank() ? null : barberId, date, slots);
    }
}
