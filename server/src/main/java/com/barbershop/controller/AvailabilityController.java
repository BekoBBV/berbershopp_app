package com.barbershop.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.barbershop.config.BookingRules;
import com.barbershop.dto.AvailabilityDto;
import com.barbershop.dto.AvailabilityDto.Slot;
import com.barbershop.model.Barber;
import com.barbershop.model.ServiceItem;
import com.barbershop.service.AvailabilityService;
import com.barbershop.service.CatalogService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/availability")
@Tag(name = "Booking", description = "Free times, booking, lookup and cancellation (public)")
public class AvailabilityController {

    private final AvailabilityService availability;
    private final CatalogService catalog;
    private final BookingRules rules;

    public AvailabilityController(AvailabilityService availability, CatalogService catalog, BookingRules rules) {
        this.availability = availability;
        this.catalog = catalog;
        this.rules = rules;
    }

    @GetMapping
    @Operation(summary = "Free start times for a service on a date",
            description = "Leave barberId empty for \"any barber\". Times are local shop time (Europe/Sofia).")
    public AvailabilityDto get(
            @RequestParam String serviceId,
            @Parameter(description = "Date, e.g. 2026-10-20") @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Barber id, or empty for any barber") @RequestParam(required = false) String barberId) {
        ServiceItem service = catalog.activeService(serviceId);
        Barber barber = barberId == null || barberId.isBlank() ? null : catalog.activeBarber(barberId);

        List<Slot> slots = availability.freeStarts(barber, catalog.activeBarbers(), date, service.getDurationMin())
                .entrySet().stream()
                .map(e -> new Slot(e.getKey().atZone(rules.timezone()).toLocalTime(), e.getKey(), e.getValue()))
                .toList();
        return new AvailabilityDto(service.getId(), barber == null ? null : barber.getId(), date, slots);
    }
}
