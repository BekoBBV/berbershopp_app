# Fade Street — Barbershop Booking Website

University project: a full-stack website for **Fade Street**, a (fictional) barbershop in Kapana, Plovdiv.
Customers book online **without an account**; barbers and the owner manage everything in a staff area.

## Features

**Customers**
- Browse services, barbers, reviews, gallery and opening hours
- Book in 4 steps: service → barber (or *first available*) → time (7 days at a glance) → details
- Get a booking code (e.g. `FS-7K3QXM`) on screen and, if an email is given, by email
- With an email: a reminder 24 hours before the appointment, with the code and the cancel link
- Find, view and cancel a booking with **booking code + phone number** (until 2 hours before)
- Leave a review (shown after approval) and send a message through the contact form

**Staff** (sign in at `/staff/login`)
- **Barbers** see their own bookings with the customer's contact details, mark them *Done* / *No-show* once they have started (finished ones show *Awaiting status*), cancel at any time (the customer gets an email), and set their weekly hours and one-off days off
- **Admin** sees every booking, weekly stats (bookings, no-shows, revenue from completed appointments, busiest barber), and manages services (hide / show), barbers (add, edit, deactivate — refused while they still have upcoming bookings), barber logins, reviews (approve / hide / delete) and contact messages
- Logins last 12 hours. 5 wrong passwords block a username for 5 minutes, and 10 failed sign-ins block a visitor for 15 minutes
- Working hours start on the full hour, so bookings always line up with them; available times never overlap a booking
- Changing hours never cancels bookings: upcoming bookings outside the new hours are listed as a warning until they are handled

**Polish**
- Works on phones (checked at 375 px on every page) and with the keyboard: skip link, visible focus, selected choices announced to screen readers, form errors linked to their fields
- Forms check your input as you go (same rules as the server) and every page has its own tab title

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

# Secret that signs staff login tokens: any random text of 32+ characters
app.jwt.secret=change-me-to-a-long-random-string-of-32-plus-characters

# Optional demo logins for all six barbers (jax, melo, sol, nia, cruz, rook) with this password
#app.demo.barber-password=choose-a-demo-password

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

On the first start the server fills an empty database with the demo services, barbers, hours and reviews, and creates the `admin` login (plus the demo barber logins if `app.demo.barber-password` is set). Staff sign in at **http://localhost:5173/staff/login**. In Swagger, sign in with `POST /api/auth/login` and paste the token under *Authorize* to try the staff endpoints.

### Or run it as one app

Build the site once, and Spring Boot serves it together with the API on one address:

```bash
cd client
npm run build          # creates client/dist
cd ../server
./mvnw spring-boot:run # Windows: mvnw.cmd spring-boot:run
```

Open **http://localhost:8080**. Maven copies `client/dist` into the server on every build (`./mvnw package` makes one runnable jar: `java -jar target/server-0.0.1-SNAPSHOT.jar`). Set `app.shop.website-url=http://localhost:8080` so the links in emails point there too. Without a client build the server simply runs as the API.

### Production mode

Start with the `prod` profile (`SPRING_PROFILES_ACTIVE=prod`) to turn off Swagger and the demo logins. Settings then come from environment variables instead of `secrets.properties`: `MONGODB_URI`, `APP_JWT_SECRET` (required, 32+ characters), `APP_ADMIN_PASSWORD`, `APP_SHOP_WEBSITE_URL` and optionally `SPRING_MAIL_*`. See `server/src/main/resources/application-prod.properties`. Behind a hosting proxy, also set `server.tomcat.remoteip.trusted-proxies` (see `application.properties`).

### Reset the demo data

Before a demo, start the server once with `--reset-demo`. It deletes **all** bookings, messages, reviews, logins, services and barbers, then fills the database again with the original demo data, the `admin` login and (if configured) the demo barber logins:

```bash
cd server
./mvnw spring-boot:run -Dspring-boot.run.arguments=--reset-demo
```

On Windows: `mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--reset-demo"`. The server keeps running afterwards; next time start it normally.

## Tests

```bash
cd server
./mvnw test
```

Stop a running `spring-boot:run` first: the test build replaces the class files, and the dev server's automatic restart can catch them half-built (it then answers every request with 401 until restarted).

109 unit and integration tests cover availability, double booking (including the database index), the booking window, phone formats, the per-phone limit, lookup throttling, the cancellation cutoff, emails and reminders, the privacy clean-up jobs, staff login and roles (token expiry, lockout, barbers limited to their own bookings), status changes, working hours, the admin catalog (deactivation guard, logins), stats and moderation. Integration tests use a separate `barbershop_test` database on the same cluster, so they need the same `secrets.properties`, and they run with a fixed clock.

The frontend has 17 unit tests for the form checks and date helpers:

```bash
cd client
npm test
```

GitHub Actions runs both on every push (`.github/workflows/ci.yml`), the server tests against a temporary MongoDB.

## Project structure

```
client/                 React app: pages/ (public site), pages/staff/ (staff + admin screens),
                        features/ (booking flow state, shared staff helpers), lib/api.ts (the only place that calls the server)
server/
  config/               app setup, booking rules, demo data seeder, security + login tokens, Mongo settings
  controller/           REST endpoints: public (/api/...), barber (/api/staff/...), admin (/api/admin/...)
  service/              booking logic: availability, bookings, emails, privacy jobs, staff login, schedules, stats
  model/ repository/    MongoDB documents and data access
docs/api.md             the API reference (every endpoint, type and error code)
docs/figma-make-prompt  the prompt the Figma Make design was built from (kept as a record)
PLAN.md                 working plan, phases and decisions log
```

## Credits
- Gallery photos from [Unsplash](https://unsplash.com) (Unsplash License), stored in `client/public/gallery/`
- Fonts: Inter and Oswald (SIL Open Font License), bundled via Fontsource
