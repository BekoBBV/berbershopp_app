package com.barbershop.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.barbershop.dto.BarberDto;
import com.barbershop.dto.ServiceDto;
import com.barbershop.service.AvailabilityService;
import com.barbershop.service.CatalogService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Public, read-only info about what the shop offers and who works there. */
@RestController
@RequestMapping("/api")
@Tag(name = "Catalog", description = "Services and barbers (public)")
public class CatalogController {

    private final CatalogService catalog;
    private final AvailabilityService availability;

    public CatalogController(CatalogService catalog, AvailabilityService availability) {
        this.catalog = catalog;
        this.availability = availability;
    }

    @GetMapping("/services")
    @Operation(summary = "List active services")
    public List<ServiceDto> listServices() {
        return catalog.activeServices().stream().map(ServiceDto::from).toList();
    }

    @GetMapping("/services/{id}")
    @Operation(summary = "Get one active service")
    public ServiceDto getService(@PathVariable String id) {
        return ServiceDto.from(catalog.activeService(id));
    }

    @GetMapping("/barbers")
    @Operation(summary = "List active barbers with their weekly hours and upcoming days off")
    public List<BarberDto> listBarbers() {
        return catalog.activeBarbers().stream().map(b -> BarberDto.from(b, availability.today())).toList();
    }

    @GetMapping("/barbers/{id}")
    @Operation(summary = "Get one active barber")
    public BarberDto getBarber(@PathVariable String id) {
        return BarberDto.from(catalog.activeBarber(id), availability.today());
    }
}
