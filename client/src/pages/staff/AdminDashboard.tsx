import { useState } from "react"
import { ChevronLeft, ChevronRight } from "lucide-react"
import { Button, Eyebrow, Heading, Input, Select } from "../../components/ui"
import { formatMoney } from "../../lib/data"
import type { AdminBarber, AdminStats } from "../../lib/types"
import {
  addDays,
  formatDay,
  mondayOf,
  plural,
  shopToday,
  useBookings,
  useStaffLoad,
} from "../../features/staff/staffUtils"
import { BookingRows, Feedback, Loading } from "../../features/staff/StaffUi"

/** Admin: weekly overview with stats (/admin) and every booking with filters (/admin/bookings). */
export function AdminOverview() {
  const thisWeek = mondayOf(shopToday())
  const [week, setWeek] = useState(thisWeek)
  const { data: stats, error } = useStaffLoad<AdminStats>(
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
  const barbers = useStaffLoad<AdminBarber[]>("/admin/barbers")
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
