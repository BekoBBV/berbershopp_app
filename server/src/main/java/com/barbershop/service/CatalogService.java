package com.barbershop.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.barbershop.error.ApiException;
import com.barbershop.error.ErrorCode;
import com.barbershop.model.Barber;
import com.barbershop.model.ServiceItem;
import com.barbershop.repository.BarberRepository;
import com.barbershop.repository.ServiceItemRepository;

/** Looks up what customers may book: active services and active barbers. */
@Service
public class CatalogService {

    private final ServiceItemRepository services;
    private final BarberRepository barbers;

    public CatalogService(ServiceItemRepository services, BarberRepository barbers) {
        this.services = services;
        this.barbers = barbers;
    }

    public List<ServiceItem> activeServices() {
        return services.findByActiveTrueOrderBySortOrderAsc();
    }

    public List<Barber> activeBarbers() {
        return barbers.findByActiveTrueOrderBySortOrderAsc();
    }

    /** @throws ApiException 404 if the service does not exist or is hidden */
    public ServiceItem activeService(String id) {
        return services.findById(id)
                .filter(ServiceItem::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, ErrorCode.SERVICE_NOT_FOUND, "Service not found"));
    }

    /** @throws ApiException 404 if the barber does not exist or is inactive */
    public Barber activeBarber(String id) {
        return barbers.findById(id)
                .filter(Barber::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, ErrorCode.BARBER_NOT_FOUND, "Barber not found"));
    }
}
