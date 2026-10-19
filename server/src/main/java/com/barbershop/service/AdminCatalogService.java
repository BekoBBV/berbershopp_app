package com.barbershop.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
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
import com.barbershop.dto.BarberRequest;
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
 * The admin's side of services and barbers. Nothing is ever deleted: services are hidden
 * and barbers deactivated, so past bookings and stats keep their names.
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

    public AdminCatalogService(ServiceItemRepository services, BarberRepository barbers, BookingRepository bookings,
            UserRepository users, ScheduleService schedules, PasswordEncoder passwordEncoder, Clock clock,
            MongoTemplate mongo) {
        this.services = services;
        this.barbers = barbers;
        this.bookings = bookings;
        this.users = users;
        this.schedules = schedules;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.mongo = mongo;
    }

    // ---- Services ----

    public List<AdminServiceDto> listServices() {
        return services.findAll().stream()
                .sorted(Comparator.comparingInt(ServiceItem::getSortOrder))
                .map(AdminServiceDto::from)
                .toList();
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

    /** Hides the service from the booking page. Existing bookings keep it. */
    public void hideService(String id) {
        ServiceItem service = service(id);
        setActive(service.getId(), false, ServiceItem.class);
        log.info("Hid service {}", service.getName());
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

    public List<AdminBarberDto> listBarbers() {
        Map<String, String> usernames = users.findAll().stream()
                .filter(u -> u.getBarberId() != null)
                .collect(Collectors.toMap(User::getBarberId, User::getUsername, (a, b) -> a));
        List<Barber> all = barbers.findAll();
        Map<String, List<StaffBookingDto>> conflicts = schedules.conflicts(all);
        return all.stream()
                .sorted(Comparator.comparingInt(Barber::getSortOrder))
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
     * Takes the barber off the booking page and blocks their login. Refused while they still
     * have upcoming bookings: those need to be cancelled (or moved) first.
     */
    public void deactivateBarber(String id) {
        Barber barber = barber(id);
        requireNoUpcomingBookings(barber);
        setActive(barber.getId(), false, Barber.class);
        log.info("Deactivated barber {}", barber.getName());
    }

    /** Creates the barber's login, or changes the username and password of the existing one. */
    public String setBarberLogin(String barberId, BarberLoginRequest request) {
        barber(barberId);
        String username = AuthService.normalize(request.username());
        User login = users.findByBarberId(barberId).orElseGet(() -> new User(null, null, Role.BARBER, barberId));
        users.findByUsername(username)
                .filter(other -> !other.getId().equals(login.getId()))
                .ifPresent(other -> {
                    throw new ApiException(HttpStatus.CONFLICT, ErrorCode.CONFLICT, "The username " + username + " is already taken");
                });
        login.setUsername(username);
        login.setPasswordHash(passwordEncoder.encode(request.password()));
        login.setPasswordChangedAt(clock.instant()); // signs out sessions that used the old password
        login.setActive(true);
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
