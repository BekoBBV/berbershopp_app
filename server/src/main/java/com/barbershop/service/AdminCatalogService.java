package com.barbershop.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.barbershop.dto.AdminBarberDto;
import com.barbershop.dto.AdminServiceDto;
import com.barbershop.dto.BarberLoginRequest;
import com.barbershop.dto.BarberOptionDto;
import com.barbershop.dto.BarberRequest;
import com.barbershop.dto.ListQuery;
import com.barbershop.dto.PageDto;
import com.barbershop.dto.ServiceRequest;
import com.barbershop.dto.StaffBookingDto;
import com.barbershop.error.ApiException;
import com.barbershop.error.ErrorCode;
import com.barbershop.model.Barber;
import com.barbershop.model.BookingStatus;
import com.barbershop.model.Role;
import com.barbershop.model.ServiceItem;
import com.barbershop.model.User;
import com.barbershop.repository.BarberRepository;
import com.barbershop.repository.BookingRepository;
import com.barbershop.repository.ServiceItemRepository;
import com.barbershop.repository.UserRepository;

/**
 * The admin's side of services and barbers. Usually services are hidden and barbers deactivated
 * (PUT with active: false). Deleting for good is possible when nothing depends on them: a service
 * without upcoming bookings (past bookings keep their own copy of the name and price), a barber
 * without any bookings (so history and stats stay complete).
 */
@Service
public class AdminCatalogService {

    private static final Logger log = LoggerFactory.getLogger(AdminCatalogService.class);

    private final ServiceItemRepository services;
    private final BarberRepository barbers;
    private final BookingRepository bookings;
    private final UserRepository users;
    private final ScheduleService schedules;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final MongoTemplate mongo;
    private final CatalogService catalog;

    public AdminCatalogService(ServiceItemRepository services, BarberRepository barbers, BookingRepository bookings,
            UserRepository users, ScheduleService schedules, PasswordEncoder passwordEncoder, Clock clock,
            MongoTemplate mongo, CatalogService catalog) {
        this.services = services;
        this.barbers = barbers;
        this.bookings = bookings;
        this.users = users;
        this.schedules = schedules;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.mongo = mongo;
        this.catalog = catalog;
    }

    // ---- Services ----

    /** All services (hidden ones too) matching the search text, price range and shown/hidden state. */
    public PageDto<AdminServiceDto> searchServices(String text, Boolean active, BigDecimal minPrice, BigDecimal maxPrice,
            ListQuery list) {
        return catalog.searchServices(text, active, minPrice, maxPrice, list)
                .map(page -> page.stream().map(AdminServiceDto::from).toList());
    }

    public AdminServiceDto createService(ServiceRequest request) {
        ServiceItem service = new ServiceItem();
        service.setSortOrder(services.findAll().stream().mapToInt(ServiceItem::getSortOrder).max().orElse(0) + 1);
        apply(service, request);
        log.info("Added service {}", service.getName());
        return AdminServiceDto.from(services.save(service));
    }

    public AdminServiceDto updateService(String id, ServiceRequest request) {
        ServiceItem service = service(id);
        apply(service, request);
        return AdminServiceDto.from(services.save(service));
    }

    /** Shows or hides the service on the booking page; only the active flag is written. */
    public AdminServiceDto setServiceActive(String id, boolean active) {
        service(id);
        setActive(id, active, ServiceItem.class);
        return AdminServiceDto.from(service(id));
    }

    /** Deletes the service for good. Refused while it has upcoming bookings; past ones keep its name and price. */
    public void deleteService(String id) {
        ServiceItem service = service(id);
        long upcoming = bookings.countByServiceIdAndStatusAndEndsAtAfter(id, BookingStatus.BOOKED, clock.instant());
        if (upcoming > 0) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.CONFLICT, service.getName() + " has " + upcoming
                    + (upcoming == 1 ? " upcoming booking" : " upcoming bookings") + ". Hide it instead, or cancel them first.");
        }
        services.delete(service);
        log.info("Deleted service {}", service.getName());
    }

    private void apply(ServiceItem service, ServiceRequest r) {
        service.setName(r.name().trim());
        service.setDescription(trimToEmpty(r.description()));
        service.setPrice(r.price());
        service.setLabel(trimToEmpty(r.label()));
        service.setPalette(r.palette());
        if (r.active() != null) {
            service.setActive(r.active());
        }
    }

    private ServiceItem service(String id) {
        return services.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, ErrorCode.SERVICE_NOT_FOUND, "Service not found"));
    }

    // ---- Barbers ----

    /** All barbers (inactive ones too) matching the search text, working day and active state. */
    public PageDto<AdminBarberDto> searchBarbers(String text, Boolean active, DayOfWeek day, ListQuery list) {
        return catalog.searchBarbers(text, active, day, list).map(this::toDtos);
    }

    /** Every barber (inactive ones too) by name, with their login name: for the admin's pickers. */
    public List<BarberOptionDto> barberOptions() {
        List<Barber> all = barbers.findAll(Sort.by("name"));
        Map<String, String> usernames = users.findByBarberIdIn(all.stream().map(Barber::getId).toList()).stream()
                .collect(Collectors.toMap(User::getBarberId, User::getUsername, (a, b) -> a));
        return all.stream().map(b -> new BarberOptionDto(b.getId(), b.getName(), b.isActive(), usernames.get(b.getId())))
                .toList();
    }

    /** One page of barbers with their login names and clashes, loaded with one query each. */
    private List<AdminBarberDto> toDtos(List<Barber> page) {
        Map<String, String> usernames = users.findByBarberIdIn(page.stream().map(Barber::getId).toList()).stream()
                .collect(Collectors.toMap(User::getBarberId, User::getUsername, (a, b) -> a));
        Map<String, List<StaffBookingDto>> conflicts = schedules.conflicts(page);
        return page.stream()
                .map(b -> AdminBarberDto.from(b, schedules.upcoming(b.getExceptions()), usernames.get(b.getId()),
                        conflicts.getOrDefault(b.getId(), List.of())))
                .toList();
    }

    public AdminBarberDto createBarber(BarberRequest request) {
        Barber barber = new Barber();
        barber.setSortOrder(barbers.findAll().stream().mapToInt(Barber::getSortOrder).max().orElse(0) + 1);
        apply(barber, request);
        log.info("Added barber {}", barber.getName());
        return toDto(barbers.save(barber), null);
    }

    public AdminBarberDto updateBarber(String id, BarberRequest request) {
        Barber barber = barber(id);
        if (Boolean.FALSE.equals(request.active()) && barber.isActive()) {
            requireNoUpcomingBookings(barber);
        }
        apply(barber, request);
        return toDto(barbers.save(barber), username(id));
    }

    /**
     * Puts the barber on or takes them off the booking page; while inactive their login can't sign in.
     * Deactivating is refused while they still have upcoming bookings: those need to be cancelled first.
     * Only the active flag is written, so hours the barber saved meanwhile are kept.
     */
    public AdminBarberDto setBarberActive(String id, boolean active) {
        Barber barber = barber(id);
        if (!active && barber.isActive()) {
            requireNoUpcomingBookings(barber);
        }
        setActive(id, active, Barber.class);
        return toDto(barber(id), username(id));
    }

    /** Deletes a barber who never had a booking, together with their login. */
    public void deleteBarber(String id) {
        Barber barber = barber(id);
        long history = bookings.countByBarberId(id);
        if (history > 0) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.CONFLICT, barber.getName() + " has " + history
                    + (history == 1 ? " booking" : " bookings") + " in the shop's history. Deactivate them instead.");
        }
        users.findByBarberId(id).ifPresent(users::delete);
        barbers.delete(barber);
        log.info("Deleted barber {}", barber.getName());
    }

    /**
     * Creates the barber's login, or changes the username and password of the existing one. A login
     * the admin blocked (Users & rights) stays blocked.
     */
    public String setBarberLogin(String barberId, BarberLoginRequest request) {
        barber(barberId);
        String username = AuthService.normalize(request.username());
        User login = users.findByBarberId(barberId).orElseGet(() -> {
            User created = new User(null, null, Role.BARBER, barberId);
            created.setCreatedAt(clock.instant());
            return created;
        });
        users.findByUsername(username)
                .filter(other -> !other.getId().equals(login.getId()))
                .ifPresent(other -> {
                    throw new ApiException(HttpStatus.CONFLICT, ErrorCode.CONFLICT, "The username " + username + " is already taken");
                });
        login.setUsername(username);
        login.setPasswordHash(passwordEncoder.encode(request.password()));
        login.setPasswordChangedAt(clock.instant()); // signs out sessions that used the old password
        try {
            users.save(login);
        } catch (DuplicateKeyException e) {
            // Someone took the username a moment ago (the unique index caught it)
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.CONFLICT, "The username " + username + " is already taken");
        }
        log.info("Set login '{}' for barber {}", username, barberId);
        return username;
    }

    /** Writes only the active flag, so nothing else edited at the same moment is overwritten. */
    private void setActive(String id, boolean active, Class<?> type) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)), new Update().set("active", active), type);
    }

    private void requireNoUpcomingBookings(Barber barber) {
        long upcoming = bookings.countByBarberIdAndStatusAndEndsAtAfter(barber.getId(), BookingStatus.BOOKED, clock.instant());
        if (upcoming > 0) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.CONFLICT, barber.getName() + " still has " + upcoming
                    + (upcoming == 1 ? " upcoming booking" : " upcoming bookings") + ". Cancel them first.");
        }
    }

    private void apply(Barber barber, BarberRequest r) {
        barber.setName(r.name().trim());
        barber.setHandle(trimToEmpty(r.handle()));
        barber.setSpecialty(trimToEmpty(r.specialty()));
        barber.setBio(trimToEmpty(r.bio()));
        barber.setPhotoUrl(r.photoUrl() == null || r.photoUrl().isBlank() ? null : r.photoUrl().trim());
        barber.setAccent(r.accent());
        barber.setWeeklyHours(schedules.cleanWeeklyHours(r.weeklyHours()));
        barber.setExceptions(new ArrayList<>(schedules.cleanExceptions(r.exceptions())));
        if (r.active() != null) {
            barber.setActive(r.active());
        }
    }

    private AdminBarberDto toDto(Barber b, String username) {
        return AdminBarberDto.from(b, schedules.upcoming(b.getExceptions()), username, schedules.conflicts(b));
    }

    private String username(String barberId) {
        return users.findByBarberId(barberId).map(User::getUsername).orElse(null);
    }

    private Barber barber(String id) {
        return barbers.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, ErrorCode.BARBER_NOT_FOUND, "Barber not found"));
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
