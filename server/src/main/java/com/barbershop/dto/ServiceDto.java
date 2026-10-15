package com.barbershop.dto;

import java.math.BigDecimal;

import com.barbershop.model.ServiceItem;

/** A service as shown to customers. */
public record ServiceDto(String id, String name, String description, int durationMin, BigDecimal price, String color) {

    public static ServiceDto from(ServiceItem s) {
        return new ServiceDto(s.getId(), s.getName(), s.getDescription(), s.getDurationMin(), s.getPrice(), s.getColor());
    }
}
