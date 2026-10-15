package com.barbershop.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.barbershop.dto.BarberDto;
import com.barbershop.dto.ServiceDto;
import com.barbershop.repository.BarberRepository;
import com.barbershop.repository.ServiceItemRepository;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Public, read-only info about what the shop offers and who works there. */
@RestController
@RequestMapping("/api")
@Tag(name = "Catalog", description = "Services and barbers (public)")
public class CatalogController {

    private final ServiceItemRepository services;
    private final BarberRepository barbers;

    public CatalogController(ServiceItemRepository services, BarberRepository barbers) {
        this.services = services;
        this.barbers = barbers;
    }

    @GetMapping("/services")
    @Operation(summary = "List active services")
    public List<ServiceDto> listServices() {
        return services.findByActiveTrueOrderBySortOrderAsc().stream().map(ServiceDto::from).toList();
    }

    @GetMapping("/services/{id}")
    @Operation(summary = "Get one active service")
    public ServiceDto getService(@PathVariable String id) {
        return services.findById(id)
                .filter(s -> s.isActive())
                .map(ServiceDto::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found"));
    }

    @GetMapping("/barbers")
    @Operation(summary = "List active barbers with their weekly hours")
    public List<BarberDto> listBarbers() {
        return barbers.findByActiveTrueOrderBySortOrderAsc().stream().map(BarberDto::from).toList();
    }

    @GetMapping("/barbers/{id}")
    @Operation(summary = "Get one active barber")
    public BarberDto getBarber(@PathVariable String id) {
        return barbers.findById(id)
                .filter(b -> b.isActive())
                .map(BarberDto::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Barber not found"));
    }
}
