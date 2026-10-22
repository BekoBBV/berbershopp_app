import { Input, Select } from "../../components/ui"
import { ListToolbar, Pager } from "../../components/ListControls"
import { useListQuery } from "../../lib/paging"
import type { Page } from "../../lib/paging"
import type { AdminBarber } from "../../lib/types"
import { addDays, shopToday, useBookings, useStaffLoad } from "./staffUtils"
import { BookingRows, Feedback, Loading } from "./StaffUi"

const bookingSorts: [string, string][] = [
  ["date,asc", "Date: earliest first"],
  ["date,desc", "Date: latest first"],
  ["customer,asc", "Customer A–Z"],
  ["service,asc", "Service A–Z"],
  ["price,desc", "Price: high to low"],
  ["status,asc", "Status"],
]

/**
 * Searchable, sortable, paged bookings with date range and status filters: every booking for
 * the admin (with a barber filter), the barber's own bookings otherwise.
 */
export function BookingsBrowser({ admin }: { admin: boolean }) {
  const today = shopToday()
  const list = useListQuery({
    sort: "date,asc",
    filters: { from: addDays(today, -7), to: addDays(today, 30), status: "", barberId: "" },
  })
  const data = useBookings(`${admin ? "/admin" : "/staff"}/bookings?${list.query}`, admin)
  const barbers = useStaffLoad<Page<AdminBarber>>(admin ? "/admin/barbers?size=100&sort=name,asc" : null)
  return (
    <>
      <ListToolbar
        list={list}
        searchLabel="Search bookings"
        placeholder="Name, phone, email, code…"
        sorts={bookingSorts}
      >
        {admin ? (
          <Select
            label="Barber"
            value={list.filters.barberId}
            onChange={(e) => list.setFilter("barberId", e.target.value)}
          >
            <option value="">All</option>
            {(barbers.data?.items || []).map((item) => (
              <option key={item.id} value={item.id}>
                {item.name}
                {item.active ? "" : " (inactive)"}
              </option>
            ))}
          </Select>
        ) : null}
        <Select
          label="Status"
          value={list.filters.status}
          onChange={(e) => list.setFilter("status", e.target.value)}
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
          value={list.filters.from}
          onChange={(e) => list.setFilter("from", e.target.value)}
        />
        <Input
          label="To"
          type="date"
          value={list.filters.to}
          onChange={(e) => list.setFilter("to", e.target.value)}
        />
      </ListToolbar>
      <Feedback error={data.action.error || data.error} />
      {data.loading && !data.data ? (
        <Loading />
      ) : (
        <BookingRows bookings={data.bookings} update={data.update} busy={data.action.busy} />
      )}
      <Pager data={data.data} list={list} noun="booking" />
    </>
  )
}
