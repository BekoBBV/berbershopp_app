# Barbershop Website — Working Plan

University project · 2 people (you + Claude) · target: ~1 week

## 1. Scope

**Customers (no accounts, no login)**
- Browse services & prices, barbers, gallery, reviews
- Book online: service → barber (or "any") → date → free time slot → name + phone (+ optional email)
- Get a **booking code** (e.g. `BK-7F3K2Q`) on screen (+ by email if given)
- **Manage booking** page: enter code + phone number → view / cancel (cutoff, e.g. 2 h before start)
- Leave a review, send a contact message

**Admin dashboard (only the owner/barbers log in)**
- Appointments: today / calendar view, filter by barber, mark done / no-show / cancel
- Manage services (name, duration, price), barbers (photo, bio), working hours & days off
- Moderate reviews, read contact messages
- Simple stats: bookings this week, revenue estimate, busiest barber

**Rules the backend enforces**
- No double booking: a slot is free only if it fits inside the barber's working hours and overlaps no active booking (checked inside a DB transaction)
- Slots generated from service duration (e.g. 15-min grid)
- Cancel only with matching code **and** phone

## 2. Tech stack

| Layer | Choice | Why |
|---|---|---|
| Design | **Figma** (design system + desktop 1440 / mobile 390) | Same workflow as your Bozhikov project |
| Frontend | **React + TypeScript + Vite + Tailwind CSS**, React Router | Same stack as your last Figma → code export |
| Backend | **Spring Boot 4.1, Java 17 target** (built and run with OpenJDK 27 in IntelliJ; Maven wrapper) — Spring Web, Spring Data MongoDB, Spring Security, Validation, Mail | Your choice |
| Database | **MongoDB** — Atlas free cluster (or local Community Server) | Your choice; Atlas needs no install |
| Admin auth | Spring Security, BCrypt password + JWT | Only admins log in |
| Email | Spring Mail → Mailtrap / Gmail SMTP test account | Booking confirmation with the code |
| Docs | springdoc-openapi (Swagger UI at `/swagger-ui.html`) | Nice to show in the presentation |
| Deploy (optional) | Frontend → Vercel, backend → Render (Docker), DB → Atlas | Or just run locally for the presentation |

**No double booking in MongoDB:** each booking stores the 15-min slots it occupies (`slots: [...]`). A **unique partial index** on `{barberId, slots}` (only where `status = "booked"`) makes MongoDB itself reject any overlapping booking, even if two people click "Book" at the same moment. No replica-set transactions needed.

## 3. Data model (MongoDB collections)

- `services` — name, description, durationMin, price, active
- `barbers` — name, bio, photoUrl, active, **workingHours** (embedded: weekday, start, end), **timeOff** (embedded: dates)
- `bookings` — **code** (unique), serviceId, barberId, startsAt, endsAt, **slots[]**, customerName, **phone**, email?, status (`booked` / `cancelled` / `done` / `no_show`), createdAt
- `Review` — name, rating 1–5, text, approved
- `Message` — name, email/phone, text, read
- `Admin` — email, passwordHash

## 4. API (sketch)

Public
- `GET /api/services`, `GET /api/barbers`, `GET /api/reviews`
- `GET /api/availability?serviceId&barberId&date` → free slots
- `POST /api/bookings` → `{ code }`
- `POST /api/bookings/lookup` `{ code, phone }` → booking
- `POST /api/bookings/cancel` `{ code, phone }`
- `POST /api/reviews`, `POST /api/messages`

Admin (`/api/admin/*`, JWT required)
- login / logout / me
- CRUD services, barbers, working hours, time off
- list / update bookings, moderate reviews, read messages, stats

## 5. Phases

| # | Phase | Day | Output |
|---|---|---|---|
| 0 | **Setup** — ✅ Node 24, git, Vite + React + Tailwind client, Spring Boot server, `/api/health` · ⏳ MongoDB (Atlas or local) | Day 1 | Both apps start, Spring connects to Mongo |
| 1 | **Figma design** — brand (name, logo, palette, type), design system, then pages | Day 1–2 | Figma file with components + all screens |
| 2 | **Backend core** — documents + repositories, seed data, availability service, booking/cancel endpoints, unique slot index, Swagger | Day 2–3 | API tested in Swagger/Postman |
| 3 | **Frontend public site** — layout, Home, Services, Barbers, Gallery, Booking flow, Manage booking, Contact | Day 3–5 | Customer side working end to end |
| 4 | **Admin dashboard** — login, appointments, CRUD, reviews/messages, stats | Day 5–6 | Owner side working |
| 5 | **Extras & polish** — email confirmations, reviews, responsive pass, loading/error states, validation | Day 6 | Feature-complete |
| 6 | **Testing, docs, deploy** — test key flows, README, screenshots, (optional) deploy, presentation notes | Day 7 | Submittable project |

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

## 7. Open decisions
- Barbershop name & visual vibe (classic/vintage, modern/minimal, dark/premium…)
- Language: English, Bulgarian, or both (toggle)?
- Deploy online, or local demo only?
