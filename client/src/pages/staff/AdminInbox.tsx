import { ListToolbar, Pager } from "../../components/ListControls"
import { Button, Eyebrow, Heading, Select } from "../../components/ui"
import { useListQuery, type Page } from "../../lib/paging"
import type { AdminReview, Message } from "../../lib/types"
import {
  formatDateTime,
  send,
  useAction,
  useStaffLoad,
} from "../../features/staff/staffUtils"
import { Feedback, Loading } from "../../features/staff/StaffUi"

/** Admin: review moderation (/admin/reviews) and contact messages (/admin/messages). */
export function AdminReviews() {
  const list = useListQuery({ sort: "date,desc", filters: { status: "", minRating: "" } })
  const load = useStaffLoad<Page<AdminReview>>(`/admin/reviews?${list.query}`)
  const pending = useStaffLoad<Page<AdminReview>>("/admin/reviews?status=pending&size=1")
  const items = load.data?.items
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
      .then((ok) => {
        if (!ok) return
        load.reload()
        pending.reload()
      })
  }
  const waiting = pending.data?.totalItems ?? 0
  return (
    <div className="dashboard-content">
      <div className="dashboard-heading">
        <div>
          <Eyebrow>Moderation{waiting ? ` · ${waiting} waiting` : ""}</Eyebrow>
          <Heading level={1}>Reviews.</Heading>
        </div>
      </div>
      <ListToolbar
        list={list}
        searchLabel="Search reviews"
        placeholder="Name or text…"
        sorts={[
          ["date,desc", "Newest first"],
          ["date,asc", "Oldest first"],
          ["rating,desc", "Most stars"],
          ["rating,asc", "Fewest stars"],
          ["name,asc", "Name A–Z"],
        ]}
      >
        <Select
          label="Status"
          value={list.filters.status}
          onChange={(e) => list.setFilter("status", e.target.value)}
        >
          <option value="">All</option>
          <option value="pending">Waiting for approval</option>
          <option value="approved">On the site</option>
        </Select>
        <Select
          label="Stars"
          value={list.filters.minRating}
          onChange={(e) => list.setFilter("minRating", e.target.value)}
        >
          <option value="">Any</option>
          {[5, 4, 3, 2].map((stars) => (
            <option key={stars} value={stars}>
              {stars === 5 ? "5 only" : `${stars} or more`}
            </option>
          ))}
        </Select>
      </ListToolbar>
      <Feedback error={action.error} />
      {!items ? (
        <Loading error={load.error} />
      ) : items.length ? (
        <div className="booking-table">
          {items.map((item) => (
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
              <span className={`status ${item.approved ? "status-done" : "status-awaiting"}`}>
                {item.approved ? "On the site" : "Waiting"}
              </span>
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
          ))}
        </div>
      ) : (
        <div className="empty-state">
          <p>No reviews match this search.</p>
        </div>
      )}
      <Pager data={load.data} list={list} noun="review" />
    </div>
  )
}

export function AdminMessages() {
  const list = useListQuery({ sort: "date,desc", filters: { read: "" } })
  const load = useStaffLoad<Page<Message>>(`/admin/messages?${list.query}`)
  const unreadLoad = useStaffLoad<Page<Message>>("/admin/messages?read=false&size=1")
  const items = load.data?.items
  const unread = unreadLoad.data?.totalItems ?? 0
  const action = useAction()
  const run = (item: Message, remove: boolean) => {
    if (remove && !window.confirm(`Delete the message from ${item.name}?`)) return
    action
      .run(item.id, () =>
        remove
          ? send(`/admin/messages/${item.id}`, "DELETE")
          : send(`/admin/messages/${item.id}`, "PATCH", { read: !item.read }),
      )
      .then((ok) => {
        if (!ok) return
        load.reload()
        unreadLoad.reload()
      })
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
      <ListToolbar
        list={list}
        searchLabel="Search messages"
        placeholder="Name, email, phone or text…"
        sorts={[
          ["date,desc", "Newest first"],
          ["date,asc", "Oldest first"],
          ["name,asc", "Name A–Z"],
        ]}
      >
        <Select
          label="Show"
          value={list.filters.read}
          onChange={(e) => list.setFilter("read", e.target.value)}
        >
          <option value="">All</option>
          <option value="false">Unread</option>
          <option value="true">Read</option>
        </Select>
      </ListToolbar>
      <Feedback error={action.error} />
      {!items ? (
        <Loading error={load.error} />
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
          <Heading level={3}>{list.q || list.filters.read ? "Nothing here." : "Inbox zero."}</Heading>
          <p>
            {list.q || list.filters.read
              ? "No messages match this search."
              : "New contact messages will land here."}
          </p>
        </div>
      )}
      <Pager data={load.data} list={list} noun="message" />
    </div>
  )
}
