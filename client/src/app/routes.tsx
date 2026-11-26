import { createBrowserRouter } from "react-router"
import { RootLayout } from "./RootLayout"
import Home from "../pages/Home"
import { StaffLogin } from "../pages/staff/StaffLogin"
import { AdminGuard, BarberGuard } from "../pages/staff/StaffLayout"
import { BarberBookings, BarberDashboard, StaffHours } from "../pages/staff/BarberPages"
import { AdminBookings, AdminOverview } from "../pages/staff/AdminDashboard"
import { AdminServices } from "../pages/staff/AdminServices"
import { AdminBarbers } from "../pages/staff/AdminBarbers"
import { AdminMessages, AdminReviews } from "../pages/staff/AdminInbox"
import { AdminUsers } from "../pages/staff/AdminUsers"
import {
  BarberStep,
  Confirmation,
  DetailsStep,
  ServiceStep,
  TimeStep,
} from "../pages/Booking"
import { CancellationLookup } from "../pages/Manage"
import { AccountRegister, AccountSignIn, MyBookings } from "../pages/Account"
import { NotFound } from "../pages/NotFound"

export const router = createBrowserRouter([
  {
  Component: RootLayout,
  children: [
  { path: "/", Component: Home },
  { path: "/book/service", Component: ServiceStep },
  { path: "/book/barber", Component: BarberStep },
  { path: "/book/time", Component: TimeStep },
  { path: "/book/details", Component: DetailsStep },
  { path: "/booking/confirmed", Component: Confirmation },
  { path: "/cancel", Component: CancellationLookup },
  { path: "/account", Component: MyBookings },
  { path: "/account/sign-in", Component: AccountSignIn },
  { path: "/account/register", Component: AccountRegister },
  { path: "/staff/login", Component: StaffLogin },
  {
    path: "/staff",
    Component: BarberGuard,
    children: [
      { index: true, Component: BarberDashboard },
      { path: "bookings", Component: BarberBookings },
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
      { path: "users", Component: AdminUsers },
    ],
  },
  { path: "*", Component: NotFound },
  ],
  },
])
