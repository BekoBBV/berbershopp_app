# Prompt for Figma Make: Fade Street redesign

> **Kept as a record of how the design was made.** The API has grown since (staff area, error codes, stats). The current reference is [api.md](api.md).

> Copy everything below the line into Figma Make. It describes what the design must contain so it plugs straight into our Spring Boot + MongoDB backend.
> Edit anything in **[brackets]** first (your own content choices).

---

Update the Fade Street barbershop website. **Do not redesign anything.** Keep every existing screen, layout, component, colour, font, spacing and animation exactly as it is now (dark ink background, acid-lime accent, Oswald + Inter, MiniDisc service cards, spray-can-cap barber avatars, graffiti backdrop). This includes everything added recently: the graffiti FS logo in the Shop Hours panel, the booking-summary disc that takes the selected service's colour palette (Street Cut blue, etc.), the spray-paint animated confirmation page with its receipt and copyable code, and the "Find your booking" page at `/cancel` linked from the header, footer and confirmation. Only make the changes listed below. **New screens must be built from the existing components and CSS classes** so they look like they were always part of the site. The real backend is a separate Spring Boot REST API, so **this project is frontend only**.

## 0. Hard rules

- **No Supabase** and no other backend. Remove `@supabase/supabase-js`, the `supabase/` folder and `utils/supabase/`. Do not add Firebase, Stripe or email services either.
- **All data goes through one file, `src/lib/api.ts`**, which for now returns **mock data** (with a ~300 ms delay). The mock must use **exactly the URLs, request bodies and JSON shapes in section 3**, so we can later replace the mock with real `fetch` calls without touching any page.
- Put all TypeScript types for the API in **`src/lib/types.ts`**, matching section 3 field for field.
- **Pages never import static catalog data.** Services, barbers, reviews and opening hours are loaded through `api.ts`. Only fixed shop info (address, phone, email) may live in a constant.
- No customer accounts and no secret email links. Customers manage a booking with **booking code + phone number**.
- Language English, currency **EUR** (e.g. "€28"), timezone **Europe/Sofia**, **24-hour** times, dates like "Tue 20 Oct".
- Every screen needs a **desktop (1440px)** and **mobile (390px)** layout, plus **loading, empty and error states**.
- **Every barber offers every service.** Remove `serviceIds` and any filtering of barbers by service.
- **Services have no duration.** Every appointment takes the same fixed slot of **[60] minutes**, whatever the service. Remove all "xx min" text from service cards, the booking summary and anywhere else.
- Compress the logo image(s) in `public/` (the graffiti logo was 2.4 MB) to WebP or PNG **under 200 KB each**, without visible quality loss.
- **Booking codes** look like `FS-7K3QXM`: "FS-" plus 6 characters from `ABCDEFGHJKMNPQRSTUVWXYZ23456789` (no 0/O/1/I/L). Replace the current 4-digit `FS-2044` format everywhere, including the mock. Call it **"Booking code"** in the UI, not "cancellation code".

## 1. Shop content

- Name: Fade Street. Address: [14 Neon Alley, Kapana, Plovdiv 4000]. Phone: [+359 32 555 014]. Email: [hello@fadestreet.demo]
- Shop opening hours: [Mon closed · Tue–Fri 10:00–20:00 · Sat 09:00–19:00 · Sun 10:00–17:00]
- Services (name · price · label): [Street Cut €28 MD 01 · Skin Fade €34 MD 02 · Line-Up €18 MD 03 · Beard Sculpt €22 MD 04 · Cut + Beard €46 MD 05]
- Appointment length: every booking is one slot of [60] minutes.
- Barbers: [keep the six barbers, each with handle, specialty, bio, accent colour and their own weekly hours. Each barber works the shop hours minus one personal day off].
- Barber accent colours: `red`, `orange`, `yellow`, `green`, `cyan`, `purple`.
- Service colours: **keep the current service palettes** exactly as they are (Street Cut blue, Skin Fade orange/pink/yellow, Line-Up yellow/green, Beard Sculpt green/cyan, Cut + Beard cyan/purple). Give each palette a short key (e.g. `blue`, `sunset`, `lime`, `mint`, `violet`) and store that key on the service as `palette`, so the card and summary disc pick their colours from it.

## 2. Screens

### Public site
1. **Home**: hero, services ("The cut list"), barbers ("Meet the crew", each with "Book with …"), how-it-works steps, **reviews section** (average rating, count, latest approved reviews, and a "Leave a review" form with name, 1–5 stars and text; after sending show "Thanks! Your review will appear after approval."), **[gallery section: grid of 6–9 photos]**, visit section with shop hours, **contact form** (name, email-or-phone, message; success state "Message sent"), footer with "Staff login" and "Manage booking" links.
2. **Booking, step 1, Service**: choose one service.
3. **Booking, step 2, Barber**: "First available" plus all active barbers (every barber offers every service).
4. **Booking, step 3, Time**: shows **7 days at once** (loaded in one call), one button per [60]-minute slot, times grouped per day, days with no times show "Fully booked".
5. **Booking, step 4, Details**: full name (required), phone (required), email (**optional**, for confirmation), notes (optional, max 300 chars, "Anything your barber should know?"), a checkbox "I understand I can cancel online up to **2 hours** before; payment is at the shop". Show field errors returned by the API under each field.
   - If booking fails with **409** (time just taken), show the message and a button back to step 3.
   - If it fails with 409 "already has 2 upcoming bookings", show that message with a link to Manage booking.
6. **Confirmation** (keep the current animated page and receipt): show the **booking code** prominently and copyable (e.g. `FS-7K3QXM`), with the text "Save this code. You'll need it **together with your phone number** to view or cancel your booking. Online cancellation is free until **2 hours** before." Buttons: "Manage booking" (opens `/cancel` with the code pre-filled) and "Back to Fade Street".
7. **Find your booking** (keep the current `/cancel` page and its look): the form needs **two fields: "Booking code" and "Phone number"** (any format, e.g. "0888 123 456"). Update the help text to: "Enter your booking code and the phone number you booked with. Codes start with FS- and aren't case-sensitive. Online cancellation is free until 2 hours before the appointment." After lookup show the booking card (status badge, date and time, service with barber, price, location). If `cancellable` is true show "Cancel appointment" with a confirm step. If false and status is BOOKED, show "Online cancellation has closed (2 hours before). Please call the shop: [phone]". Errors: 404 → "No booking found for this code and phone number"; 429 → "Too many attempts. Try again in 15 minutes."
8. **404 page** (keep "Wrong street.").

### Staff area (one login screen, two roles)
9. **Staff login** (`/staff/login`): **username + password** (not email).
10. **Barber dashboard** (role BARBER, sees only their own data):
    - **Today / upcoming**: list of their bookings with customer name, phone, service, time and notes. Actions: **Done**, **No-show**, **Cancel**.
    - **Awaiting status**: past bookings still `BOOKED` (the barber must mark them Done or No-show).
    - **My hours**: weekly hours per day (on/off, start, end) plus **date exceptions** (day off, or custom hours on a date, with a note).
    - Bookings older than 24 h show "Customer details removed" instead of name and phone (privacy rule).
11. **Admin dashboard** (role ADMIN, sees everything), with a sidebar:
    - **Overview / stats**: bookings this week, revenue (from DONE bookings), no-shows, busiest barber, a small per-barber table.
    - **All bookings**: filter by barber, status and date range, same actions as barbers.
    - **Services**: list, add, edit (name, description, price, label, colour palette picked from the existing palettes), hide/show.
    - **Barbers**: list, add, edit (name, handle, specialty, bio, photo URL, accent, weekly hours, exceptions), deactivate, and **create or reset their login** (username + password).
    - **Reviews**: pending and approved lists, approve, delete.
    - **Messages**: contact-form inbox, mark read.

## 3. API contract (mock it exactly like this)

Base path `/api`. Dates are `YYYY-MM-DD`, times `HH:mm` (shop time), `startsAt`/`endsAt` are ISO UTC instants. Prices are numbers in EUR.

**Errors** always look like:
```json
{ "status": 409, "title": "Conflict", "detail": "Sorry, that time was just taken. Please pick another time.", "errors": { "phone": "must not be blank" } }
```
(`errors` only on 400 validation errors). Show `detail` to the user.

### Public
| Method & path | Body / query | Response |
|---|---|---|
| `GET /services` | | `Service[]` |
| `GET /barbers` | | `Barber[]` |
| `GET /reviews` | | `{ averageRating: number, count: number, reviews: Review[] }` |
| `POST /reviews` | `{ name, rating, text }` | `201` (pending approval) |
| `POST /messages` | `{ name, contact, text }` | `201` |
| `GET /availability` | `?serviceId=…&barberId=…(omit for first available)&from=2026-10-20&days=7` | `{ serviceId, barberId: string \| null, days: [{ date, slots: [{ time: "10:00", startsAt, freeBarbers: 3 }] }] }` |
| `POST /bookings` | `{ serviceId, barberId: string \| null, date, time, customerName, phone, email: string \| null, notes: string \| null }` | `201 Booking` |
| `POST /bookings/lookup` | `{ code, phone }` | `Booking` |
| `POST /bookings/cancel` | `{ code, phone }` | `Booking` |

```ts
type Accent = "red" | "orange" | "yellow" | "green" | "cyan" | "purple"
type Service = { id: string; name: string; description: string; price: number; label: string; palette: string } // palette = key of an existing service colour palette
type WorkingHours = { day: "MONDAY" | "TUESDAY" | "WEDNESDAY" | "THURSDAY" | "FRIDAY" | "SATURDAY" | "SUNDAY"; start: string; end: string }
type DayException = { date: string; closed: boolean; start: string | null; end: string | null; note: string | null }
type Barber = { id: string; name: string; handle: string; specialty: string; bio: string; photoUrl: string | null; accent: Accent; weeklyHours: WorkingHours[] }
type Review = { id: string; name: string; rating: number; text: string; createdAt: string }
type BookingStatus = "BOOKED" | "CANCELLED" | "DONE" | "NO_SHOW"
type Booking = {
  code: string; status: BookingStatus; serviceName: string; barberId: string; barberName: string
  date: string; time: string; startsAt: string; endsAt: string; price: number
  customerName: string | null; phoneMasked: string | null; notes: string | null
  cancellable: boolean; cancelDeadline: string
}
```
Status labels in the UI: BOOKED → "Confirmed" (or "Awaiting status" if it already ended), DONE → "Completed", CANCELLED → "Cancelled", NO_SHOW → "No-show". Barber initials are derived from the name in the frontend.

### Staff (send `Authorization: Bearer <token>` after login)
| Method & path | Body / query | Response |
|---|---|---|
| `POST /auth/login` | `{ username, password }` | `{ token, user: { username, role: "ADMIN" \| "BARBER", barberId: string \| null } }` |
| `GET /auth/me` | | `{ username, role, barberId }` |
| `GET /staff/bookings` | `?from&to&status` | `StaffBooking[]` (own bookings) |
| `PATCH /staff/bookings/{id}` | `{ status: "DONE" \| "NO_SHOW" \| "CANCELLED" }` | `StaffBooking` |
| `GET /staff/schedule` | | `{ weeklyHours: WorkingHours[], exceptions: DayException[] }` |
| `PUT /staff/schedule` | same shape | same shape |
| `GET /admin/bookings` | `?barberId&from&to&status` | `StaffBooking[]` |
| `PATCH /admin/bookings/{id}` | `{ status }` | `StaffBooking` |
| `GET/POST /admin/services`, `PUT/DELETE /admin/services/{id}` | `Service` without id | `Service` |
| `GET/POST /admin/barbers`, `PUT/DELETE /admin/barbers/{id}` | `Barber` without id, plus `exceptions` | `Barber` |
| `POST /admin/barbers/{id}/login` | `{ username, password }` | `201` (creates or resets the barber's login) |
| `GET /admin/reviews?status=pending\|approved`, `PATCH /admin/reviews/{id}` `{ approved }`, `DELETE /admin/reviews/{id}` | | |
| `GET /admin/messages`, `PATCH /admin/messages/{id}` `{ read }` | | `Message[]` |
| `GET /admin/stats` | `?from&to` | `{ bookings, done, noShows, cancelled, revenue, busiestBarber: { id, name, bookings } \| null, perBarber: [{ barberId, name, bookings, done, noShows, revenue }] }` |

```ts
type StaffBooking = {
  id: string; code: string; status: BookingStatus; serviceName: string; barberId: string; barberName: string
  date: string; time: string; startsAt: string; endsAt: string; price: number
  customerName: string | null; phone: string | null; email: string | null; notes: string | null
  anonymized: boolean; awaitingStatus: boolean
}
type Message = { id: string; name: string; contact: string; text: string; read: boolean; createdAt: string }
```

## 4. Booking rules to reflect in the UI copy and mock

- Every appointment is one fixed slot of **[60] minutes**, starting on the hour from each barber's start time (e.g. 10:00, 11:00, 12:00…). Bookable from **1 hour from now** up to **30 days ahead**.
- One phone number can hold at most **2 upcoming bookings**.
- Online cancellation closes **2 hours** before the appointment.
- 5 wrong code + phone attempts within 15 minutes → blocked for 15 minutes (429).
- Customer name, phone, email and notes are removed **24 hours after** the appointment ends.
- Payment is at the shop. No emails are sent from this frontend.

## 5. Routes

`/` · `/book/service` · `/book/barber` · `/book/time` · `/book/details` · `/booking/confirmed` · `/cancel` (find your booking) · `/staff/login` · `/staff` (barber dashboard) · `/staff/hours` · `/admin` · `/admin/bookings` · `/admin/services` · `/admin/barbers` · `/admin/reviews` · `/admin/messages` · `*` (404)
