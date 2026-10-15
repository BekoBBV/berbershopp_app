import { createBrowserRouter } from "react-router"
import Home from "../pages/Home"
import {
  AdminBarbers,
  AdminBookings,
  AdminGuard,
  AdminMessages,
  AdminOverview,
  AdminReviews,
  AdminServices,
  BarberDashboard,
  BarberGuard,
  StaffHours,
  StaffLogin,
} from "../pages/Staff"
import {
  BarberStep,
  Confirmation,
  DetailsStep,
  ServiceStep,
  TimeStep,
} from "../pages/Booking"
import { CancellationLookup } from "../pages/Manage"
import { AppLink, Heading } from "../components/ui"

function NotFound() {
  return (
    <main className="result-page">
      <div className="result-card">
        <span className="error-code">404</span>
        <Heading level={1}>Wrong street.</Heading>
        <p>That page slipped out of the rotation.</p>
        <AppLink to="/" variant="primary">
          Back to the shop
        </AppLink>
      </div>
    </main>
  )
}

export const router = createBrowserRouter([
  { path: "/", Component: Home },
  { path: "/book/service", Component: ServiceStep },
  { path: "/book/barber", Component: BarberStep },
  { path: "/book/time", Component: TimeStep },
  { path: "/book/details", Component: DetailsStep },
  { path: "/booking/confirmed", Component: Confirmation },
  { path: "/cancel", Component: CancellationLookup },
  { path: "/staff/login", Component: StaffLogin },
  {
    path: "/staff",
    Component: BarberGuard,
    children: [
      { index: true, Component: BarberDashboard },
      { path: "hours", Component: StaffHours },
    ],
  },
  {
    path: "/admin",
    Component: AdminGuard,
    children: [
      { index: true, Component: AdminOverview },
      { path: "bookings", Component: AdminBookings },
      { path: "services", Component: AdminServices },
      { path: "barbers", Component: AdminBarbers },
      { path: "reviews", Component: AdminReviews },
      { path: "messages", Component: AdminMessages },
    ],
  },
  { path: "*", Component: NotFound },
])
