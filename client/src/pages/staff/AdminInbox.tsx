import { Button, Eyebrow, Heading } from "../../components/ui"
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
  const { data: items, error, reload } = useStaffLoad<AdminReview[]>("/admin/reviews")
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
  const { data: items, error, reload } = useStaffLoad<Message[]>("/admin/messages")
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
