# Fade Street — Barbershop Booking Website

University project: a full-stack website for **Fade Street**, a (fictional) barbershop in Kapana, Plovdiv.
Customers book online as a guest or with their own account; barbers and the owner manage everything in a staff area.

**Live:** https://fade-street.onrender.com (free hosting: after about 15 minutes without visitors the first page takes about a minute to load)

| Home | Booking: pick a time |
|---|---|
| ![Home page](docs/screenshots/home.png) | ![Booking, step 3](docs/screenshots/booking-time.png) |
| **Barber: today / upcoming** | **Admin: shop overview** |
| ![Barber dashboard](docs/screenshots/barber-dashboard.png) | ![Admin overview](docs/screenshots/admin-overview.png) |

<details>
<summary>More screenshots: services, gallery, shop hours, phone, staff sign-in, all bookings</summary>

![Services: each card's scissors spin on hover](docs/screenshots/home-services.png)

![Gallery of haircuts](docs/screenshots/home-gallery.jpg)

![The storefront and shop hours](docs/screenshots/home-visit.jpg)

<img src="docs/screenshots/home-mobile.png" alt="Home page on a phone" width="260"> <img src="docs/screenshots/staff-login.png" alt="Staff sign-in" width="560">

![All bookings (admin)](docs/screenshots/admin-bookings.png)
</details>

## Features

**Customers**
- Browse services, barbers, reviews, gallery and opening hours
- Book in 4 steps: service → barber (or *first available*) → time (7 days at a glance) → details
- Get a booking code (e.g. `FS-7K3QXM`) on screen and, if an email is given, by email
- With an email: a reminder 24 hours before the appointment, with the code and the cancel link
- Find, view and cancel a booking with **booking code + phone number** (until 2 hours before)
- Leave a review (shown after approval) and send a message through the contact form
- **Optional account** (*Sign in* in the menu): sign up with name, phone, email and password, then the booking form fills itself in and every booking made while signed in shows up in **My bookings** (upcoming and past), where it can be cancelled. Customers can change their password or delete their account there. Guests keep booking with code + phone

**Staff** (sign in at `/staff/login`)
- **Barbers** see their own bookings with the customer's contact details, mark them *Done* / *No-show* once they have started (finished ones show *Awaiting status*), cancel at any time (the customer gets an email), and set their weekly hours and one-off days off
- **Admin** sees every booking, weekly stats (bookings, no-shows, revenue from completed appointments, busiest barber), and manages services (add, edit, hide / show, delete — refused while they have upcoming bookings), barbers (add, edit, deactivate — refused while they still have upcoming bookings, delete — only if they never had a booking), barber logins, bookings (correct customer details, delete), reviews (approve / hide / edit / delete) and contact messages (read / unread / delete)
- **Users & rights** (`/admin/users`): every login with its role — guest (no login), customer, barber, admin — searchable by name, email or phone. The admin adds logins, changes roles, blocks / unblocks, sets new passwords and deletes logins; a change of role, barber or password signs that person out at once. The admin can't lock themselves out and there is always one active admin left
- Logins last 12 hours. 5 wrong passwords block a username on that device for 5 minutes (other devices can still sign in, so nobody can lock the admin out), 10 failed sign-ins block a visitor for 15 minutes, and 100 wrong passwords for one username from any devices block it for 15 minutes. Sign-up says when an email already has an account, at most 10 times per device per hour
- Working hours start on the full hour, so bookings always line up with them; available times never overlap a booking
- Changing hours never cancels bookings: upcoming bookings outside the new hours are listed as a warning until they are handled

**Lists** (every list view)
- Search plus at least two more filters, sorting and paging — done by MongoDB, the same way everywhere (`util/Paging.java` on the server, `ListToolbar` + `Pager` on the site)
- Access levels: guests see the plain lists on the home page; signed-in visitors (customers or staff) can search, sort and page them; staff and the admin get it on every staff list (bookings, services, barbers, reviews, messages), and customers in My bookings

**Polish**
- Works on phones (checked at 375 px on every page) and with the keyboard: skip link, visible focus, selected choices announced to screen readers, form errors linked to their fields
- Forms check your input as you go (same rules as the server) and every page has its own tab title

**Rules the server enforces**
- Every appointment is one 60-minute slot; every barber offers every service
- Bookable from 1 hour ahead up to 30 days ahead, within each barber's working hours
- No double booking — guaranteed by a unique database index, even for simultaneous clicks
- Max 2 upcoming bookings per phone number, and per customer account whatever phone numbers it uses (also when several bookings arrive at the same moment); 5 wrong code/phone attempts → 15-minute block
- Spam protection: max 3 reviews, 5 contact messages and 10 bookings per visitor per hour
- Visitors are told apart by IP address; a forwarded IP is only believed from this computer (the dev proxy), so nobody on the same network can fake one to dodge the limits. Every page also carries a Content-Security-Policy, so the browser runs only the site's own scripts
- Privacy: customer name, phone, email and notes are wiped from bookings 24 h after the appointment; contact messages are deleted after 90 days. Bookings made with an account stay in that customer's My bookings (their own history) until they delete the account (*Account settings* on My bookings), which removes their name, email, phone and password

## Tech stack

| Part | Technology |
|---|---|
| Frontend | React 19, TypeScript, Vite, Tailwind CSS, React Router (`client/`) |
| Backend | Java Spring Boot 4.1 (Web MVC, Data MongoDB, Security + JWT, Validation, Mail, Scheduling) (`server/`) |
| Database | MongoDB Atlas |
| Design | Figma Make prototype, then a full [Figma design file](https://www.figma.com/design/16UqZVoo4Ju8Sp5sACBgen) (desktop + mobile, clickable) |
| API docs | Swagger UI (springdoc-openapi) and [docs/api.md](docs/api.md) |
| Data model | [docs/database.md](docs/database.md): every collection with its fields, types, required fields and limits |
| Tests & CI | JUnit + Spring Boot Test, Vitest, GitHub Actions |

## How it fits together

```mermaid
flowchart LR
  subgraph Browser
    Site["React site<br/>public pages + staff area"]
  end
  subgraph Server["Spring Boot (port 8080)"]
    API["REST API /api/**<br/>public · /staff (barber) · /admin"]
    Sec["Security: JWT login,<br/>roles, rate limits"]
    Jobs["Scheduled jobs:<br/>reminders · privacy clean-up"]
  end
  DB[("MongoDB Atlas")]
  Mail["SMTP (e.g. Mailtrap)"]
  Site -- "JSON over HTTP(S)" --> Sec --> API
  API --> DB
  Jobs --> DB
  API -- "confirmation / cancellation" --> Mail
  Jobs -- "reminder 24 h before" --> Mail
```

In development Vite serves the site on port 5173 and forwards `/api` to Spring Boot; in the one-app mode Spring Boot serves both.

**Data (MongoDB collections)**

| Collection | Holds | Links |
|---|---|---|
| `services` | name, description, price, card label/colour, order, active | |
| `barbers` | profile, accent colour, weekly hours, date exceptions (days off), active | |
| `bookings` | code, service + price at booking time, barber, start/end, status, customer details (wiped after 24 h), reminder sent | → `services`, `barbers`, `users` (when booked with an account) |
| `users` | every login: username (customers: their email), BCrypt password hash, role (ADMIN / BARBER / USER), active, customer name / email / phone, sign-in stats | → `barbers` (one login per barber) |
| `reviews` | name, 1–5 stars, text, approved, date | |
| `messages` | contact form: name, email or phone, text, read, date (deleted after 90 days) | |

Double booking is impossible at database level: a unique index on *(barber, time slot)* only covers active bookings, so two simultaneous clicks on the same slot can never both succeed.

## Run it locally

**Quickest on Windows:** once `secrets.properties` is set up (step 2), double-click **`start.bat`**. It builds the site, starts the server as one app and opens http://localhost:8080 when it is ready; close the window to stop it. **`reset-demo.bat`** does the same with fresh demo data (it asks first, and only runs while the app is stopped).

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

# Optional demo logins for all six barbers (jax, melo, sol, nia, cruz, rook) and a demo customer
# (alex@example.com) with this password
#app.demo.barber-password=choose-a-demo-password

# Optional: booking emails via a free Mailtrap Email Sandbox inbox (emails are skipped without this)
#spring.mail.host=sandbox.smtp.mailtrap.io
#spring.mail.port=2525
#spring.mail.username=...
#spring.mail.password=...
```

`secrets.properties` is git-ignored — never commit it. In Atlas, also allow your IP under *Network Access*.

**Booking emails.** The server sends a confirmation when a customer gives an email, a cancellation email, and a reminder 24 hours before the appointment. A free [Mailtrap](https://mailtrap.io) Email Sandbox catches them all in one inbox without delivering anything to real people. Use only the values from Mailtrap itself (sandbox inbox > *Integration* > *SMTP*); no API key is needed:

- **Host:** accounts on Mailtrap's EU servers use `sandbox.smtp.eu.mailtrap.io` instead of `sandbox.smtp.mailtrap.io`. A wrong host or password shows up in the server log as `Could not send email … Authentication failed`.
- **Port:** keep `2525`. Render's free plan blocks the usual mail ports 25, 465 and 587.
- **Speed limit:** the free sandbox refuses emails sent seconds apart (`Too many emails per second`). When demoing, leave about 10 seconds between a booking and its cancellation.

The server log shows `Sent email "…"` for every email that went out.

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

### Sign in to the staff area

Go to **/staff/login** (or the *Staff* link in the menu):

| Who | Username | Password |
|---|---|---|
| Admin (owner) | `admin` | `app.admin.password` from `secrets.properties` |
| Barbers (demo) | `jax`, `melo`, `sol`, `nia`, `cruz`, `rook` | `app.demo.barber-password` from `secrets.properties` |

The admin can also create or reset a barber's login under *Barbers*.

Customers sign in at **/account/sign-in** (*Sign in* in the menu) with their email, or create an account at /account/register. With demo logins turned on there is also a demo customer, `alex@example.com`, with the same demo password.

### Or run it as one app

Build the site once, and Spring Boot serves it together with the API on one address:

```bash
cd client
npm run build          # creates client/dist
cd ../server
./mvnw spring-boot:run # Windows: mvnw.cmd spring-boot:run
```

Open **http://localhost:8080**. Maven copies `client/dist` into the server on every build (`./mvnw package` makes one runnable jar: `java -jar target/server-0.0.1-SNAPSHOT.jar`; the jar never contains `secrets.properties`, so put that file next to the jar or use the environment variables from *Production mode*). Set `app.shop.website-url=http://localhost:8080` so the links in emails point there too. Without a client build the server simply runs as the API.

### Production mode

Start with the `prod` profile (`SPRING_PROFILES_ACTIVE=prod`) to turn off Swagger and the demo logins. Settings then come from environment variables instead of `secrets.properties`: `MONGODB_URI`, `APP_JWT_SECRET` (required, 32+ characters), `APP_ADMIN_PASSWORD`, `APP_SHOP_WEBSITE_URL` and optionally `SPRING_MAIL_*`. A password reset by the admin signs that person out everywhere at once. See `server/src/main/resources/application-prod.properties`. Behind a hosting proxy, tell the server which proxy to trust and which header carries the visitor's address (`server.tomcat.remoteip.internal-proxies` / `remote-ip-header`, see `application.properties` and `render.yaml`), otherwise every visitor looks like the proxy and they all share one set of limits.

### Put it online (Render)

The `Dockerfile` builds the website and the server into one image, and `render.yaml` describes the service. On [Render](https://render.com): *New > Blueprint*, pick this repository, then fill in `MONGODB_URI`, `APP_ADMIN_PASSWORD` and `APP_SHOP_WEBSITE_URL` (the address Render gives, e.g. `https://fade-street.onrender.com`). The token secret is generated by Render. Every push to `main` deploys again. Use the database name `barbershop_live` in `MONGODB_URI` (without a name MongoDB quietly uses `test`), ideally with its own Atlas database user that can only read and write that database. In MongoDB Atlas, *Network Access* must allow Render's servers (Render shows them under *Connect > Outbound*). Render runs behind Cloudflare, so `render.yaml` makes the server read each visitor's address from Cloudflare's `CF-Connecting-IP` header, which visitors can't fake. The free plan sleeps after about 15 minutes without visitors, so the first visit then takes about a minute. For booking emails, add `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` (`2525`), `SPRING_MAIL_USERNAME` and `SPRING_MAIL_PASSWORD` under *Environment* (see *Booking emails* above).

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

150 server tests and 20 website tests, all green. The backend unit and integration tests cover availability, double booking (including the database index), the booking window, phone formats, the per-phone and per-account limits (also for simultaneous bookings), lookup throttling, the cancellation cutoff, emails and reminders, the privacy clean-up jobs, staff login and roles (token expiry, lockout, barbers limited to their own bookings), customer accounts (sign-up, one account per email, My bookings, cancelling only your own bookings, sign-up limit), paging / sorting / search on every list (who may search, filters, sort order, bad parameters), users & rights (every kind of login, role and barber changes signing people out, blocking, password resets, the admin can't lock themselves out, a re-used email never inheriting old sign-ins), create / read / update / delete on every collection with its guards, the website's field limits matching the server's (`LimitsSyncTest`), status changes, working hours, the admin catalog (deactivation guard, the active switch keeping a barber's hours, logins staying blocked after a reset, the barber picker list), stats and moderation. Integration tests use a separate `barbershop_test` database on the same cluster, so they need the same `secrets.properties`, and they run with a fixed clock.

The frontend has unit tests for the form checks and date helpers:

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
docs/database.md        the collections, their fields and rules
start.bat               Windows: build the site, start the app, open the browser
reset-demo.bat          Windows: the same with fresh demo data
Dockerfile, render.yaml hosting: one image with site + server, and the Render setup
```

## Credits
- Gallery photos from [Unsplash](https://unsplash.com) (Unsplash License) and one by the project author, stored in `client/public/gallery/`; the storefront image is the project author's own
- Fonts: Inter and Oswald (SIL Open Font License), bundled via Fontsource
