package com.barbershop.dto;

/** A barber for the admin's pickers (filters, "which barber is this login"): no hours or bookings. */
public record BarberOptionDto(String id, String name, boolean active, String username) {
}
