package com.barbershop.dto;

import com.barbershop.model.BookingStatus;

import jakarta.validation.constraints.NotNull;

/** New status for a booking: DONE, NO_SHOW or CANCELLED. */
public record StatusUpdateRequest(@NotNull BookingStatus status) {
}
