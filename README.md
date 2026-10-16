# Fade Street — Barbershop Booking Website

University project: a full-stack website for **Fade Street**, a (fictional) barbershop in Kapana, Plovdiv.
Customers book online **without an account**; barbers and the owner manage everything in a staff area.

## Features

**Customers**
- Browse services, barbers, reviews, gallery and opening hours
- Book in 4 steps: service → barber (or *first available*) → time (7 days at a glance) → details
- Get a booking code (e.g. `FS-7K3QXM`) on screen and, if an email is given, by email
- Find, view and cancel a booking with **booking code + phone number** (until 2 hours before)
- Leave a review (shown after approval) and send a message through the contact form

**Staff** (Phase 4, in progress): per-barber login for their own appointments and hours; one admin login for everything (bookings, services, barbers, reviews, messages, stats).

**Rules the server enforces**
- Every appointment is one 60-minute slot; every barber offers every service
- Bookable from 1 hour ahead up to 30 days ahead, within each barber's working hours
- No double booking — guaranteed by a unique database index, even for simultaneous clicks
- Max 2 upcoming bookings per phone number; 5 wrong code/phone attempts → 15-minute block
- Spam protection: max 3 reviews and 5 contact messages per visitor per hour
- Privacy: customer name, phone, email and notes are wiped 24 h after the appointment; contact messages are deleted after 90 days

## Tech stack

| Part | Technology |
|---|---|
| Frontend | React 19, TypeScript, Vite, Tailwind CSS, React Router (`client/`) |
| Backend | Java Spring Boot 4.1 (Web MVC, Data MongoDB, Security, Validation, Mail) (`server/`) |
| Database | MongoDB Atlas |
| Design | Figma Make prototype (*Fade Street*) |
| API docs | Swagger UI (springdoc-openapi) |

## Run it locally

### 1. Install
- **JDK 17 or newer** (developed with OpenJDK 27)
- **Node.js 20 or newer** (developed with Node 24)
- A free **MongoDB Atlas** cluster (or a local MongoDB)

### 2. Configure the server
Copy `server/src/main/resources/secrets.properties.example` to `secrets.properties` in the same folder and fill in:

```properties
# Atlas: Connect > Drivers > Java; add the database name "/barbershop" before the "?"
spring.mongodb.uri=mongodb+srv://USER:PASSWORD@CLUSTER.mongodb.net/barbershop?retryWrites=true&w=majority

# Password for the "admin" staff login (created on first start)
app.admin.password=choose-a-strong-password

# Optional: booking emails via a free Mailtrap "Email Testing" inbox (emails are skipped without this)
#spring.mail.host=sandbox.smtp.mailtrap.io
#spring.mail.port=2525
#spring.mail.username=...
#spring.mail.password=...
```

`secrets.properties` is git-ignored — never commit it. In Atlas, also allow your IP under *Network Access*.

### 3. Start both parts (two terminals)

```bash
cd server
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

```bash
cd client
npm install
npm run dev
```

Open **http://localhost:5173**. The API runs on http://localhost:8080 (Vite forwards `/api` to it), with interactive docs at **http://localhost:8080/swagger-ui.html**.

On the first start the server fills an empty database with the demo services, barbers, hours and reviews, and creates the `admin` login.

## Tests

```bash
cd server
./mvnw test
```

59 unit and integration tests cover availability, double booking (including the database index), the booking window, phone formats, the per-phone limit, lookup throttling, the cancellation cutoff, emails and the privacy clean-up jobs. Integration tests use a separate `barbershop_test` database on the same cluster, so they need the same `secrets.properties`, and they run with a fixed clock.

## Project structure

```
client/                 React app (pages, components, api.ts = the only place that calls the server)
server/
  config/               app setup, booking rules, demo data seeder, security, Mongo settings
  controller/           REST endpoints (/api/...)
  service/              booking logic: availability, bookings, emails, privacy jobs
  model/ repository/    MongoDB documents and data access
docs/figma-make-prompt  the frontend/backend contract the design was built against
PLAN.md                 working plan, phases and decisions log
```

## Credits
- Gallery photos from [Unsplash](https://unsplash.com) (Unsplash License), stored in `client/public/gallery/`
- Fonts: Inter and Oswald (SIL Open Font License), bundled via Fontsource
