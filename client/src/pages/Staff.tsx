import {
  useEffect,
  useMemo,
  useState,
  type FormEvent,
  type ReactNode,
} from "react"
import {
  CalendarDays,
  Check,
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
import { Navigate, NavLink, Outlet, useNavigate } from "react-router"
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
import { api, clearSession, getSession } from "../lib/api"
import { formatMoney } from "../lib/data"
import type {
  AdminBarber,
  AdminReview,
  AdminStats,
  AuthUser,
  BookingStatus,
  Day,
  DayException,
  LoginResponse,
  Message,
  Service,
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
const token = () => getSession()?.token || ""
const initials = (name: string) =>
  name
    .split(" ")
    .map((part) => part[0])
    .join("")
    .slice(0, 2)

export function StaffLogin() {
  const [username, setUsername] = useState("")
  const [password, setPassword] = useState("")
  const [error, setError] = useState("")
  const [loading, setLoading] = useState(false)
  const navigate = useNavigate()
  async function submit(event: FormEvent) {
    event.preventDefault()
    setLoading(true)
    setError("")
    try {
      const result = await api<LoginResponse>("/auth/login", {
        method: "POST",
        body: JSON.stringify({ username, password }),
      })
      navigate(result.user.role === "ADMIN" ? "/admin" : "/staff")
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not sign in.")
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
        {["red", "orange", "yellow", "green", "cyan", "purple"].map(
          (accent) => (
            <SprayDisc key={accent} accent={accent} />
          ),
        )}
      </div>
      <section className="login-panel">
        <AppLink to="/" className="brand">
          <Scissors /> FADE <span>STREET</span>
        </AppLink>
        <div>
          <Eyebrow>Staff deck</Eyebrow>
          <Heading level={1}>Back in the chair.</Heading>
          <p>
            Use “admin” as the username for the admin role; any other username
            opens a barber view.
          </p>
        </div>
        <form onSubmit={submit}>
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
          {error ? <p className="form-error">{error}</p> : null}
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
  if (!session) return <Navigate to="/staff/login" replace />
  if (session.user.role !== role)
    return (
      <Navigate
        to={session.user.role === "ADMIN" ? "/admin" : "/staff"}
        replace
      />
    )
  return (
    <DashboardShell user={session.user}>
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
  user,
  children,
}: {
  user: AuthUser
  children: ReactNode
}) {
  const [open, setOpen] = useState(false)
  const navigate = useNavigate()
  const admin = user.role === "ADMIN"
  const links = admin
    ? [
        ["/admin", "Overview", CalendarDays],
        ["/admin/bookings", "All bookings", Users],
        ["/admin/services", "Services", Settings2],
        ["/admin/barbers", "Barbers", Scissors],
        ["/admin/reviews", "Reviews", Star],
        ["/admin/messages", "Messages", MessageSquare],
      ] as const
    : [
        ["/staff", "Today / upcoming", CalendarDays],
        ["/staff/hours", "My hours", Clock3],
      ] as const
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
            navigate("/staff/login")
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
          >
            <Menu />
          </Button>
          <span>Fade Street / {admin ? "Admin" : "Staff"} deck</span>
          <span className="live-dot">Mock API live</span>
        </header>
        {children}
      </section>
    </main>
  )
}
function useBookings(admin = false) {
  const [bookings, setBookings] = useState<StaffBooking[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const load = () => {
    setLoading(true)
    api<StaffBooking[]>(admin ? "/admin/bookings" : "/staff/bookings", {
      token: token(),
    })
      .then(setBookings)
      .catch((reason) => setError(reason.message))
      .finally(() => setLoading(false))
  }
  useEffect(load, [admin])
  const update = async (id: string, status: BookingStatus) => {
    await api(`${admin ? "/admin" : "/staff"}/bookings/${id}`, {
      method: "PATCH",
      token: token(),
      body: JSON.stringify({ status }),
    })
    load()
  }
  return { bookings, loading, error, update }
}
function BookingRows({
  bookings,
  update,
}: {
  bookings: StaffBooking[]
  update: (id: string, status: BookingStatus) => void
}) {
  if (!bookings.length)
    return (
      <div className="empty-state">
        <SprayDisc />
        <Heading level={3}>The chair is clear.</Heading>
        <p>No bookings match this view.</p>
      </div>
    )
  return (
    <div className="booking-table">
      {bookings.map((booking) => (
        <article key={booking.id}>
          <div>
            <time>
              {booking.date} · {booking.time}
            </time>
            <Heading level={3}>
              {booking.anonymized
                ? "Customer details removed"
                : booking.customerName || "Customer details removed"}
            </Heading>
            <p>
              {booking.serviceName} with {booking.barberName}
            </p>
            {!booking.anonymized ? (
              <p>
                {booking.phone} · {booking.notes || "No notes"}
              </p>
            ) : null}
          </div>
          <StatusBadge status={booking.status} />
          {booking.status === "BOOKED" ? (
            <div className="row-actions">
              <Button
                variant="secondary"
                onClick={() => update(booking.id, "DONE")}
              >
                <Check /> Done
              </Button>
              <Button
                variant="ghost"
                onClick={() => update(booking.id, "NO_SHOW")}
              >
                No-show
              </Button>
              <Button
                variant="danger"
                onClick={() => update(booking.id, "CANCELLED")}
              >
                Cancel
              </Button>
            </div>
          ) : null}
        </article>
      ))}
    </div>
  )
}
export function BarberDashboard() {
  const data = useBookings()
  const upcoming = data.bookings.filter(
    (booking) => !booking.awaitingStatus && booking.status === "BOOKED",
  )
  const awaiting = data.bookings.filter(
    (booking) => booking.awaitingStatus && booking.status === "BOOKED",
  )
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
      {data.error ? <p className="form-error">{data.error}</p> : null}
      {data.loading ? (
        <div className="spinner" />
      ) : (
        <>
          <Heading level={2}>Up next</Heading>
          <BookingRows bookings={upcoming} update={data.update} />
          <Heading level={2}>Awaiting status</Heading>
          <BookingRows bookings={awaiting} update={data.update} />
        </>
      )}
    </div>
  )
}
type Schedule = { weeklyHours: WorkingHours[]; exceptions: DayException[] }
export function StaffHours() {
  const [schedule, setSchedule] = useState<Schedule>({
    weeklyHours: [],
    exceptions: [],
  })
  const [draft, setDraft] = useState<DayException>({
    date: "",
    closed: true,
    start: null,
    end: null,
    note: null,
  })
  const [saving, setSaving] = useState(false)
  useEffect(() => {
    api<Schedule>("/staff/schedule", { token: token() }).then(setSchedule)
  }, [])
  function patchDay(
    day: Day,
    enabled: boolean,
    field?: "start" | "end",
    value?: string,
  ) {
    setSchedule((current) => {
      const existing = current.weeklyHours.find((hours) => hours.day === day)
      const rest = current.weeklyHours.filter((hours) => hours.day !== day)
      if (!enabled) return { ...current, weeklyHours: rest }
      return {
        ...current,
        weeklyHours: [
          ...rest,
          {
            day,
            start: field === "start" ? value! : existing?.start || "10:00",
            end: field === "end" ? value! : existing?.end || "18:00",
          },
        ],
      }
    })
  }
  async function save() {
    setSaving(true)
    setSchedule(
      await api<Schedule>("/staff/schedule", {
        method: "PUT",
        token: token(),
        body: JSON.stringify(schedule),
      }),
    )
    setSaving(false)
  }
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>Set the rhythm</Eyebrow>
          <Heading level={1}>My hours.</Heading>
        </div>
        <Button loading={saving} onClick={save}>
          Save changes
        </Button>
      </div>
      <div className="hours-panel">
        {allDays.map((day) => {
          const item = schedule.weeklyHours.find((hours) => hours.day === day)
          return (
            <div className="hours-row" key={day}>
              <Checkbox
                className="day-toggle"
                checked={!!item}
                onChange={(e) => patchDay(day, e.target.checked)}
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
                    value={item.start}
                    onChange={(e) =>
                      patchDay(day, true, "start", e.target.value)
                    }
                  />
                  <span>to</span>
                  <TimeInput
                    value={item.end}
                    onChange={(e) => patchDay(day, true, "end", e.target.value)}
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
          <div className="exception-form">
            <Input
              label="Date"
              type="date"
              value={draft.date}
              onChange={(e) => setDraft({ ...draft, date: e.target.value })}
            />
            <Select
              label="Availability"
              value={draft.closed ? "closed" : "custom"}
              onChange={(e) =>
                setDraft({
                  ...draft,
                  closed: e.target.value === "closed",
                  start: e.target.value === "closed" ? null : "10:00",
                  end: e.target.value === "closed" ? null : "17:00",
                })
              }
            >
              <option value="closed">Day off</option>
              <option value="custom">Custom hours</option>
            </Select>
            <Input
              label="Note"
              value={draft.note || ""}
              onChange={(e) =>
                setDraft({ ...draft, note: e.target.value || null })
              }
            />
            <Button
              variant="secondary"
              onClick={() => {
                if (draft.date)
                  setSchedule({
                    ...schedule,
                    exceptions: [
                      ...schedule.exceptions.filter(
                        (item) => item.date !== draft.date,
                      ),
                      draft,
                    ],
                  })
              }}
            >
              <Plus /> Add
            </Button>
          </div>
          <div className="exception-list">
            {schedule.exceptions.map((item) => (
              <div key={item.date}>
                <span>
                  <strong>{item.date}</strong>
                  <small>
                    {item.closed ? "Day off" : `${item.start}–${item.end}`} ·{" "}
                    {item.note || "No note"}
                  </small>
                </span>
                <BareButton
                  onClick={() =>
                    setSchedule({
                      ...schedule,
                      exceptions: schedule.exceptions.filter(
                        (exception) => exception.date !== item.date,
                      ),
                    })
                  }
                >
                  <Trash2 />
                </BareButton>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  )
}
export function AdminOverview() {
  const [stats, setStats] = useState<AdminStats | null>(null)
  const [error, setError] = useState("")
  useEffect(() => {
    api<AdminStats>("/admin/stats?from=2026-01-01&to=2026-12-31", {
      token: token(),
    })
      .then(setStats)
      .catch((reason) => setError(reason.message))
  }, [])
  if (error)
    return (
      <div className="dashboard-content">
        <p className="form-error">{error}</p>
      </div>
    )
  if (!stats)
    return (
      <div className="dashboard-content">
        <div className="spinner" />
      </div>
    )
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>This week</Eyebrow>
          <Heading level={1}>Shop overview.</Heading>
        </div>
      </div>
      <div className="stat-grid">
        <div>
          <span>Bookings</span>
          <strong>{stats.bookings}</strong>
          <small>this week</small>
        </div>
        <div>
          <span>Revenue</span>
          <strong>{formatMoney(stats.revenue)}</strong>
          <small>done bookings</small>
        </div>
        <div>
          <span>No-shows</span>
          <strong>{stats.noShows}</strong>
          <small>{stats.busiestBarber?.name || "No busiest barber"}</small>
        </div>
      </div>
      <Heading level={2}>Per barber</Heading>
      <div className="booking-table">
        {stats.perBarber.map((row) => (
          <article key={row.barberId}>
            <div>
              <Heading level={3}>{row.name}</Heading>
              <p>
                {row.bookings} bookings · {row.done} done · {row.noShows}{" "}
                no-shows
              </p>
            </div>
            <strong>{formatMoney(row.revenue)}</strong>
          </article>
        ))}
      </div>
    </div>
  )
}
export function AdminBookings() {
  const data = useBookings(true)
  const [status, setStatus] = useState("")
  const [barber, setBarber] = useState("")
  const [from, setFrom] = useState("")
  const [to, setTo] = useState("")
  const filtered = useMemo(
    () =>
      data.bookings.filter(
        (item) =>
          (!status || item.status === status) &&
          (!barber || item.barberId === barber) &&
          (!from || item.date >= from) &&
          (!to || item.date <= to),
      ),
    [data.bookings, status, barber, from, to],
  )
  const barbers = Array.from(
    new Map(data.bookings.map((item) => [item.barberId, item.barberName])),
  )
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
          {barbers.map(([id, name]) => (
            <option key={id} value={id}>
              {name}
            </option>
          ))}
        </Select>
        <Select
          label="Status"
          value={status}
          onChange={(e) => setStatus(e.target.value)}
        >
          <option value="">All</option>
          {["BOOKED", "DONE", "NO_SHOW", "CANCELLED"].map((item) => (
            <option key={item}>{item}</option>
          ))}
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
      {data.loading ? (
        <div className="spinner" />
      ) : (
        <BookingRows bookings={filtered} update={data.update} />
      )}
    </div>
  )
}
export function AdminServices() {
  const [items, setItems] = useState<Service[]>([])
  const empty = {
    name: "",
    description: "",
    price: 28,
    label: "",
    palette: "blue",
  }
  const [draft, setDraft] = useState(empty)
  const [editing, setEditing] = useState("")
  const load = () =>
    api<Service[]>("/admin/services", { token: token() }).then(setItems)
  useEffect(() => {
    load()
  }, [])
  async function save(event: FormEvent) {
    event.preventDefault()
    await api(editing ? `/admin/services/${editing}` : "/admin/services", {
      method: editing ? "PUT" : "POST",
      token: token(),
      body: JSON.stringify(draft),
    })
    setDraft(empty)
    setEditing("")
    load()
  }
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
          value={draft.name}
          onChange={(e) => setDraft({ ...draft, name: e.target.value })}
        />
        <Input
          label="Description"
          required
          value={draft.description}
          onChange={(e) => setDraft({ ...draft, description: e.target.value })}
        />
        <Input
          label="Price EUR"
          type="number"
          required
          value={draft.price}
          onChange={(e) =>
            setDraft({ ...draft, price: Number(e.target.value) })
          }
        />
        <Input
          label="Label"
          required
          value={draft.label}
          onChange={(e) => setDraft({ ...draft, label: e.target.value })}
        />
        <Select
          label="Palette"
          value={draft.palette}
          onChange={(e) => setDraft({ ...draft, palette: e.target.value })}
        >
          {["blue", "sunset", "lime", "mint", "violet"].map((item) => (
            <option key={item}>{item}</option>
          ))}
        </Select>
        <Button type="submit">
          <Plus /> {editing ? "Save service" : "Add service"}
        </Button>
      </form>
      <div className="booking-table">
        {items.map((item) => (
          <article key={item.id}>
            <div>
              <Heading level={3}>
                {item.name} · {formatMoney(item.price)}
              </Heading>
              <p>
                {item.label} · {item.palette} · {item.description}
              </p>
            </div>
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
                }}
              >
                Edit
              </Button>
              <Button
                variant="ghost"
                onClick={async () => {
                  await api(`/admin/services/${item.id}`, {
                    method: "DELETE",
                    token: token(),
                  })
                  load()
                }}
              >
                Hide
              </Button>
            </div>
          </article>
        ))}
      </div>
    </div>
  )
}
export function AdminBarbers() {
  const [items, setItems] = useState<AdminBarber[]>([])
  const [loginId, setLoginId] = useState("")
  const [username, setUsername] = useState("")
  const [password, setPassword] = useState("")
  const emptyBarber: Omit<AdminBarber, "id"> = {
    name: "",
    handle: "",
    specialty: "",
    bio: "",
    photoUrl: null,
    accent: "red",
    weeklyHours: [],
    exceptions: [],
  }
  const [draft, setDraft] = useState(emptyBarber)
  const [editing, setEditing] = useState("")
  const [exception, setException] = useState<DayException>({
    date: "",
    closed: true,
    start: null,
    end: null,
    note: null,
  })
  const load = () =>
    api<AdminBarber[]>("/admin/barbers", { token: token() }).then(setItems)
  useEffect(() => {
    load()
  }, [])
  async function save(event: FormEvent) {
    event.preventDefault()
    await api(editing ? `/admin/barbers/${editing}` : "/admin/barbers", {
      method: editing ? "PUT" : "POST",
      token: token(),
      body: JSON.stringify(draft),
    })
    setDraft(emptyBarber)
    setEditing("")
    load()
  }
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>Six chairs</Eyebrow>
          <Heading level={1}>Barbers.</Heading>
        </div>
      </div>
      <form className="details-form admin-form" onSubmit={save}>
        <Heading level={3}>{editing ? "Edit barber" : "Add barber"}</Heading>
        <Input
          label="Name"
          required
          value={draft.name}
          onChange={(e) => setDraft({ ...draft, name: e.target.value })}
        />
        <Input
          label="Handle"
          required
          value={draft.handle}
          onChange={(e) => setDraft({ ...draft, handle: e.target.value })}
        />
        <Input
          label="Specialty"
          required
          value={draft.specialty}
          onChange={(e) => setDraft({ ...draft, specialty: e.target.value })}
        />
        <Textarea
          label="Bio"
          required
          value={draft.bio}
          onChange={(e) => setDraft({ ...draft, bio: e.target.value })}
        />
        <Input
          label="Photo URL"
          type="url"
          value={draft.photoUrl || ""}
          onChange={(e) =>
            setDraft({ ...draft, photoUrl: e.target.value || null })
          }
        />
        <Select
          label="Accent"
          value={draft.accent}
          onChange={(e) =>
            setDraft({
              ...draft,
              accent: e.target.value as AdminBarber["accent"],
            })
          }
        >
          {["red", "orange", "yellow", "green", "cyan", "purple"].map(
            (item) => (
              <option key={item}>{item}</option>
            ),
          )}
        </Select>
        <Heading level={3}>Weekly hours</Heading>
        <div className="hours-panel">
          {allDays.map((day) => {
            const hours = draft.weeklyHours.find((item) => item.day === day)
            return (
              <div className="hours-row" key={day}>
                <Checkbox
                  className="day-toggle"
                  checked={!!hours}
                  onChange={(event) =>
                    setDraft({
                      ...draft,
                      weeklyHours: event.target.checked
                        ? [
                            ...draft.weeklyHours,
                            { day, start: "10:00", end: "18:00" },
                          ]
                        : draft.weeklyHours.filter((item) => item.day !== day),
                    })
                  }
                  label={
                    <>
                      <span />
                      <strong>{dayNames[day]}</strong>
                    </>
                  }
                />
                {hours ? (
                  <div>
                    <TimeInput
                      value={hours.start}
                      onChange={(event) =>
                        setDraft({
                          ...draft,
                          weeklyHours: draft.weeklyHours.map((item) =>
                            item.day === day
                              ? { ...item, start: event.target.value }
                              : item,
                          ),
                        })
                      }
                    />
                    <span>to</span>
                    <TimeInput
                      value={hours.end}
                      onChange={(event) =>
                        setDraft({
                          ...draft,
                          weeklyHours: draft.weeklyHours.map((item) =>
                            item.day === day
                              ? { ...item, end: event.target.value }
                              : item,
                          ),
                        })
                      }
                    />
                  </div>
                ) : (
                  <em>Off</em>
                )}
              </div>
            )
          })}
        </div>
        <Heading level={3}>Date exceptions</Heading>
        <Input
          label="Exception date"
          type="date"
          value={exception.date}
          onChange={(event) =>
            setException({ ...exception, date: event.target.value })
          }
        />
        <Select
          label="Exception availability"
          value={exception.closed ? "closed" : "custom"}
          onChange={(event) =>
            setException({
              ...exception,
              closed: event.target.value === "closed",
              start: event.target.value === "closed" ? null : "10:00",
              end: event.target.value === "closed" ? null : "17:00",
            })
          }
        >
          <option value="closed">Day off</option>
          <option value="custom">Custom hours</option>
        </Select>
        {!exception.closed ? (
          <div className="exception-times">
            <TimeInput
              value={exception.start || "10:00"}
              onChange={(event) =>
                setException({ ...exception, start: event.target.value })
              }
            />
            <span>to</span>
            <TimeInput
              value={exception.end || "17:00"}
              onChange={(event) =>
                setException({ ...exception, end: event.target.value })
              }
            />
          </div>
        ) : null}
        <Input
          label="Exception note"
          value={exception.note || ""}
          onChange={(event) =>
            setException({ ...exception, note: event.target.value || null })
          }
        />
        <Button
          type="button"
          variant="secondary"
          disabled={!exception.date}
          onClick={() => {
            setDraft({
              ...draft,
              exceptions: [
                ...draft.exceptions.filter(
                  (item) => item.date !== exception.date,
                ),
                exception,
              ],
            })
            setException({
              date: "",
              closed: true,
              start: null,
              end: null,
              note: null,
            })
          }}
        >
          Add exception
        </Button>
        <div className="exception-list">
          {draft.exceptions.map((item) => (
            <div key={item.date}>
              <span>
                <strong>{item.date}</strong>
                <small>{item.note || "Day off"}</small>
              </span>
              <BareButton
                type="button"
                onClick={() =>
                  setDraft({
                    ...draft,
                    exceptions: draft.exceptions.filter(
                      (current) => current.date !== item.date,
                    ),
                  })
                }
              >
                <Trash2 />
              </BareButton>
            </div>
          ))}
        </div>
        <Button type="submit">
          <Plus /> {editing ? "Save barber" : "Add barber"}
        </Button>
      </form>
      <div className="booking-table">
        {items.map((item) => (
          <article key={item.id}>
            <div>
              <Heading level={3}>
                {item.name} <small>{item.handle}</small>
              </Heading>
              <p>
                {item.specialty} · {item.accent} · {item.weeklyHours.length}{" "}
                working days · {item.exceptions.length} exceptions
              </p>
              <p>{item.bio}</p>
            </div>
            <div className="row-actions">
              <Button
                variant="secondary"
                onClick={() => {
                  setEditing(item.id)
                  setDraft({
                    name: item.name,
                    handle: item.handle,
                    specialty: item.specialty,
                    bio: item.bio,
                    photoUrl: item.photoUrl,
                    accent: item.accent,
                    weeklyHours: item.weeklyHours,
                    exceptions: item.exceptions,
                  })
                }}
              >
                Edit
              </Button>
              <Button variant="secondary" onClick={() => setLoginId(item.id)}>
                Create / reset login
              </Button>
              <Button
                variant="danger"
                onClick={async () => {
                  await api(`/admin/barbers/${item.id}`, {
                    method: "DELETE",
                    token: token(),
                  })
                  load()
                }}
              >
                Deactivate
              </Button>
            </div>
          </article>
        ))}
      </div>
      {loginId ? (
        <form
          className="details-form admin-form"
          onSubmit={async (event) => {
            event.preventDefault()
            await api(`/admin/barbers/${loginId}/login`, {
              method: "POST",
              token: token(),
              body: JSON.stringify({ username, password }),
            })
            setLoginId("")
            setUsername("")
            setPassword("")
          }}
        >
          <Heading level={3}>Barber login</Heading>
          <Input
            label="Username"
            required
            value={username}
            onChange={(e) => setUsername(e.target.value)}
          />
          <Input
            label="Password"
            type="password"
            required
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
          <Button type="submit">Save login</Button>
        </form>
      ) : null}
    </div>
  )
}
export function AdminReviews() {
  const [pending, setPending] = useState<AdminReview[]>([])
  const [approved, setApproved] = useState<AdminReview[]>([])
  const load = () =>
    Promise.all([
      api<AdminReview[]>("/admin/reviews?status=pending", { token: token() }),
      api<AdminReview[]>("/admin/reviews?status=approved", { token: token() }),
    ]).then(([p, a]) => {
      setPending(p)
      setApproved(a)
    })
  useEffect(() => {
    load()
  }, [])
  const list = (title: string, items: AdminReview[]) => (
    <>
      <Heading level={2}>{title}</Heading>
      <div className="booking-table">
        {items.length ? (
          items.map((item) => (
            <article key={item.id}>
              <div>
                <Heading level={3}>
                  {item.name} · {item.rating}/5
                </Heading>
                <p>{item.text}</p>
              </div>
              <div className="row-actions">
                {!item.approved ? (
                  <Button
                    variant="secondary"
                    onClick={async () => {
                      await api(`/admin/reviews/${item.id}`, {
                        method: "PATCH",
                        token: token(),
                        body: JSON.stringify({ approved: true }),
                      })
                      load()
                    }}
                  >
                    Approve
                  </Button>
                ) : null}
                <Button
                  variant="danger"
                  onClick={async () => {
                    await api(`/admin/reviews/${item.id}`, {
                      method: "DELETE",
                      token: token(),
                    })
                    load()
                  }}
                >
                  Delete
                </Button>
              </div>
            </article>
          ))
        ) : (
          <div className="empty-state">
            <p>No reviews here.</p>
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
      {list("Pending", pending)}
      {list("Approved", approved)}
    </div>
  )
}
export function AdminMessages() {
  const [items, setItems] = useState<Message[]>([])
  const load = () =>
    api<Message[]>("/admin/messages", { token: token() }).then(setItems)
  useEffect(() => {
    load()
  }, [])
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>Inbox</Eyebrow>
          <Heading level={1}>Messages.</Heading>
        </div>
      </div>
      {items.length ? (
        <div className="booking-table">
          {items.map((item) => (
            <article key={item.id}>
              <div>
                <Heading level={3}>{item.name}</Heading>
                <p>
                  {item.contact} · {item.createdAt}
                </p>
                <p>{item.text}</p>
              </div>
              <Button
                variant={item.read ? "ghost" : "secondary"}
                onClick={async () => {
                  await api(`/admin/messages/${item.id}`, {
                    method: "PATCH",
                    token: token(),
                    body: JSON.stringify({ read: !item.read }),
                  })
                  load()
                }}
              >
                {item.read ? "Mark unread" : "Mark read"}
              </Button>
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
