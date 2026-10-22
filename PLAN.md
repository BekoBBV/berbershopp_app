# Barbershop Website — Working Plan

University project · 2 people (you + Claude) · target: ~1 week

## 1. Scope

**Customers (no accounts, no login)**
- Browse services & prices, barbers, gallery, reviews
- Book online: service → barber (or "any") → time (7 days at a glance) → name + phone (+ optional email, notes)
- Get a **booking code** (e.g. `FS-7K3QXM`) on screen (+ confirmation email if an address is given)
- **Manage booking** page: enter code + phone number → view / cancel (cutoff, e.g. 2 h before start)
- Leave a review, send a contact message

**Staff area (only staff log in): two roles**
- **Barber** (one login per barber): sees and manages **only their own** appointments (mark done / no-show / cancel), and their own working hours & days off
- **Admin** (the owner, one account): sees **everything**
  - All appointments: today / calendar view, filter by barber
  - Manage services (name, duration, price), barbers (photo, bio, login), everyone's hours & days off
  - Moderate reviews, read contact messages
  - Simple stats: bookings this week, revenue estimate, busiest barber

**Rules the backend enforces**
- No double booking: a slot is free only if it fits inside the barber's working hours and overlaps no active booking (unique slot index in MongoDB)
- Every appointment is one fixed 60-min slot, counted from each barber's start time
- Cancel only with matching code **and** phone
- Barbers can only access their own bookings (checked on the server, not just hidden in the UI)
- **Customer data is not kept after the appointment** (see §8 Data retention)

## 2. Tech stack

| Layer | Choice | Why |
|---|---|---|
| Design | **Fade Street** (Plovdiv street/Y2K style). Figma Make prototype = source for frontend look & code; plus a **classic Figma design file** (design system + desktop 1440 / mobile 390) built to match it | Polished, presentable design deliverable |
| Frontend | **React + TypeScript + Vite + Tailwind CSS**, React Router | Same stack as your last Figma → code export |
| Backend | **Spring Boot 4.1, Java 17 target** (built and run with OpenJDK 27 in IntelliJ; Maven wrapper) — Spring Web, Spring Data MongoDB, Spring Security, Validation, Mail | Your choice |
| Database | **MongoDB** — Atlas free cluster (or local Community Server) | Your choice; Atlas needs no install |
| Admin auth | Spring Security, BCrypt password + JWT | Only admins log in |
| Email | Spring Mail → Mailtrap / Gmail SMTP test account | Booking confirmation with the code |
| Docs | springdoc-openapi (Swagger UI at `/swagger-ui.html`) | Nice to show in the presentation |
| Deploy (optional) | Frontend → Vercel, backend → Render (Docker), DB → Atlas | Or just run locally for the presentation |

**No double booking in MongoDB:** each booking stores the slot(s) it occupies (`slots: [...]`, one 60-min slot today). A **unique partial index** on `{barberId, slots}` (only where `status = "booked"`) makes MongoDB itself reject any overlapping booking, even if two people click "Book" at the same moment. No replica-set transactions needed.

## 3. Data model (MongoDB collections)

- `services` — name, description, durationMin, price (€), color (for the Make cards), active
- `barbers` — name, nickname, bio, photoUrl, active, **weeklyHours** (embedded: weekday, start, end), **exceptions** (embedded: date, closed or custom hours)
- `bookings` — **code** (unique), serviceId, barberId, startsAt, endsAt, **slots[]**, **priceAtBooking**, status (`BOOKED` / `CANCELLED` / `DONE` / `NO_SHOW`), customerName, **phone** (normalised), email?, notes?, anonymized, createdAt
- `users` — username, passwordHash, **role** (`ADMIN` / `BARBER`), barberId (for barbers), active
- `reviews` — name, rating 1–5, text, approved
- `messages` — name, contact, text, read

### Booking rules (agreed)
| Rule | Value |
|---|---|
| Booking code | `FS-` + 6 chars, no look-alikes (0/O, 1/I/L), e.g. `FS-7K3QXM` |
| Lookup / cancel brute-force limit | ~5 failed code+phone attempts per 15 min per IP |
| Online cancellation cutoff | **2 hours** before start |
| Booking window | from **1 hour** from now up to **30 days** ahead |
| Appointment length | one fixed **60-min** slot for every service |
| "Any barber" | shows free times across all barbers; server assigns a free one |
| Per-phone limit | max **2 upcoming** bookings per phone number (anti-flooding) |
| Phone numbers | normalised to E.164, Bulgarian default (`0888 123 456` → `+359888123456`) |
| Data retention | hourly job anonymises name/phone/email/notes 24 h after the appointment ends; contact messages deleted after 90 days |
| Staff accounts | admin auto-created on first start (password from secrets file); admin creates barber logins and resets passwords; no "forgot password" emails |

## 4. API (sketch)

Public
- `GET /api/services`, `GET /api/barbers`, `GET /api/reviews`
- `GET /api/availability?serviceId&barberId|any&date` → free slots
- `POST /api/bookings` → `{ code, ...summary }`
- `POST /api/bookings/lookup` `{ code, phone }` → booking
- `POST /api/bookings/cancel` `{ code, phone }`
- `POST /api/reviews`, `POST /api/messages`

Staff (`/api/staff/*`, JWT required)
- `POST /api/auth/login`, `GET /api/auth/me`
- **BARBER and ADMIN:** own bookings (list, mark done / no-show / cancel), own hours & exceptions
- **ADMIN only** (`/api/admin/*`): all bookings, CRUD services, barbers, users; everyone's hours; moderate reviews; messages; stats

## 5. Phases

| # | Phase | Day | Output |
|---|---|---|---|
| 0 | **Setup** — ✅ Node 24, git, Vite + React + Tailwind client, Spring Boot server, `/api/health` · ✅ MongoDB Atlas connected | Day 1 | Both apps start, Spring connects to Mongo |
| 1 | ✅ **Figma design** (https://www.figma.com/design/16UqZVoo4Ju8Sp5sACBgen) — brand (name, logo, palette, type), design system, then pages | Day 1–2 | Figma file with components + all screens |
| 2 | ✅ **Backend core** — documents + repositories, seed data, availability service, booking/cancel endpoints, unique slot index, Swagger | Day 2–3 | API tested in Swagger/Postman |
| 3 | ✅ **Frontend public site** — layout, Home, Services, Barbers, Gallery, Booking flow, Manage booking, Contact | Day 3–5 | Customer side working end to end |
| 4 | ✅ **Staff & admin area** — JWT login (barber / admin roles), own bookings + status, hours & days off, all bookings, services, barbers + logins, reviews/messages, weekly stats, demo logins | Day 5–6 | Owner side working |
| 5 | ✅ **Extras & polish** — reminder email, hours/booking clash warning, login limits, staff screens split, accessibility, phone pass, page titles, inline form checks | Day 6 | Feature-complete |
| 6 | ✅ **Testing, docs, polish** — GitHub Actions CI, frontend unit tests, --reset-demo, one-app mode, prod profile, final README with screenshots, demo script (deploy left out for now) | Day 7 | Submittable project |
| 7 | **Course requirements** — 7.1 ✅ customer accounts (USER role, sign up / sign in with email, My bookings, guest booking kept) · 7.2 ✅ paging, sorting, search on every list · 7.3 ✅ admin users & rights page · 7.4 ✅ full CRUD · 7.5 ✅ field rules in the app (no database changes), limits test, docs/database.md · 7.6 course repo + README | — | Meets the coursework rules |

### Figma screens (Phase 1)
Desktop + mobile: Home · Services & Prices · Barbers · Gallery · Book (4 steps + confirmation) · Manage booking · Contact
Admin (desktop only): Login · Appointments · Services · Barbers & Hours · Reviews/Messages

## 6. Folder structure

```
ProjectBarberShop/
  PLAN.md
  client/   React + Vite + Tailwind
  server/   Spring Boot (Maven) — controller / service / repository / model / dto / security / config
  docs/     screenshots, report material
```

## 7. Open decisions (resolved)
- ~~Name & vibe~~ → Fade Street, Plovdiv street/Y2K style
- ~~Language~~ → English (Fade Street design)
- ~~Deploy~~ → local demo only for now

## 8. Decisions log
- **Design:** Fade Street style from the user's Figma Make file (https://www.figma.com/make/fbBG9cgnJ3Na3vb8Gtxp5K). User is still tweaking it; afterwards we reuse its frontend and connect it to our Spring API (its Supabase backend is dropped). A classic Figma design file is made to match.
- **Cancelling:** booking code + phone number (not Make's secret-link approach).
- **Staff logins:** one per barber (own appointments only) + one admin (everything).
- **Data retention:** **anonymise, don't delete.** A scheduled Spring job (hourly) wipes the customer's name, phone and email **24 h after the appointment ends**; the booking itself (service, barber, time, price, status) stays so admin stats keep working. The 24 h gives barbers time to mark done / no-show.
- **Anti-flooding:** max 2 upcoming bookings per phone number (no per-IP booking limit for now). Tech-debt review 2026-10-15: remaining items scheduled — staff auth & "awaiting status" for past bookings (Phase 4); forward-headers for deploy, README, CI, hide Swagger in prod (Phase 6).
- **Fixed appointment length (2026-10-15):** services have no duration; every booking is one fixed slot (proposed 60 min, configurable). Backend to change before Phase 3: drop `durationMin` from services, slot grid = appointment length. Frontend keeps the current Fade Street design exactly (prompt: docs/figma-make-prompt.md).
- **All barbers do all services (2026-10-15):** no barber↔service mapping.
- **Review 2 decisions (2026-10-15):** keep the email field and send real **confirmation emails** (SMTP via secrets, skipped if not configured); contact messages are **deleted automatically after 90 days**; build a **classic Figma design file (desktop + mobile, interactive prototype)** matching the coded site; **local demo only** for now (no deployment), so gallery images and fonts are self-hosted.
- **Spam limits (2026-10-16):** max 3 reviews and 5 contact messages per visitor (IP) per hour (`app.limits.*`). Visitor IP comes from X-Forwarded-For only via a trusted local/internal proxy (`server.forward-headers-strategy=native`; Vite proxy sends it with `xfwd`).
- **Phase 4 decisions (2026-10-16):** staff log in with username + password → JWT (12 h); 5 wrong passwords per username per 15 min → 15 min block; passwords ≥ 8 chars (BCrypt). BARBER sees/edits only own bookings (Done / No-show / Cancel anytime) and own hours + exceptions; ADMIN does everything incl. services, barbers + their logins, reviews, messages, stats. Past BOOKED = "awaiting status", revenue counts DONE only. Barbers can't be deactivated while they have upcoming bookings. Services/barbers are hidden/deactivated, never hard-deleted; reviews/messages can be deleted. Public barber data includes one-off days off so the booking page can say "Day off". Demo logins for all 6 barbers with a shared demo password from secrets.properties.
- **Tech-debt review 2026-10-17:** quick fixes done (status-only writes, one login per barber, stable test codes, API reference in docs/api.md, error-code sync test, lint clean). Agreed for Phase 5: saving hours that clash with upcoming bookings **warns and still saves** (lists the affected bookings); login limits become **max 10 failed logins per visitor per 15 min** plus the per-username block (5 tries, **5 min**); demo password never set outside the demo; split Staff.tsx into barber/admin files. Phase 6: CI, hide Swagger in prod, frontend smoke tests, deploy config.
- **Phase 5 scope (2026-10-19):** A1 hours/booking clash warning (warn + save), A2 login limits, A3 split Staff.tsx; reminder email 24 h before the appointment (with booking code + cancel link); accessibility pass, phone-width pass of the public site, page titles/meta, friendlier inline form checks. Not doing: .ics calendar button, changing a booking time, barber photos.
