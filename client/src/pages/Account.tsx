import { useState, type FormEvent, type ReactNode } from "react"
import { ArrowRight, LogOut, Scissors } from "lucide-react"
import { Navigate, useLocation, useNavigate } from "react-router"
import { SiteFooter, SiteHeader, SprayDisc } from "../components/brand"
import {
  AppLink,
  Button,
  Eyebrow,
  Heading,
  Input,
  StatusBadge,
} from "../components/ui"
import { Feedback } from "../features/staff/StaffUi"
import { accents, formatDay, useNow } from "../features/staff/staffUtils"
import { ApiError, api } from "../lib/api"
import { setCustomer, useCustomer } from "../lib/customer"
import { formatMoney, shop } from "../lib/data"
import type { Account, Booking, LoginResponse } from "../lib/types"
import { errorText, useLoad } from "../lib/useLoad"
import { usePageTitle } from "../lib/usePageTitle"
import {
  checkRegister,
  checkSignIn,
  useFieldChecks,
  type FieldErrors,
} from "../lib/validation"

/** Where to go after signing in: back to the booking form if the customer came from there. */
function useBackTo() {
  const state = useLocation().state as { back?: string } | null
  return state?.back?.startsWith("/") ? state.back : "/account"
}

/** The sign-in / sign-up frame: spray-can art on the left, the form on the right. */
function AccountFrame({
  tag,
  title,
  intro,
  children,
  note,
}: {
  tag: [string, string]
  title: string
  intro: string
  children: ReactNode
  note: ReactNode
}) {
  return (
    <main className="login-page">
      <div className="login-art" aria-hidden="true">
        <div className="login-tag">
          {tag[0]}
          <br />
          <span>{tag[1]}</span>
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
          <Eyebrow>Your account</Eyebrow>
          <Heading level={1}>{title}</Heading>
          <p>{intro}</p>
        </div>
        {children}
        <small>{note}</small>
      </section>
    </main>
  )
}

/** Signs a customer in after sign-in or sign-up; staff logins belong on the staff page. */
function useFinishSignIn() {
  const navigate = useNavigate()
  const back = useBackTo()
  return (result: LoginResponse) => {
    if (result.user.role !== "USER") return false
    setCustomer(result)
    navigate(back, { replace: true })
    return true
  }
}

/** /account/sign-in */
export function AccountSignIn() {
  usePageTitle("Sign in")
  const finish = useFinishSignIn()
  const back = useBackTo()
  const [email, setEmail] = useState("")
  const [password, setPassword] = useState("")
  const [error, setError] = useState<ReactNode>("")
  const [loading, setLoading] = useState(false)
  const checks = useFieldChecks(checkSignIn({ email, password }))
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!checks.canSubmit(event.currentTarget)) return
    setLoading(true)
    setError("")
    try {
      const result = await api<LoginResponse>("/auth/login", {
        method: "POST",
        body: JSON.stringify({ username: email, password }),
      })
      if (!finish(result))
        setError(
          <>
            That’s a staff login. Please use the{" "}
            <AppLink to="/staff/login">staff sign-in</AppLink>.
          </>,
        )
    } catch (reason) {
      setError(errorText(reason))
    } finally {
      setLoading(false)
    }
  }
  return (
    <AccountFrame
      tag={["CREW", "CLUB"]}
      title="Welcome back."
      intro="Sign in to book faster and see all your bookings in one place. No account? You can still book as a guest."
      note={
        <>
          New here?{" "}
          <AppLink to="/account/register" state={{ back }}>
            Create an account
          </AppLink>{" "}
          · Barbers and the owner use the{" "}
          <AppLink to="/staff/login">staff login</AppLink>.
        </>
      }
    >
      <form
        noValidate
        onSubmit={submit}
        onBlur={checks.onBlur}
        onChange={checks.onChange}
      >
        <Input
          label="Email"
          name="email"
          type="email"
          autoComplete="email"
          required
          maxLength={120}
          value={email}
          error={checks.errorFor("email")}
          onChange={(e) => setEmail(e.target.value)}
        />
        <Input
          label="Password"
          name="password"
          type="password"
          autoComplete="current-password"
          required
          maxLength={200}
          value={password}
          error={checks.errorFor("password")}
          onChange={(e) => setPassword(e.target.value)}
        />
        {error ? <p className="form-error">{error}</p> : null}
        <Button type="submit" loading={loading}>
          Sign in
        </Button>
      </form>
    </AccountFrame>
  )
}

/** /account/register */
export function AccountRegister() {
  usePageTitle("Create an account")
  const finish = useFinishSignIn()
  const back = useBackTo()
  const [form, setForm] = useState({ name: "", phone: "", email: "", password: "" })
  const [error, setError] = useState<ReactNode>("")
  const [serverErrors, setServerErrors] = useState<FieldErrors>({})
  const [loading, setLoading] = useState(false)
  const checks = useFieldChecks(checkRegister(form), serverErrors)
  const field = (name: keyof typeof form) => ({
    name,
    value: form[name],
    error: checks.errorFor(name),
    onChange: (e: { target: { value: string } }) =>
      setForm((f) => ({ ...f, [name]: e.target.value })),
  })
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!checks.canSubmit(event.currentTarget)) return
    setLoading(true)
    setError("")
    setServerErrors({})
    try {
      finish(
        await api<LoginResponse>("/auth/register", {
          method: "POST",
          body: JSON.stringify(form),
        }),
      )
    } catch (reason) {
      if (reason instanceof ApiError) setServerErrors(reason.errors || {})
      setError(
        reason instanceof ApiError && reason.code === "CONFLICT" ? (
          <>
            {reason.message}{" "}
            <AppLink to="/account/sign-in" state={{ back }}>
              Sign in
            </AppLink>
          </>
        ) : (
          errorText(reason)
        ),
      )
    } finally {
      setLoading(false)
    }
  }
  return (
    <AccountFrame
      tag={["FRESH", "FACES"]}
      title="Join the crew."
      intro="One account for all your bookings. We only use your phone for booking reminders."
      note={
        <>
          Already have an account?{" "}
          <AppLink to="/account/sign-in" state={{ back }}>
            Sign in
          </AppLink>
        </>
      }
    >
      <form
        noValidate
        onSubmit={submit}
        onBlur={checks.onBlur}
        onChange={checks.onChange}
      >
        <Input label="Name" autoComplete="name" required maxLength={60} {...field("name")} />
        <Input
          label="Phone"
          type="tel"
          autoComplete="tel"
          placeholder="0888 123 456"
          required
          maxLength={30}
          {...field("phone")}
        />
        <Input
          label="Email"
          type="email"
          autoComplete="email"
          required
          maxLength={120}
          {...field("email")}
        />
        <Input
          label="Password (8+ characters)"
          type="password"
          autoComplete="new-password"
          required
          minLength={8}
          maxLength={200}
          {...field("password")}
        />
        {error ? <p className="form-error">{error}</p> : null}
        <Button type="submit" loading={loading}>
          Create account
        </Button>
      </form>
    </AccountFrame>
  )
}

/** /account: the signed-in customer's bookings. */
export function MyBookings() {
  usePageTitle("My bookings")
  const customer = useCustomer()
  const navigate = useNavigate()
  const token = customer?.token
  const account = useLoad<Account>(token ? "/account" : null, token)
  const list = useLoad<Booking[]>(token ? "/account/bookings" : null, token)
  const [busy, setBusy] = useState("")
  const [feedback, setFeedback] = useState({ error: "", notice: "" })
  const now = useNow()
  // Signing out: go home, not to the sign-in page this guard would otherwise show
  const [leaving, setLeaving] = useState(false)
  if (!customer && leaving) return null
  if (!customer) return <Navigate to="/account/sign-in" replace state={{ back: "/account" }} />

  const all = list.data ?? []
  const isUpcoming = (b: Booking) => b.status === "BOOKED" && new Date(b.endsAt).getTime() > now
  const upcoming = all.filter(isUpcoming).reverse() // soonest first
  const past = all.filter((b) => !isUpcoming(b))

  async function cancel(booking: Booking) {
    if (!window.confirm(`Cancel ${booking.serviceName} on ${formatDay(booking.date)} at ${booking.time}?`)) return
    setBusy(booking.code)
    setFeedback({ error: "", notice: "" })
    try {
      await api(`/account/bookings/${encodeURIComponent(booking.code)}/cancel`, { method: "POST", token })
      setFeedback({ error: "", notice: "Cancelled. The time is free for someone else now." })
      list.reload()
    } catch (reason) {
      setFeedback({ error: errorText(reason), notice: "" })
    } finally {
      setBusy("")
    }
  }

  const rows = (bookings: Booking[], empty: ReactNode) =>
    bookings.length ? (
      <div className="booking-table account-bookings">
        {bookings.map((b) => (
          <article key={b.code} className={b.status === "CANCELLED" ? "is-cancelled" : ""}>
            <time dateTime={b.startsAt}>
              {formatDay(b.date)} · {b.time}
            </time>
            <div>
              <Heading level={3}>{b.serviceName}</Heading>
              <p>
                with {b.barberName ?? "the shop"} · {formatMoney(b.price)} · code {b.code}
              </p>
            </div>
            <StatusBadge status={b.status} />
            <div className="row-actions">
              {b.status === "BOOKED" && b.cancellable ? (
                <Button variant="ghost" loading={busy === b.code} disabled={!!busy} onClick={() => cancel(b)}>
                  Cancel
                </Button>
              ) : null}
              {b.status === "BOOKED" && !b.cancellable && isUpcoming(b) ? (
                <small>Call to cancel</small>
              ) : null}
              {b.status === "DONE" ? (
                <AppLink to="/book/service" variant="secondary">
                  Book again
                </AppLink>
              ) : null}
            </div>
          </article>
        ))}
      </div>
    ) : (
      <p className="account-empty">{empty}</p>
    )

  return (
    <main className="account-page">
      <SiteHeader />
      <div className="dashboard-content">
        <div className="dashboard-heading">
          <div>
            <Eyebrow>Your account</Eyebrow>
            <Heading level={1}>My bookings.</Heading>
            <p>
              Signed in as {account.data?.name ?? customer.user.name}
              {account.data ? ` · ${account.data.email} · ${account.data.phone}` : ""}
            </p>
          </div>
          <div className="row-actions">
            <AppLink to="/book/service" variant="primary">
              Book a chair <ArrowRight />
            </AppLink>
            <Button
              variant="secondary"
              onClick={() => {
                setLeaving(true)
                setCustomer(null)
                navigate("/")
              }}
            >
              Sign out <LogOut />
            </Button>
          </div>
        </div>
        <Feedback error={feedback.error || list.error} notice={feedback.notice} />
        {list.loading && !list.data ? (
          <p className="account-empty">Loading your bookings…</p>
        ) : (
          <>
            <Heading level={2}>Upcoming</Heading>
            {rows(
              upcoming,
              <>
                Nothing booked yet. <AppLink to="/book/service">Book a chair</AppLink> and it shows up here.
              </>,
            )}
            <Heading level={2}>Past</Heading>
            {rows(past, "Your past and cancelled bookings will show up here.")}
          </>
        )}
        <p className="account-note">
          You can cancel up to 2 hours before your appointment. Later than that? Call us on{" "}
          <a href={`tel:${shop.phone.replace(/\s/g, "")}`}>{shop.phone}</a>. Bookings you made as a
          guest are managed with their code under <AppLink to="/cancel">Manage booking</AppLink>.
        </p>
      </div>
      <SiteFooter />
    </main>
  )
}
