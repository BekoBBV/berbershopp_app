package com.barbershop.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.barbershop.dto.BookingDto;
import com.barbershop.dto.BookingLookupRequest;
import com.barbershop.dto.CreateBookingRequest;
import com.barbershop.service.BookingService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/bookings")
@Tag(name = "Booking")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Book an appointment",
            description = "Leave barberId empty for any barber. Returns the booking with its code (e.g. FS-7K3QXM). "
                    + "Signed in as a customer (Bearer token)? The booking is also added to My bookings.")
    public BookingDto create(@Valid @RequestBody CreateBookingRequest request, @AuthenticationPrincipal Jwt jwt) {
        return bookingService.create(request, AccountController.customerId(jwt));
    }

    // POST rather than GET so the phone number never ends up in URLs or server logs
    @PostMapping("/lookup")
    @Operation(summary = "Find a booking by code + phone number")
    public BookingDto lookup(@Valid @RequestBody BookingLookupRequest request, HttpServletRequest http) {
        return bookingService.lookup(request.code(), request.phone(), http.getRemoteAddr());
    }

    @PostMapping("/cancel")
    @Operation(summary = "Cancel a booking by code + phone number",
            description = "Allowed until 2 hours before the appointment.")
    public BookingDto cancel(@Valid @RequestBody BookingLookupRequest request, HttpServletRequest http) {
        return bookingService.cancel(request.code(), request.phone(), http.getRemoteAddr());
    }
}
