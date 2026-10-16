package com.barbershop.dto;

import jakarta.validation.constraints.NotNull;

public record MessageUpdateRequest(@NotNull Boolean read) {
}
