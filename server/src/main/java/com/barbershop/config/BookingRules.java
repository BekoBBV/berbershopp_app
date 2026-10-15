package com.barbershop.config;

import java.time.Duration;
import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The agreed booking rules, configurable under {@code app.booking.*} in application.properties.
 */
@ConfigurationProperties("app.booking")
public record BookingRules(
        /** The shop's timezone; opening hours are local times in this zone. */
        @DefaultValue("Europe/Sofia") ZoneId timezone,
        /** Length of one block in the schedule grid. */
        @DefaultValue("15m") Duration slotLength,
        /** Earliest bookable start, counted from now. */
        @DefaultValue("1h") Duration minNotice,
        /** How many days ahead customers can book. */
        @DefaultValue("30") int maxDaysAhead,
        /** How many upcoming bookings one phone number may hold at a time. */
        @DefaultValue("2") int maxUpcomingPerPhone,
        /** Online cancellation closes this long before the appointment. */
        @DefaultValue("2h") Duration cancelCutoff,
        /** Customer details are wiped this long after the appointment ends. */
        @DefaultValue("24h") Duration anonymizeAfter,
        /** Failed code + phone lookups allowed per IP within {@link #lookupWindow}. */
        @DefaultValue("5") int maxFailedLookups,
        @DefaultValue("15m") Duration lookupWindow) {

    /** Number of grid blocks a service occupies, rounded up (25 min → 2 blocks = 30 min). */
    public int blocksFor(int durationMin) {
        long slotMin = slotLength.toMinutes();
        return (int) ((durationMin + slotMin - 1) / slotMin);
    }
}
