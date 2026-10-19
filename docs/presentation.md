# Fade Street — demo script and talking points

About 8–10 minutes of demo, then questions. Times in brackets are rough targets.

## Before you present (the day before and 15 minutes before)

- [ ] **Reset the data:** double-click `reset-demo.bat` (or `cd server` → `./mvnw spring-boot:run -Dspring-boot.run.arguments=--reset-demo`). It starts the app with fresh data — keep it running for the demo.
- [ ] **Start the app** (if it isn't running): double-click `start.bat` / the *Fade Street* Desktop shortcut → http://localhost:8080. Or by hand:
  - one app: `cd client && npm run build`, then `cd ../server && ./mvnw spring-boot:run` → http://localhost:8080
  - or two terminals: `./mvnw spring-boot:run` in `server`, `npm run dev` in `client` → http://localhost:5173
- [ ] **Atlas:** your current IP is allowed under *Network Access* (new Wi-Fi = new IP!).
- [ ] **Mailtrap** inbox open in a tab, if email is configured, to show the confirmation email live.
- [ ] Browser tabs ready: the site, a **private window** for the staff area, Swagger (http://localhost:8080/swagger-ui.html), the Figma file.
- [ ] Know the passwords: `admin` → `app.admin.password`, barbers (`nia`, `jax`…) → `app.demo.barber-password` (both in `secrets.properties`).
- [ ] Zoom the browser to 110–125 % so the room can read it.

## The demo

### 1. The idea (30 s)
"Fade Street is a booking site for a barbershop. Customers book in under a minute **without an account**: they keep a booking code and use their phone number to manage it. Barbers and the owner have their own staff area."

### 2. Customer books a chair (2 min)
1. Home page: scroll briefly (services, barbers, reviews, gallery, opening hours).
2. **Book your chair** → choose **Skin Fade** → choose **Nia** (or *First available*).
3. Time step: point out "seven days at a glance", *Closed* on Mondays, *Day off* labels.
4. Pick a time → details: type a wrong phone (`12`) and leave the field — the form explains the problem right away. Fix it, add your email, tick the box, **Confirm booking**.
5. Confirmation page: the **booking code**. If Mailtrap is on, show the email that just arrived.

### 3. Customer manages the booking (1 min)
1. **Manage booking** → enter the code and phone → the booking is shown.
2. Mention: wrong code/phone 5 times → blocked 15 minutes; online cancelling closes 2 hours before. **Only mention it — don't demonstrate it:** on one computer every visitor is the same, so after 5 wrong tries your own next lookup would be blocked too (restarting the app clears it).
3. (Optional) Cancel it — or keep it for the barber part.

### 4. Barber's view (1.5 min) — in the private window
1. `/staff/login` → sign in as **nia**.
2. *Today / upcoming*: the new booking with the customer's contact details; *Awaiting status* for finished appointments → click **Done**.
3. **My hours**: add a **day off** on the date of the booking → save → the warning "1 booking outside these hours" appears (hours are saved, the booking is not silently lost).
4. Back on the booking page (customer tab), that date now says **Day off**.

### 5. Owner's view (2 min)
1. Sign out, sign in as **admin**.
2. **Overview**: bookings, revenue (only completed appointments count), no-shows, busiest barber, per barber; switch weeks.
3. **All bookings**: filter by barber/status/dates.
4. **Barbers**: try to **deactivate** Nia → refused because she has upcoming bookings. Show *Reset login* (create or change a barber's password).
5. **Services**: hide a service → it disappears from the booking page; show it again.
6. **Reviews**: approve a pending review → it appears on the home page.

### 6. Under the hood (1–2 min)
- Swagger UI: the documented API.
- `docs/api.md`, the test run (`./mvnw test` — over 100 backend tests; `npm test` — the frontend unit tests), the green GitHub Actions run.
- The Figma file: design system + desktop and mobile screens, clickable prototype.

## Talking points

**Architecture** — React + TypeScript single-page app, Spring Boot REST API, MongoDB Atlas. The frontend talks to the server through one file (`client/src/lib/api.ts`); every endpoint, type and error code is documented in `docs/api.md`. In production Spring Boot serves the built site too: one app, one address.

**No double booking, even with simultaneous clicks** — checking "is it free?" and then saving is not enough when two people click at the same moment. Each booking stores its time slot, and a **unique database index on (barber, slot)** that only covers active bookings makes MongoDB itself reject the second one. The server then tries the next free barber ("first available") or tells the customer the time was just taken. Working hours start on the full hour, so bookings always line up with the slots.

**No customer accounts, still safe** — a random booking code (no look-alike characters such as 0/O, 1/I) plus the phone number. Wrong answers look the same whether the code exists or not, and 5 failures block the visitor for 15 minutes. One phone number can hold at most 2 upcoming bookings, so nobody can reserve the whole week.

**Privacy (GDPR thinking)** — the shop only needs customer details until the appointment is over: an hourly job wipes name, phone, email and notes **24 hours after** each appointment; the booking itself stays for the statistics. Contact messages are deleted after 90 days. Secrets (database, passwords) are never in git.

**Staff security** — passwords stored as BCrypt hashes; sign-in returns a JWT valid for 12 hours; two roles (barber sees only their own bookings, admin sees everything). Guessing is slowed down: 5 wrong passwords block a username for 5 minutes, 10 failed sign-ins block a device for 15 minutes. A deactivated barber's existing token stops working immediately.

**Reliability details** — status changes only write the status (and only if nobody changed the booking meanwhile), so a change can never undo the privacy clean-up; reminders are claimed before sending so nobody gets two, and a failed email is retried.

**Emails** — confirmation with the code, cancellation notice, and a reminder 24 hours before. Sent in the background, so a slow mail server never slows down booking.

**Quality** — over 100 backend tests (availability, double booking, rules, emails, privacy jobs, login and roles, admin features) running against a separate test database with a fixed clock; frontend unit tests; lint and type checks; GitHub Actions runs everything on each push. Checked on phones (375 px) and with the keyboard and screen-reader basics (skip link, labels, announced selections).

## Likely questions

- **Why MongoDB?** The data is document-shaped (a barber with weekly hours and exceptions, a booking with its slot list), the free Atlas tier is easy to share, and the unique index gives the double-booking guarantee without transactions.
- **Why no customer login?** Fewer steps means more bookings; the code + phone pair is enough to manage one appointment, and it means we store less personal data.
- **What if two people click the same time?** The database index lets exactly one succeed; the other gets "Sorry, that time was just taken" (or the next free barber when they chose *First available*).
- **What happens to bookings when a barber takes a day off?** The hours are saved, existing bookings stay, and a warning lists them until the barber or owner cancels them (the customer gets an email).
- **How would it scale?** The API is stateless (JWT), so more servers can run side by side; the rate limits are in memory today and would move to a shared store (e.g. Redis) at that point.
- **What would you add next?** Changing a booking's time online, barber photos, SMS reminders, an `.ics` calendar link.

## If something goes wrong

| Problem | Fix |
|---|---|
| Server can't reach the database | Atlas → *Network Access* → add current IP; restart the server |
| Every staff page says "sign in again" / 401 everywhere | Restart `spring-boot:run` (happens if tests ran while it was running) |
| "Too many failed sign-ins" | Wait, or restart the server (limits are in memory) |
| A slot you wanted is gone | It was booked during rehearsal — run `--reset-demo` before presenting |
| No email arrives | Emails are optional; show the confirmation page and code instead |
| Wi-Fi is down | Everything runs locally except Atlas — have the screenshots in `docs/screenshots` as a backup |
