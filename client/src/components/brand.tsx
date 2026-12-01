import { Menu, Scissors, X } from "lucide-react"
import { useState, type ReactNode } from "react"
import { useCustomer } from "../lib/customer"
import { AppLink, Button } from "./ui"

/** A barber's round badge in their colour with their initials (scissors when there are none). */
export function BarberBadge({
  accent = "cyan",
  initials,
  size = "md",
}: {
  accent?: string
  initials?: string
  size?: "sm" | "md" | "lg"
}) {
  return (
    <div
      className={`barber-badge barber-badge-${size} accent-${accent}`}
      aria-hidden={!initials}
    >
      {initials ? <span>{initials}</span> : <Scissors />}
    </div>
  )
}

/** A service as a walk-in ticket: punched holes on both sides and a tear-off stub with the price. */
export function ServiceTicket({
  accent = "cyan",
  price,
  children,
  selected = false,
  className = "",
}: {
  accent?: string
  price: string
  children: ReactNode
  selected?: boolean
  className?: string
}) {
  return (
    <div
      className={`ticket accent-${accent} ${
        selected ? "is-selected" : ""
      } ${className}`}
    >
      <div className="ticket-body">{children}</div>
      <div className="ticket-stub">
        <span>One-hour slot</span>
        <strong>{price}</strong>
      </div>
    </div>
  )
}

export function SiteHeader() {
  const [open, setOpen] = useState(false)
  const customer = useCustomer()
  return (
    <header className="site-header">
      <AppLink to="/" className="brand" aria-label="Fade Street home">
        <Scissors className="size-5" />
        FADE <span>STREET</span>
      </AppLink>
      <nav
        className={`site-nav ${open ? "is-open" : ""}`}
        aria-label="Main navigation"
      >
        <AppLink to="/#services" onClick={() => setOpen(false)}>
          Services
        </AppLink>
        <AppLink to="/#barbers" onClick={() => setOpen(false)}>
          Barbers
        </AppLink>
        <AppLink to="/cancel" onClick={() => setOpen(false)}>
          Manage booking
        </AppLink>
        {customer ? (
          <AppLink
            to="/account"
            className="nav-account"
            onClick={() => setOpen(false)}
          >
            My account
          </AppLink>
        ) : (
          <AppLink to="/account/sign-in" onClick={() => setOpen(false)}>
            Sign in
          </AppLink>
        )}
        <AppLink to="/staff/login" onClick={() => setOpen(false)}>
          Staff
        </AppLink>
        <AppLink
          to="/book/service"
          variant="primary"
          onClick={() => setOpen(false)}
        >
          Book a cut
        </AppLink>
      </nav>
      <Button
        className="menu-button"
        variant="ghost"
        aria-label={open ? "Close menu" : "Open menu"}
        onClick={() => setOpen(!open)}
      >
        {open ? <X /> : <Menu />}
      </Button>
    </header>
  )
}

export function SiteFooter() {
  return (
    <footer className="footer">
      <div className="wrap">
        <span className="brand">
          <Scissors className="size-5" /> FADE <b>STREET</b>
        </span>
        <p>Original cuts. Plovdiv energy.</p>
        <div className="footer-links">
          <AppLink to="/cancel">Manage booking</AppLink>
          <AppLink to="/staff/login">Staff login</AppLink>
        </div>
      </div>
    </footer>
  )
}

export function GraffitiBackdrop() {
  return (
    <div className="graffiti" aria-hidden="true">
      <span>FADES</span>
      <span>STAY SHARP</span>
      <span>CUTS</span>
      <span>#1</span>
      <span>FRESH</span>
    </div>
  )
}
