export type Accent = "red" | "orange" | "yellow" | "green" | "cyan" | "purple"
export type Day = "MONDAY" | "TUESDAY" | "WEDNESDAY" | "THURSDAY" | "FRIDAY" | "SATURDAY" | "SUNDAY"

export type Service = {
  id: string
  name: string
  description: string
  price: number
  label: string
  palette: string
}
export type WorkingHours = { day: Day; start: string; end: string }
export type DayException = {
  date: string
  closed: boolean
  start: string | null
  end: string | null
  note: string | null
}
export type Barber = {
  id: string
  name: string
  handle: string
  specialty: string
  bio: string
  photoUrl: string | null
  accent: Accent
  weeklyHours: WorkingHours[]
}
export type Review = {
  id: string
  name: string
  rating: number
  text: string
  createdAt: string
}
export type BookingStatus = "BOOKED" | "CANCELLED" | "DONE" | "NO_SHOW"
export type Booking = {
  code: string
  status: BookingStatus
  serviceName: string
  barberId: string
  barberName: string
  date: string
  time: string
  startsAt: string
  endsAt: string
  price: number
  customerName: string | null
  phoneMasked: string | null
  notes: string | null
  cancellable: boolean
  cancelDeadline: string
}
export type StaffBooking = {
  id: string
  code: string
  status: BookingStatus
  serviceName: string
  barberId: string
  barberName: string
  date: string
  time: string
  startsAt: string
  endsAt: string
  price: number
  customerName: string | null
  phone: string | null
  email: string | null
  notes: string | null
  anonymized: boolean
  awaitingStatus: boolean
}
export type Message = {
  id: string
  name: string
  contact: string
  text: string
  read: boolean
  createdAt: string
}
export type Availability = {
  serviceId: string
  barberId: string | null
  days: {
    date: string
    slots: { time: string; startsAt: string; freeBarbers: number }[]
  }[]
}
export type ApiErrorBody = {
  status: number
  title: string
  detail: string
  errors?: Record<string, string>
}
export type AuthUser = {
  username: string
  role: "ADMIN" | "BARBER"
  barberId: string | null
}
export type LoginResponse = { token: string; user: AuthUser }
export type AdminStats = {
  bookings: number
  done: number
  noShows: number
  cancelled: number
  revenue: number
  busiestBarber: { id: string; name: string; bookings: number } | null
  perBarber: {
    barberId: string
    name: string
    bookings: number
    done: number
    noShows: number
    revenue: number
  }[]
}
export type AdminBarber = Barber & { exceptions: DayException[] }
export type AdminReview = Review & { approved: boolean }
