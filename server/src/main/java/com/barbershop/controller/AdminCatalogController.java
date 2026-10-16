package com.barbershop.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.barbershop.dto.AdminBarberDto;
import com.barbershop.dto.AdminServiceDto;
import com.barbershop.dto.BarberLoginRequest;
import com.barbershop.dto.BarberRequest;
import com.barbershop.dto.ServiceRequest;
import com.barbershop.service.AdminCatalogService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** Admin: services, barbers and barber logins. DELETE hides or deactivates; nothing is erased. */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin catalog", description = "Services, barbers and barber logins (admin only)")
@SecurityRequirement(name = "bearer")
public class AdminCatalogController {

    private final AdminCatalogService catalog;

    public AdminCatalogController(AdminCatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/services")
    @Operation(summary = "All services, including hidden ones")
    public List<AdminServiceDto> services() {
        return catalog.listServices();
    }

    @PostMapping("/services")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a service")
    public AdminServiceDto createService(@Valid @RequestBody ServiceRequest request) {
        return catalog.createService(request);
    }

    @PutMapping("/services/{id}")
    @Operation(summary = "Edit a service", description = "Send active: true to show a hidden service again.")
    public AdminServiceDto updateService(@PathVariable String id, @Valid @RequestBody ServiceRequest request) {
        return catalog.updateService(id, request);
    }

    @DeleteMapping("/services/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Hide a service from the booking page")
    public void hideService(@PathVariable String id) {
        catalog.hideService(id);
    }

    @GetMapping("/barbers")
    @Operation(summary = "All barbers, including inactive ones, with exceptions and login name")
    public List<AdminBarberDto> barbers() {
        return catalog.listBarbers();
    }

    @PostMapping("/barbers")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a barber")
    public AdminBarberDto createBarber(@Valid @RequestBody BarberRequest request) {
        return catalog.createBarber(request);
    }

    @PutMapping("/barbers/{id}")
    @Operation(summary = "Edit a barber", description = "Send active: true to reactivate.")
    public AdminBarberDto updateBarber(@PathVariable String id, @Valid @RequestBody BarberRequest request) {
        return catalog.updateBarber(id, request);
    }

    @DeleteMapping("/barbers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deactivate a barber", description = "Refused (409) while they have upcoming bookings.")
    public void deactivateBarber(@PathVariable String id) {
        catalog.deactivateBarber(id);
    }

    @PostMapping("/barbers/{id}/login")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create or reset a barber's login")
    public Map<String, String> setLogin(@PathVariable String id, @Valid @RequestBody BarberLoginRequest request) {
        return Map.of("username", catalog.setBarberLogin(id, request));
    }
}
