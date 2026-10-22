package com.barbershop.service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.barbershop.dto.ListQuery;
import com.barbershop.dto.PageDto;
import com.barbershop.error.ApiException;
import com.barbershop.error.ErrorCode;
import com.barbershop.model.Barber;
import com.barbershop.model.ServiceItem;
import com.barbershop.repository.BarberRepository;
import com.barbershop.repository.ServiceItemRepository;
import com.barbershop.util.Paging;

/** Looks up what customers may book: active services and active barbers. */
@Service
public class CatalogService {

    private final ServiceItemRepository services;
    private final BarberRepository barbers;
    private final MongoTemplate mongo;

    public CatalogService(ServiceItemRepository services, BarberRepository barbers, MongoTemplate mongo) {
        this.services = services;
        this.barbers = barbers;
        this.mongo = mongo;
    }

    static final Map<String, String> SERVICE_SORTS = Map.of("order", "sortOrder", "name", "name", "price", "price");
    static final Map<String, String> BARBER_SORTS = Map.of("order", "sortOrder", "name", "name");

    /**
     * Services matching the search text (name, description, label) and price range; {@code active}
     * true for the booking page's services, false for hidden ones, null for both (admin).
     */
    public PageDto<ServiceItem> searchServices(String text, Boolean active, BigDecimal minPrice, BigDecimal maxPrice,
            ListQuery list) {
        List<Criteria> filters = Paging.filters();
        if (active != null) {
            filters.add(Criteria.where("active").is(active));
        }
        if (text != null) {
            filters.add(Paging.contains(text, "name", "description", "label"));
        }
        if (minPrice != null) {
            filters.add(Criteria.where("price").gte(minPrice));
        }
        if (maxPrice != null) {
            filters.add(Criteria.where("price").lte(maxPrice));
        }
        return Paging.find(mongo, ServiceItem.class, filters, list, SERVICE_SORTS, "order,asc", page -> page);
    }

    /**
     * Barbers matching the search text (name, handle, specialty, bio) who work on {@code day};
     * {@code active} true for the crew on the site, false for deactivated ones, null for both (admin).
     */
    public PageDto<Barber> searchBarbers(String text, Boolean active, DayOfWeek day, ListQuery list) {
        List<Criteria> filters = Paging.filters();
        if (active != null) {
            filters.add(Criteria.where("active").is(active));
        }
        if (text != null) {
            filters.add(Paging.contains(text, "name", "handle", "specialty", "bio"));
        }
        if (day != null) {
            filters.add(Criteria.where("weeklyHours.day").is(day));
        }
        return Paging.find(mongo, Barber.class, filters, list, BARBER_SORTS, "order,asc", page -> page);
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
