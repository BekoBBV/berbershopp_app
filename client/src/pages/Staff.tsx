import {
  useEffect,
  useState,
  type FormEvent,
  type ReactNode,
} from "react"
import {
  CalendarDays,
  Check,
  ChevronLeft,
  ChevronRight,
  Clock3,
  LogOut,
  Menu,
  MessageSquare,
  Plus,
  Scissors,
  Settings2,
  Star,
  Trash2,
  Users,
  X,
} from "lucide-react"
import {
  Navigate,
  NavLink,
  Outlet,
  useLocation,
  useNavigate,
} from "react-router"
import { SprayDisc } from "../components/brand"
import {
  AppLink,
  BareButton,
  Button,
  Checkbox,
  Eyebrow,
  Heading,
  Input,
  Select,
  StatusBadge,
  Textarea,
  TimeInput,
} from "../components/ui"
import {
  ApiError,
  SESSION_EXPIRED_EVENT,
  api,
  clearSession,
  getSession,
  isSessionExpired,
} from "../lib/api"
import { formatMoney } from "../lib/data"
import type {
  Accent,
  AdminBarber,
  AdminReview,
  AdminService,
  AdminStats,
  AuthUser,
  BookingStatus,
  Day,
  DayException,
  LoginResponse,
  Message,
  StaffBooking,
  WorkingHours,
} from "../lib/types"

const dayNames: Record<Day, string> = {
  MONDAY: "Monday",
  TUESDAY: "Tuesday",
  WEDNESDAY: "Wednesday",
  THURSDAY: "Thursday",
  FRIDAY: "Friday",
  SATURDAY: "Saturday",
  SUNDAY: "Sunday",
}
const allDays = Object.keys(dayNames) as Day[]
const accents: Accent[] = ["red", "orange", "yellow", "green", "cyan", "purple"]
const palettes = ["blue", "sunset", "lime", "mint", "violet"]
const SHOP_ZONE = "Europe/Sofia"

const token = () => getSession()?.token || ""
const initials = (name: string) =>
  name
    .split(/[\s._-]+/)
    .map((part) => part[0])
    .join("")
    .slice(0, 2)
    .toUpperCase()

/** "1 booking", "2 bookings" */
const plural = (count: number, word: string) =>
  `${count} ${word}${count === 1 ? "" : "s"}`

// ---- Dates (always in shop time) ----

/** Today's date in the shop, as YYYY-MM-DD. */
const shopToday = () =>
  new Intl.DateTimeFormat("en-CA", { timeZone: SHOP_ZONE }).format(new Date())
const addDays = (date: string, days: number) => {
  const d = new Date(`${date}T12:00:00Z`)
  d.setUTCDate(d.getUTCDate() + days)
  return d.toISOString().slice(0, 10)
}
const mondayOf = (date: string) => {
  const weekday = new Date(`${date}T12:00:00Z`).getUTCDay() // 0 = Sunday
  return addDays(date, -((weekday + 6) % 7))
}
const formatDay = (date: string) =>
  new Intl.DateTimeFormat("en-GB", {
    weekday: "short",
    day: "numeric",
    month: "short",
    timeZone: "UTC",
  }).format(new Date(`${date}T12:00:00Z`))
const formatDateTime = (iso: string) =>
  new Intl.DateTimeFormat("en-GB", {
    dateStyle: "medium",
    timeStyle: "short",
    timeZone: SHOP_ZONE,
  }).format(new Date(iso))
const formatTime = (iso: string) =>
  new Intl.DateTimeFormat("en-GB", {
    timeStyle: "short",
    timeZone: SHOP_ZONE,
  }).format(new Date(iso))

// ---- Loading data and running actions ----

const errorText = (reason: unknown) =>
  reason instanceof Error ? reason.message : "Something went wrong. Please try again."

/** Loads `path` with the staff token; `reload()` fetches it again. */
function useLoad<T>(path: string) {
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState("")
  const [loading, setLoading] = useState(true)
  const [version, setVersion] = useState(0)
  useEffect(() => {
    // Ignore answers that arrive after the path changed again
    let current = true
    setLoading(true)
    setError("")
    api<T>(path, { token: token() })
      .then((result) => current && setData(result))
      .catch((reason) => current && setError(errorText(reason)))
      .finally(() => current && setLoading(false))
    return () => {
      current = false
    }
  }, [path, version])
  return { data, error, loading, reload: () => setVersion((v) => v + 1) }
}

/** Runs one button or form action at a time and keeps its error / success message. */
function useAction() {
  const [busy, setBusy] = useState("")
  const [error, setError] = useState("")
  const [notice, setNotice] = useState("")
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  async function run(
    key: string,
    action: () => Promise<unknown>,
    success = "",
  ): Promise<boolean> {
    setBusy(key)
    setError("")
    setNotice("")
    setFieldErrors({})
    try {
      await action()
      setNotice(success)
      return true
    } catch (reason) {
      setError(errorText(reason))
      if (reason instanceof ApiError) setFieldErrors(reason.errors || {})
      return false
    } finally {
      setBusy("")
    }
  }
  const clear = () => {
    setError("")
    setNotice("")
    setFieldErrors({})
  }
  return { busy, error, notice, fieldErrors, run, clear }
}

function Feedback({ error, notice }: { error?: string; notice?: string }) {
  return (
    <>
      {error ? (
        <p className="form-error" role="alert">
          {error}
        </p>
      ) : null}
      {notice ? (
        <p className="notice" role="status">
          {notice}
        </p>
      ) : null}
    </>
  )
}

function Loading({ error }: { error?: string }) {
  return error ? <Feedback error={error} /> : <div className="spinner" />
}

const send = (path: string, method: string, body?: unknown) =>
  api(path, {
    method,
    token: token(),
    body: body === undefined ? undefined : JSON.stringify(body),
  })

// ---- Sign in and the dashboard frame ----

export function StaffLogin() {
  const [username, setUsername] = useState("")
  const [password, setPassword] = useState("")
  const [error, setError] = useState("")
  const [loading, setLoading] = useState(false)
  const navigate = useNavigate()
  const location = useLocation()
  const expired = (location.state as { expired?: boolean } | null)?.expired
  async function submit(event: FormEvent) {
    event.preventDefault()
    setLoading(true)
    setError("")
    try {
      const result = await api<LoginResponse>("/auth/login", {
        method: "POST",
        body: JSON.stringify({ username, password }),
      })
      navigate(result.user.role === "ADMIN" ? "/admin" : "/staff", {
        replace: true,
      })
    } catch (reason) {
      setError(errorText(reason))
    } finally {
      setLoading(false)
    }
  }
  return (
    <main className="login-page">
      <div className="login-art">
        <div className="login-tag">
          STAFF
          <br />
          <span>ONLY</span>
        </div>
        {accents.map((accent) => (
          <SprayDisc key={accent} accent={accent} />
        ))}
      </div>
      <section className="login-panel">
        <AppLink to="/" className="brand">
          <Scissors /> FADE <span>STREET</span>
        </AppLink>
        <div>
          <Eyebrow>Staff deck</Eyebrow>
          <Heading level={1}>Back in the chair.</Heading>
          <p>
            Barbers see their own appointments and hours. The shop owner signs
            in as admin to run the whole shop.
          </p>
        </div>
        <form onSubmit={submit}>
          {expired && !error ? (
            <Feedback notice="Your session ended. Please sign in again." />
          ) : null}
          <Input
            label="Username"
            autoComplete="username"
            required
            value={username}
            onChange={(e) => setUsername(e.target.value)}
          />
          <Input
            label="Password"
            type="password"
            autoComplete="current-password"
            required
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
          <Feedback error={error} />
          <Button type="submit" loading={loading}>
            Sign in <Scissors />
          </Button>
        </form>
        <small>Staff only. Ask the shop owner for your login.</small>
      </section>
    </main>
  )
}
function Guard({ role }: { role: AuthUser["role"] }) {
  const session = getSession()
  if (!session || isSessionExpired(session)) {
    clearSession()
    return <Navigate to="/staff/login" replace state={{ expired: !!session }} />
  }
  if (session.user.role !== role)
    return (
      <Navigate
        to={session.user.role === "ADMIN" ? "/admin" : "/staff"}
        replace
      />
    )
  return (
    <DashboardShell session={session}>
      <Outlet />
    </DashboardShell>
  )
}
export function BarberGuard() {
  return <Guard role="BARBER" />
}
export function AdminGuard() {
  return <Guard role="ADMIN" />
}
function DashboardShell({
  session,
  children,
}: {
  session: LoginResponse
  children: ReactNode
}) {
  const [open, setOpen] = useState(false)
  const navigate = useNavigate()
  const user = session.user
  const admin = user.role === "ADMIN"
  // Any request answered with 401 (token expired or revoked) sends the user back to sign in
  useEffect(() => {
    const onExpired = () =>
      navigate("/staff/login", { replace: true, state: { expired: true } })
    window.addEventListener(SESSION_EXPIRED_EVENT, onExpired)
    return () => window.removeEventListener(SESSION_EXPIRED_EVENT, onExpired)
  }, [navigate])
  const links = admin
    ? ([
        ["/admin", "Overview", CalendarDays],
        ["/admin/bookings", "All bookings", Users],
        ["/admin/services", "Services", Settings2],
        ["/admin/barbers", "Barbers", Scissors],
        ["/admin/reviews", "Reviews", Star],
        ["/admin/messages", "Messages", MessageSquare],
      ] as const)
    : ([
        ["/staff", "Today / upcoming", CalendarDays],
        ["/staff/hours", "My hours", Clock3],
      ] as const)
  return (
    <main className="dashboard">
      <aside className={`dashboard-sidebar ${open ? "open" : ""}`}>
        <div className="brand">
          <Scissors /> FADE <span>STREET</span>
        </div>
        <BareButton
          className="sidebar-close"
          onClick={() => setOpen(false)}
          aria-label="Close menu"
        >
          <X />
        </BareButton>
        <div className="staff-profile">
          <SprayDisc initials={initials(user.username)} size="sm" />
          <span>
            <small>Signed in as</small>
            <strong>{user.username}</strong>
          </span>
        </div>
        <nav>
          {links.map(([to, label, Icon]) => (
            <NavLink
              end={to === "/admin" || to === "/staff"}
              to={to}
              key={to}
              onClick={() => setOpen(false)}
            >
              <Icon /> {label}
            </NavLink>
          ))}
        </nav>
        <Button
          variant="ghost"
          onClick={() => {
            clearSession()
            navigate("/staff/login", { replace: true })
          }}
        >
          <LogOut /> Sign out
        </Button>
      </aside>
      <section className="dashboard-main">
        <header className="dashboard-top">
          <Button
            variant="ghost"
            className="dashboard-menu"
            onClick={() => setOpen(true)}
            aria-label="Open menu"
          >
            <Menu />
          </Button>
          <span>Fade Street / {admin ? "Admin" : "Staff"} deck</span>
          <span className="live-dot">
            Signed in until {formatTime(session.expiresAt)}
          </span>
        </header>
        {children}
      </section>
    </main>
  )
}

// ---- Bookings (shared by barbers and the admin) ----

function useBookings(path: string, admin: boolean) {
  const load = useLoad<StaffBooking[]>(path)
  const action = useAction()
  const update = (booking: StaffBooking, status: BookingStatus) => {
    if (
      status === "CANCELLED" &&
      !window.confirm(
        `Cancel ${booking.customerName || "this booking"} on ${formatDay(booking.date)} at ${booking.time}?` +
          (booking.email ? " The customer gets an email." : ""),
      )
    )
      return
    action
      .run(
        booking.id + status,
        () =>
          send(`${admin ? "/admin" : "/staff"}/bookings/${booking.id}`, "PATCH", {
            status,
          }),
      )
      .then((ok) => ok && load.reload())
  }
  return { ...load, bookings: load.data || [], update, action }
}

function BookingRows({
  bookings,
  update,
  busy,
  empty = "No bookings match this view.",
}: {
  bookings: StaffBooking[]
  update: (booking: StaffBooking, status: BookingStatus) => void
  busy: string
  empty?: string
}) {
  if (!bookings.length)
    return (
      <div className="empty-state">
        <SprayDisc />
        <Heading level={3}>The chair is clear.</Heading>
        <p>{empty}</p>
      </div>
    )
  const now = Date.now()
  return (
    <div className="booking-table">
      {bookings.map((booking) => {
        const started = new Date(booking.startsAt).getTime() <= now
        const button = (
          status: BookingStatus,
          label: ReactNode,
          variant: "secondary" | "ghost" | "danger",
        ) => (
          <Button
            variant={variant}
            loading={busy === booking.id + status}
            disabled={!!busy}
            onClick={() => update(booking, status)}
          >
            {label}
          </Button>
        )
        return (
          <article key={booking.id}>
            <div>
              <time dateTime={booking.startsAt}>
                {formatDay(booking.date)} · {booking.time}
              </time>
              <Heading level={3}>
                {booking.anonymized || !booking.customerName
                  ? "Customer details removed"
                  : booking.customerName}
              </Heading>
              <p>
                {booking.serviceName} with {booking.barberName} ·{" "}
                {formatMoney(booking.price)} · {booking.code}
              </p>
              {!booking.anonymized ? (
                <p>
                  {[booking.phone, booking.email].filter(Boolean).join(" · ")}
                  {booking.notes ? ` · “${booking.notes}”` : ""}
                </p>
              ) : null}
            </div>
            {booking.awaitingStatus ? (
              <span className="status status-awaiting">Awaiting status</span>
            ) : (
              <StatusBadge status={booking.status} />
            )}
            <div className="row-actions">
              {booking.status === "BOOKED" && started ? (
                <>
                  {button("DONE", <><Check /> Done</>, "secondary")}
                  {button("NO_SHOW", "No-show", "ghost")}
                </>
              ) : null}
              {booking.status === "BOOKED"
                ? button("CANCELLED", "Cancel", "danger")
                : null}
              {booking.status === "DONE"
                ? button("NO_SHOW", "Change to no-show", "ghost")
                : null}
              {booking.status === "NO_SHOW"
                ? button("DONE", "Change to done", "ghost")
                : null}
            </div>
          </article>
        )
      })}
    </div>
  )
}

export function BarberDashboard() {
  const data = useBookings("/staff/bookings", false)
  const now = Date.now()
  const awaiting = data.bookings.filter((b) => b.awaitingStatus)
  // Still to come (including cancelled ones, so the barber sees what changed) or in progress
  const upcoming = data.bookings.filter(
    (b) =>
      !b.awaitingStatus &&
      (b.status === "BOOKED" || new Date(b.startsAt).getTime() > now),
  )
  const recent = data.bookings
    .filter(
      (b) => b.status !== "BOOKED" && new Date(b.startsAt).getTime() <= now,
    )
    .reverse()
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>Your chair</Eyebrow>
          <Heading level={1}>Today / upcoming.</Heading>
        </div>
        <AppLink to="/staff/hours" variant="secondary">
          <Settings2 /> My hours
        </AppLink>
      </div>
      <Feedback error={data.action.error} />
      {data.loading && !data.data ? (
        <Loading error={data.error} />
      ) : (
        <>
          <Feedback error={data.error} />
          {awaiting.length ? (
            <>
              <Heading level={2}>Awaiting status</Heading>
              <p>These appointments are over. Mark each one done or no-show.</p>
              <BookingRows
                bookings={awaiting}
                update={data.update}
                busy={data.action.busy}
              />
            </>
          ) : null}
          <Heading level={2}>Up next</Heading>
          <BookingRows
            bookings={upcoming}
            update={data.update}
            busy={data.action.busy}
            empty="No upcoming bookings in the next 30 days."
          />
          <Heading level={2}>Last 7 days</Heading>
          <BookingRows
            bookings={recent}
            update={data.update}
            busy={data.action.busy}
            empty="Nothing finished in the last week."
          />
        </>
      )}
    </div>
  )
}

// ---- Working hours (barber's own page and the admin's barber form) ----

const emptyException: DayException = {
  date: "",
  closed: true,
  start: null,
  end: null,
  note: null,
}

function ScheduleEditor({
  weeklyHours,
  exceptions,
  onChange,
}: {
  weeklyHours: WorkingHours[]
  exceptions: DayException[]
  onChange: (weeklyHours: WorkingHours[], exceptions: DayException[]) => void
}) {
  const [draft, setDraft] = useState<DayException>(emptyException)
  const today = shopToday()
  function patchDay(day: Day, hours: WorkingHours | null) {
    const rest = weeklyHours.filter((item) => item.day !== day)
    onChange(hours ? [...rest, hours] : rest, exceptions)
  }
  function addException() {
    if (!draft.date) return
    onChange(
      weeklyHours,
      [...exceptions.filter((item) => item.date !== draft.date), draft].sort(
        (a, b) => a.date.localeCompare(b.date),
      ),
    )
    setDraft(emptyException)
  }
  return (
    <>
      <div className="hours-panel">
        {allDays.map((day) => {
          const item = weeklyHours.find((hours) => hours.day === day)
          return (
            <div className="hours-row" key={day}>
              <Checkbox
                className="day-toggle"
                checked={!!item}
                onChange={(e) =>
                  patchDay(
                    day,
                    e.target.checked ? { day, start: "10:00", end: "18:00" } : null,
                  )
                }
                label={
                  <>
                    <span />
                    <strong>{dayNames[day]}</strong>
                  </>
                }
              />
              {item ? (
                <div>
                  <TimeInput
                    aria-label={`${dayNames[day]} start`}
                    value={item.start}
                    onChange={(e) =>
                      patchDay(day, { ...item, start: e.target.value })
                    }
                  />
                  <span>to</span>
                  <TimeInput
                    aria-label={`${dayNames[day]} end`}
                    value={item.end}
                    onChange={(e) => patchDay(day, { ...item, end: e.target.value })}
                  />
                </div>
              ) : (
                <em>Off</em>
              )}
            </div>
          )
        })}
      </div>
      <div className="exception-panel">
        <CalendarDays />
        <div>
          <Heading level={3}>Date exceptions</Heading>
          <p>A day off or different hours on one date, e.g. a holiday.</p>
          <div className="exception-form">
            <Input
              label="Date"
              type="date"
              min={today}
              value={draft.date}
              onChange={(e) => setDraft({ ...draft, date: e.target.value })}
            />
            <Select
              label="Availability"
              value={draft.closed ? "closed" : "custom"}
              onChange={(e) => {
                const closed = e.target.value === "closed"
                setDraft({
                  ...draft,
                  closed,
                  start: closed ? null : "10:00",
                  end: closed ? null : "17:00",
                })
              }}
            >
              <option value="closed">Day off</option>
              <option value="custom">Custom hours</option>
            </Select>
            {!draft.closed ? (
              <div className="exception-times">
                <TimeInput
                  aria-label="Exception start"
                  value={draft.start || "10:00"}
                  onChange={(e) => setDraft({ ...draft, start: e.target.value })}
                />
                <span>to</span>
                <TimeInput
                  aria-label="Exception end"
                  value={draft.end || "17:00"}
                  onChange={(e) => setDraft({ ...draft, end: e.target.value })}
                />
              </div>
            ) : null}
            <Input
              label="Note"
              maxLength={100}
              value={draft.note || ""}
              onChange={(e) => setDraft({ ...draft, note: e.target.value || null })}
            />
            <Button
              type="button"
              variant="secondary"
              disabled={!draft.date}
              onClick={addException}
            >
              <Plus /> Add
            </Button>
          </div>
          <div className="exception-list">
            {exceptions.map((item) => (
              <div key={item.date}>
                <span>
                  <strong>{formatDay(item.date)}</strong>
                  <small>
                    {item.closed ? "Day off" : `${item.start}–${item.end}`}
                    {item.note ? ` · ${item.note}` : ""}
                  </small>
                </span>
                <BareButton
                  type="button"
                  aria-label={`Remove ${item.date}`}
                  onClick={() =>
                    onChange(
                      weeklyHours,
                      exceptions.filter((other) => other.date !== item.date),
                    )
                  }
                >
                  <Trash2 />
                </BareButton>
              </div>
            ))}
          </div>
        </div>
      </div>
    </>
  )
}

type Schedule = { weeklyHours: WorkingHours[]; exceptions: DayException[] }
export function StaffHours() {
  const load = useLoad<Schedule>("/staff/schedule")
  const [schedule, setSchedule] = useState<Schedule | null>(null)
  const action = useAction()
  useEffect(() => {
    if (load.data) setSchedule(load.data)
  }, [load.data])
  async function save() {
    if (!schedule) return
    await action.run(
      "save",
      async () =>
        setSchedule(
          await api<Schedule>("/staff/schedule", {
            method: "PUT",
            token: token(),
            body: JSON.stringify(schedule),
          }),
        ),
      "Hours saved. New bookings follow them right away; existing bookings stay as they are.",
    )
  }
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>Set the rhythm</Eyebrow>
          <Heading level={1}>My hours.</Heading>
        </div>
        <Button loading={action.busy === "save"} disabled={!schedule} onClick={save}>
          Save changes
        </Button>
      </div>
      <Feedback error={action.error} notice={action.notice} />
      {schedule ? (
        <ScheduleEditor
          weeklyHours={schedule.weeklyHours}
          exceptions={schedule.exceptions}
          onChange={(weeklyHours, exceptions) => {
            action.clear()
            setSchedule({ weeklyHours, exceptions })
          }}
        />
      ) : (
        <Loading error={load.error} />
      )}
    </div>
  )
}

// ---- Admin: overview and bookings ----

export function AdminOverview() {
  const thisWeek = mondayOf(shopToday())
  const [week, setWeek] = useState(thisWeek)
  const { data: stats, error } = useLoad<AdminStats>(
    `/admin/stats?from=${week}&to=${addDays(week, 6)}`,
  )
  const label = week === thisWeek ? "This week" : `Week of ${formatDay(week)}`
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>
            {label} · {formatDay(week)} – {formatDay(addDays(week, 6))}
          </Eyebrow>
          <Heading level={1}>Shop overview.</Heading>
        </div>
        <div className="row-actions">
          <Button
            variant="ghost"
            aria-label="Previous week"
            onClick={() => setWeek(addDays(week, -7))}
          >
            <ChevronLeft />
          </Button>
          <Button
            variant="secondary"
            disabled={week === thisWeek}
            onClick={() => setWeek(thisWeek)}
          >
            This week
          </Button>
          <Button
            variant="ghost"
            aria-label="Next week"
            onClick={() => setWeek(addDays(week, 7))}
          >
            <ChevronRight />
          </Button>
        </div>
      </div>
      {!stats || error ? (
        <Loading error={error} />
      ) : (
        <>
          <div className="stat-grid">
            <div>
              <span>Bookings</span>
              <strong>{stats.bookings}</strong>
              <small>{stats.cancelled} cancelled</small>
            </div>
            <div>
              <span>Revenue</span>
              <strong>{formatMoney(stats.revenue)}</strong>
              <small>{plural(stats.done, "done booking")}</small>
            </div>
            <div>
              <span>No-shows</span>
              <strong>{stats.noShows}</strong>
              <small>
                {stats.busiestBarber
                  ? `Busiest: ${stats.busiestBarber.name} (${stats.busiestBarber.bookings})`
                  : "No bookings yet"}
              </small>
            </div>
          </div>
          <Heading level={2}>Per barber</Heading>
          <div className="booking-table">
            {stats.perBarber.map((row) => (
              <article key={row.barberId}>
                <div>
                  <Heading level={3}>{row.name}</Heading>
                  <p>
                    {plural(row.bookings, "booking")} · {row.done} done ·{" "}
                    {plural(row.noShows, "no-show")}
                  </p>
                </div>
                <strong>{formatMoney(row.revenue)}</strong>
              </article>
            ))}
          </div>
        </>
      )}
    </div>
  )
}

export function AdminBookings() {
  const today = shopToday()
  const [status, setStatus] = useState("")
  const [barber, setBarber] = useState("")
  const [from, setFrom] = useState(addDays(today, -7))
  const [to, setTo] = useState(addDays(today, 30))
  const query = new URLSearchParams()
  if (barber) query.set("barberId", barber)
  if (status) query.set("status", status)
  if (from) query.set("from", from)
  if (to) query.set("to", to)
  const data = useBookings(`/admin/bookings?${query}`, true)
  const barbers = useLoad<AdminBarber[]>("/admin/barbers")
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>Full rotation</Eyebrow>
          <Heading level={1}>All bookings.</Heading>
        </div>
      </div>
      <div className="admin-filters">
        <Select
          label="Barber"
          value={barber}
          onChange={(e) => setBarber(e.target.value)}
        >
          <option value="">All</option>
          {(barbers.data || []).map((item) => (
            <option key={item.id} value={item.id}>
              {item.name}
              {item.active ? "" : " (inactive)"}
            </option>
          ))}
        </Select>
        <Select
          label="Status"
          value={status}
          onChange={(e) => setStatus(e.target.value)}
        >
          <option value="">All</option>
          <option value="BOOKED">Confirmed</option>
          <option value="DONE">Completed</option>
          <option value="NO_SHOW">No-show</option>
          <option value="CANCELLED">Cancelled</option>
        </Select>
        <Input
          label="From"
          type="date"
          value={from}
          onChange={(e) => setFrom(e.target.value)}
        />
        <Input
          label="To"
          type="date"
          value={to}
          onChange={(e) => setTo(e.target.value)}
        />
      </div>
      <Feedback error={data.action.error || data.error} />
      {data.loading && !data.data ? (
        <Loading />
      ) : (
        <BookingRows
          bookings={data.bookings}
          update={data.update}
          busy={data.action.busy}
        />
      )}
    </div>
  )
}

// ---- Admin: services ----

type ServiceDraft = Pick<
  AdminService,
  "name" | "description" | "price" | "label" | "palette"
>
const emptyService: ServiceDraft = {
  name: "",
  description: "",
  price: 28,
  label: "",
  palette: "blue",
}

export function AdminServices() {
  const { data: items, error, reload } = useLoad<AdminService[]>("/admin/services")
  const [draft, setDraft] = useState(emptyService)
  const [editing, setEditing] = useState("")
  const action = useAction()
  const fieldError = action.fieldErrors
  async function save(event: FormEvent) {
    event.preventDefault()
    const ok = await action.run(
      "save",
      () =>
        send(
          editing ? `/admin/services/${editing}` : "/admin/services",
          editing ? "PUT" : "POST",
          draft,
        ),
      editing ? "Service saved." : "Service added to the booking page.",
    )
    if (ok) {
      setDraft(emptyService)
      setEditing("")
      reload()
    }
  }
  const setActive = (item: AdminService, active: boolean) =>
    action
      .run(
        item.id,
        () =>
          active
            ? send(`/admin/services/${item.id}`, "PUT", { ...item, active: true })
            : send(`/admin/services/${item.id}`, "DELETE"),
        active
          ? `${item.name} is bookable again.`
          : `${item.name} is hidden from the booking page.`,
      )
      .then((ok) => ok && reload())
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>Cut list</Eyebrow>
          <Heading level={1}>Services.</Heading>
        </div>
      </div>
      <form className="details-form admin-form" onSubmit={save}>
        <Heading level={3}>{editing ? "Edit service" : "Add service"}</Heading>
        <Input
          label="Name"
          required
          maxLength={60}
          value={draft.name}
          error={fieldError.name}
          onChange={(e) => setDraft({ ...draft, name: e.target.value })}
        />
        <Input
          label="Description"
          maxLength={300}
          value={draft.description}
          error={fieldError.description}
          onChange={(e) => setDraft({ ...draft, description: e.target.value })}
        />
        <Input
          label="Price EUR"
          type="number"
          min={0}
          max={1000}
          step={0.01}
          required
          value={draft.price}
          error={fieldError.price}
          onChange={(e) => setDraft({ ...draft, price: Number(e.target.value) })}
        />
        <Input
          label="Label"
          maxLength={12}
          placeholder="MD 06"
          value={draft.label}
          error={fieldError.label}
          onChange={(e) => setDraft({ ...draft, label: e.target.value })}
        />
        <Select
          label="Palette"
          value={draft.palette}
          onChange={(e) => setDraft({ ...draft, palette: e.target.value })}
        >
          {palettes.map((item) => (
            <option key={item}>{item}</option>
          ))}
        </Select>
        <Feedback error={action.error} notice={action.notice} />
        <div className="row-actions">
          <Button type="submit" loading={action.busy === "save"}>
            <Plus /> {editing ? "Save service" : "Add service"}
          </Button>
          {editing ? (
            <Button
              type="button"
              variant="ghost"
              onClick={() => {
                setEditing("")
                setDraft(emptyService)
                action.clear()
              }}
            >
              Cancel edit
            </Button>
          ) : null}
        </div>
      </form>
      {!items ? (
        <Loading error={error} />
      ) : (
        <div className="booking-table">
          {items.map((item) => (
            <article key={item.id}>
              <div>
                <Heading level={3}>
                  {item.name} · {formatMoney(item.price)}
                </Heading>
                <p>
                  {[item.label, item.palette, item.description]
                    .filter(Boolean)
                    .join(" · ")}
                </p>
              </div>
              {item.active ? null : <span className="status">Hidden</span>}
              <div className="row-actions">
                <Button
                  variant="secondary"
                  onClick={() => {
                    setEditing(item.id)
                    setDraft({
                      name: item.name,
                      description: item.description,
                      price: item.price,
                      label: item.label,
                      palette: item.palette,
                    })
                    action.clear()
                    window.scrollTo({ top: 0, behavior: "smooth" })
                  }}
                >
                  Edit
                </Button>
                <Button
                  variant="ghost"
                  loading={action.busy === item.id}
                  onClick={() => setActive(item, !item.active)}
                >
                  {item.active ? "Hide" : "Show again"}
                </Button>
              </div>
            </article>
          ))}
        </div>
      )}
    </div>
  )
}

// ---- Admin: barbers and their logins ----

type BarberDraft = Omit<AdminBarber, "id" | "sortOrder" | "active" | "username">
const emptyBarber: BarberDraft = {
  name: "",
  handle: "",
  specialty: "",
  bio: "",
  photoUrl: null,
  accent: "red",
  weeklyHours: [],
  exceptions: [],
}
const toDraft = (item: AdminBarber): BarberDraft => ({
  name: item.name,
  handle: item.handle,
  specialty: item.specialty,
  bio: item.bio,
  photoUrl: item.photoUrl,
  accent: item.accent,
  weeklyHours: item.weeklyHours,
  exceptions: item.exceptions,
})

export function AdminBarbers() {
  const { data: items, error, reload } = useLoad<AdminBarber[]>("/admin/barbers")
  const [draft, setDraft] = useState(emptyBarber)
  const [editing, setEditing] = useState("")
  const [loginFor, setLoginFor] = useState<AdminBarber | null>(null)
  const [username, setUsername] = useState("")
  const [password, setPassword] = useState("")
  const action = useAction()
  const login = useAction()
  const fieldError = action.fieldErrors
  // Bring the login form into view when it opens below the barber form
  useEffect(() => {
    if (loginFor)
      document
        .getElementById("barber-login")
        ?.scrollIntoView({ behavior: "smooth", block: "center" })
  }, [loginFor])
  async function save(event: FormEvent) {
    event.preventDefault()
    const ok = await action.run(
      "save",
      () =>
        send(
          editing ? `/admin/barbers/${editing}` : "/admin/barbers",
          editing ? "PUT" : "POST",
          draft,
        ),
      editing
        ? "Barber saved."
        : "Barber added. Create a login so they can see their bookings.",
    )
    if (ok) {
      setDraft(emptyBarber)
      setEditing("")
      reload()
    }
  }
  const setActive = (item: AdminBarber, active: boolean) => {
    if (
      !active &&
      !window.confirm(
        `Deactivate ${item.name}? They disappear from the booking page and can no longer sign in.`,
      )
    )
      return
    action
      .run(
        item.id,
        () =>
          active
            ? send(`/admin/barbers/${item.id}`, "PUT", { ...toDraft(item), active: true })
            : send(`/admin/barbers/${item.id}`, "DELETE"),
        active ? `${item.name} is back on the booking page.` : `${item.name} is deactivated.`,
      )
      .then((ok) => ok && reload())
  }
  async function saveLogin(event: FormEvent) {
    event.preventDefault()
    if (!loginFor) return
    const ok = await login.run(
      "login",
      () => send(`/admin/barbers/${loginFor.id}/login`, "POST", { username, password }),
      `Login saved for ${loginFor.name}. Share the username and password with them.`,
    )
    if (ok) {
      setPassword("")
      reload()
    }
  }
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>The crew</Eyebrow>
          <Heading level={1}>Barbers.</Heading>
        </div>
      </div>
      <form className="details-form admin-form" onSubmit={save}>
        <Heading level={3}>{editing ? "Edit barber" : "Add barber"}</Heading>
        <Input
          label="Name"
          required
          maxLength={60}
          value={draft.name}
          error={fieldError.name}
          onChange={(e) => setDraft({ ...draft, name: e.target.value })}
        />
        <Input
          label="Handle"
          maxLength={40}
          placeholder="@handle"
          value={draft.handle}
          error={fieldError.handle}
          onChange={(e) => setDraft({ ...draft, handle: e.target.value })}
        />
        <Input
          label="Specialty"
          maxLength={60}
          value={draft.specialty}
          error={fieldError.specialty}
          onChange={(e) => setDraft({ ...draft, specialty: e.target.value })}
        />
        <Textarea
          label="Bio"
          maxLength={500}
          value={draft.bio}
          onChange={(e) => setDraft({ ...draft, bio: e.target.value })}
        />
        <Input
          label="Photo URL"
          placeholder="https://… or /barbers/photo.jpg"
          value={draft.photoUrl || ""}
          error={fieldError.photoUrl}
          onChange={(e) => setDraft({ ...draft, photoUrl: e.target.value || null })}
        />
        <Select
          label="Accent"
          value={draft.accent}
          onChange={(e) => setDraft({ ...draft, accent: e.target.value as Accent })}
        >
          {accents.map((item) => (
            <option key={item}>{item}</option>
          ))}
        </Select>
        <Heading level={3}>Weekly hours</Heading>
        <ScheduleEditor
          weeklyHours={draft.weeklyHours}
          exceptions={draft.exceptions}
          onChange={(weeklyHours, exceptions) =>
            setDraft({ ...draft, weeklyHours, exceptions })
          }
        />
        <Feedback error={action.error} notice={action.notice} />
        <div className="row-actions">
          <Button type="submit" loading={action.busy === "save"}>
            <Plus /> {editing ? "Save barber" : "Add barber"}
          </Button>
          {editing ? (
            <Button
              type="button"
              variant="ghost"
              onClick={() => {
                setEditing("")
                setDraft(emptyBarber)
                action.clear()
              }}
            >
              Cancel edit
            </Button>
          ) : null}
        </div>
      </form>
      {loginFor ? (
        <form
          id="barber-login"
          className="details-form admin-form"
          onSubmit={saveLogin}
        >
          <Heading level={3}>Login for {loginFor.name}</Heading>
          <p>
            {loginFor.username
              ? `Current username: ${loginFor.username}. Saving sets a new password.`
              : "This barber has no login yet."}
          </p>
          <Input
            label="Username"
            required
            autoComplete="off"
            pattern="[A-Za-z0-9._\-]{3,30}"
            title="3–30 letters, digits, dots, dashes or underscores"
            value={username}
            error={login.fieldErrors.username}
            onChange={(e) => setUsername(e.target.value)}
          />
          <Input
            label="New password"
            type="password"
            required
            minLength={8}
            autoComplete="new-password"
            value={password}
            error={login.fieldErrors.password}
            onChange={(e) => setPassword(e.target.value)}
          />
          <Feedback error={login.error} notice={login.notice} />
          <div className="row-actions">
            <Button type="submit" loading={login.busy === "login"}>
              Save login
            </Button>
            <Button type="button" variant="ghost" onClick={() => setLoginFor(null)}>
              Close
            </Button>
          </div>
        </form>
      ) : null}
      {!items ? (
        <Loading error={error} />
      ) : (
        <div className="booking-table">
          {items.map((item) => (
            <article key={item.id}>
              <div>
                <Heading level={3}>
                  {item.name} <small>{item.handle}</small>
                </Heading>
                <p>
                  {[
                    item.specialty,
                    plural(item.weeklyHours.length, "working day"),
                    item.exceptions.length
                      ? plural(item.exceptions.length, "upcoming exception")
                      : "",
                    item.username ? `login: ${item.username}` : "no login yet",
                  ]
                    .filter(Boolean)
                    .join(" · ")}
                </p>
              </div>
              {item.active ? null : <span className="status">Inactive</span>}
              <div className="row-actions">
                <Button
                  variant="secondary"
                  onClick={() => {
                    setEditing(item.id)
                    setDraft(toDraft(item))
                    action.clear()
                    window.scrollTo({ top: 0, behavior: "smooth" })
                  }}
                >
                  Edit
                </Button>
                <Button
                  variant="secondary"
                  onClick={() => {
                    setLoginFor(item)
                    setUsername(item.username || "")
                    setPassword("")
                    login.clear()
                  }}
                >
                  {item.username ? "Reset login" : "Create login"}
                </Button>
                <Button
                  variant={item.active ? "danger" : "ghost"}
                  loading={action.busy === item.id}
                  onClick={() => setActive(item, !item.active)}
                >
                  {item.active ? "Deactivate" : "Reactivate"}
                </Button>
              </div>
            </article>
          ))}
        </div>
      )}
    </div>
  )
}

// ---- Admin: reviews and messages ----

export function AdminReviews() {
  const { data: items, error, reload } = useLoad<AdminReview[]>("/admin/reviews")
  const action = useAction()
  const change = (item: AdminReview, approved: boolean | null) => {
    if (approved === null && !window.confirm(`Delete the review by ${item.name}?`))
      return
    action
      .run(item.id, () =>
        approved === null
          ? send(`/admin/reviews/${item.id}`, "DELETE")
          : send(`/admin/reviews/${item.id}`, "PATCH", { approved }),
      )
      .then((ok) => ok && reload())
  }
  const list = (title: string, reviews: AdminReview[], empty: string) => (
    <>
      <Heading level={2}>{title}</Heading>
      <div className="booking-table">
        {reviews.length ? (
          reviews.map((item) => (
            <article key={item.id}>
              <div>
                <Heading level={3}>
                  {item.name} · {item.rating}/5
                </Heading>
                <p>{item.text}</p>
                <p>
                  <small>{formatDateTime(item.createdAt)}</small>
                </p>
              </div>
              <div className="row-actions">
                <Button
                  variant="secondary"
                  loading={action.busy === item.id}
                  onClick={() => change(item, !item.approved)}
                >
                  {item.approved ? "Hide" : "Approve"}
                </Button>
                <Button
                  variant="danger"
                  disabled={action.busy === item.id}
                  onClick={() => change(item, null)}
                >
                  Delete
                </Button>
              </div>
            </article>
          ))
        ) : (
          <div className="empty-state">
            <p>{empty}</p>
          </div>
        )}
      </div>
    </>
  )
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>Moderation</Eyebrow>
          <Heading level={1}>Reviews.</Heading>
        </div>
      </div>
      <Feedback error={action.error} />
      {!items ? (
        <Loading error={error} />
      ) : (
        <>
          {list(
            "Pending",
            items.filter((item) => !item.approved),
            "No reviews waiting for approval.",
          )}
          {list(
            "On the site",
            items.filter((item) => item.approved),
            "No approved reviews yet.",
          )}
        </>
      )}
    </div>
  )
}

export function AdminMessages() {
  const { data: items, error, reload } = useLoad<Message[]>("/admin/messages")
  const action = useAction()
  const unread = (items || []).filter((item) => !item.read).length
  const run = (item: Message, remove: boolean) => {
    if (remove && !window.confirm(`Delete the message from ${item.name}?`)) return
    action
      .run(item.id, () =>
        remove
          ? send(`/admin/messages/${item.id}`, "DELETE")
          : send(`/admin/messages/${item.id}`, "PATCH", { read: !item.read }),
      )
      .then((ok) => ok && reload())
  }
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>Inbox{unread ? ` · ${unread} unread` : ""}</Eyebrow>
          <Heading level={1}>Messages.</Heading>
        </div>
      </div>
      <p>Messages are deleted automatically after 90 days.</p>
      <Feedback error={action.error} />
      {!items ? (
        <Loading error={error} />
      ) : items.length ? (
        <div className="booking-table">
          {items.map((item) => (
            <article key={item.id}>
              <div>
                <Heading level={3}>
                  {item.name}
                  {item.read ? "" : " · new"}
                </Heading>
                <p>
                  <a
                    href={
                      item.contact.includes("@")
                        ? `mailto:${item.contact}`
                        : `tel:${item.contact.replace(/\s/g, "")}`
                    }
                  >
                    {item.contact}
                  </a>{" "}
                  · {formatDateTime(item.createdAt)}
                </p>
                <p>{item.text}</p>
              </div>
              <div className="row-actions">
                <Button
                  variant={item.read ? "ghost" : "secondary"}
                  loading={action.busy === item.id}
                  onClick={() => run(item, false)}
                >
                  {item.read ? "Mark unread" : "Mark read"}
                </Button>
                <Button
                  variant="danger"
                  disabled={action.busy === item.id}
                  onClick={() => run(item, true)}
                >
                  Delete
                </Button>
              </div>
            </article>
          ))}
        </div>
      ) : (
        <div className="empty-state">
          <Heading level={3}>Inbox zero.</Heading>
          <p>New contact messages will land here.</p>
        </div>
      )}
    </div>
  )
}
