package com.barbershop.dto;

import jakarta.validation.constraints.NotNull;

/** Shows / hides a service or (de)activates a barber, without touching anything else. */
public record ActiveRequest(@NotNull Boolean active) {
}
