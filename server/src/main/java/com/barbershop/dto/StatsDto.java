package com.barbershop.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Shop numbers for bookings starting between from and to (inclusive). {@code bookings} counts
 * appointments that were not cancelled; revenue counts DONE bookings only (payment is at the shop).
 */
public record StatsDto(LocalDate from, LocalDate to, long bookings, long done, long noShows, long cancelled,
        BigDecimal revenue, BusiestBarber busiestBarber, List<BarberStats> perBarber) {

    public record BusiestBarber(String id, String name, long bookings) {
    }

    public record BarberStats(String barberId, String name, long bookings, long done, long noShows, BigDecimal revenue) {
    }
}
