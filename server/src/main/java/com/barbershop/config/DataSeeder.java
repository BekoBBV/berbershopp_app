package com.barbershop.config;

import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.SATURDAY;
import static java.time.DayOfWeek.SUNDAY;
import static java.time.DayOfWeek.THURSDAY;
import static java.time.DayOfWeek.TUESDAY;
import static java.time.DayOfWeek.WEDNESDAY;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.bson.Document;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.barbershop.model.Barber;
import com.barbershop.model.Review;
import com.barbershop.model.Role;
import com.barbershop.model.ServiceItem;
import com.barbershop.model.User;
import com.barbershop.model.WorkingHours;
import com.barbershop.repository.BarberRepository;
import com.barbershop.repository.ReviewRepository;
import com.barbershop.repository.ServiceItemRepository;
import com.barbershop.repository.UserRepository;

/**
 * Fills a new database with the Fade Street demo data and makes sure the admin login exists.
 *
 * The demo data is added only ONCE per database: a marker document in "app_meta" records
 * that it was done. Without it, deleting e.g. all reviews in the dashboard would bring the
 * demo reviews back on the next restart.
 */
@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final String META_COLLECTION = "app_meta";
    private static final String DEMO_DATA_MARKER = "demo-data-seeded";

    private final ServiceItemRepository services;
    private final BarberRepository barbers;
    private final ReviewRepository reviews;
    private final UserRepository users;
    private final MongoTemplate mongo;
    private final PasswordEncoder passwordEncoder;
    private final String adminUsername;
    private final String adminPassword;

    public DataSeeder(ServiceItemRepository services, BarberRepository barbers, ReviewRepository reviews,
            UserRepository users, MongoTemplate mongo, PasswordEncoder passwordEncoder,
            @Value("${app.admin.username}") String adminUsername,
            @Value("${app.admin.password:}") String adminPassword) {
        this.services = services;
        this.barbers = barbers;
        this.reviews = reviews;
        this.users = users;
        this.mongo = mongo;
        this.passwordEncoder = passwordEncoder;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        seedDemoDataOnce();
        ensureAdmin();
    }

    private void seedDemoDataOnce() {
        if (mongo.exists(Query.query(Criteria.where("_id").is(DEMO_DATA_MARKER)), META_COLLECTION)) {
            return;
        }
        if (services.count() == 0 && barbers.count() == 0 && reviews.count() == 0) {
            seedServices();
            seedBarbers();
            seedReviews();
        } else {
            log.info("Existing data found; not adding demo data");
        }
        mongo.save(new Document("_id", DEMO_DATA_MARKER).append("at", new Date()), META_COLLECTION);
    }

    private void seedServices() {
        services.saveAll(List.of(
                new ServiceItem("Street Cut", "Consultation, tailored cut and finish.", 45, new BigDecimal("28.00"), "#2EC4B6", 1),
                new ServiceItem("Skin Fade", "Skin-tight fade with a crisp shape-up.", 60, new BigDecimal("34.00"), "#E4007C", 2),
                new ServiceItem("Line-Up", "Clean edges, neck and detail work.", 25, new BigDecimal("18.00"), "#FF7A00", 3),
                new ServiceItem("Beard Sculpt", "Beard shaping, hot towel and line work.", 30, new BigDecimal("20.00"), "#7B5CFF", 4),
                new ServiceItem("Cut + Beard", "The full reset: haircut plus beard sculpt.", 75, new BigDecimal("45.00"), "#C6F432", 5)));
        log.info("Seeded services");
    }

    private void seedBarbers() {
        LocalTime ten = LocalTime.of(10, 0);
        LocalTime eleven = LocalTime.of(11, 0);
        LocalTime noon = LocalTime.of(12, 0);
        LocalTime five = LocalTime.of(17, 0);
        LocalTime six = LocalTime.of(18, 0);
        LocalTime seven = LocalTime.of(19, 0);
        LocalTime eight = LocalTime.of(20, 0);

        barbers.saveAll(List.of(
                barber("Jax", "The Fade Doctor", "Skin fades and razor-sharp shape-ups.", 1,
                        hours(ten, seven, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY)),
                barber("Melo", "Texture King", "Curls, crops and textured tops.", 2,
                        hours(eleven, eight, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY)),
                barber("Sol", "Old School", "Classic scissor cuts and hot-towel shaves.", 3,
                        concat(hours(ten, six, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY), hours(eleven, five, SUNDAY))),
                barber("Nia", "Detail Queen", "Line-ups, designs and beard sculpting.", 4,
                        concat(hours(ten, seven, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY), hours(eleven, five, SUNDAY))),
                barber("Cruz", "Night Shift", "Late appointments and bold colour work.", 5,
                        concat(hours(noon, eight, THURSDAY, FRIDAY, SATURDAY), hours(eleven, five, SUNDAY))),
                barber("Rook", "The New Wave", "Modern mullets, mohawks and freestyle.", 6,
                        hours(ten, seven, TUESDAY, WEDNESDAY, FRIDAY, SATURDAY))));
        log.info("Seeded barbers");
    }

    private void seedReviews() {
        Instant now = Instant.now();
        reviews.saveAll(List.of(
                new Review("Martin K.", 5, "Best skin fade in Plovdiv. Booked online in a minute.", true, now.minus(3, ChronoUnit.DAYS)),
                new Review("Georgi P.", 5, "Great vibe in Kapana, Jax knows exactly what he's doing.", true, now.minus(9, ChronoUnit.DAYS)),
                new Review("Alex D.", 4, "Sharp line-up, friendly crew. Will be back.", true, now.minus(20, ChronoUnit.DAYS))));
        log.info("Seeded reviews");
    }

    /** Creates the admin login if there is none. Refuses to start without a chosen password. */
    private void ensureAdmin() {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        if (adminPassword.isBlank()) {
            throw new IllegalStateException("No admin account exists yet. Set app.admin.password in "
                    + "src/main/resources/secrets.properties (see secrets.properties.example) and restart.");
        }
        users.save(new User(adminUsername, passwordEncoder.encode(adminPassword), Role.ADMIN, null));
        log.info("Created admin login '{}'", adminUsername);
    }

    private static Barber barber(String name, String nickname, String bio, int sortOrder, List<WorkingHours> weeklyHours) {
        Barber barber = new Barber(name, nickname, bio, null, sortOrder);
        barber.setWeeklyHours(weeklyHours);
        return barber;
    }

    private static List<WorkingHours> hours(LocalTime start, LocalTime end, DayOfWeek... days) {
        List<WorkingHours> list = new ArrayList<>();
        for (DayOfWeek day : days) {
            list.add(new WorkingHours(day, start, end));
        }
        return list;
    }

    private static List<WorkingHours> concat(List<WorkingHours> a, List<WorkingHours> b) {
        List<WorkingHours> list = new ArrayList<>(a);
        list.addAll(b);
        return list;
    }

}
