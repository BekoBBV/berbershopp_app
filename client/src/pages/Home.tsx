import { useEffect, useState, type FormEvent } from "react"
import {
  ArrowRight,
  Clock3,
  MapPin,
  ShieldCheck,
  Sparkles,
  Star,
} from "lucide-react"
import {
  GraffitiBackdrop,
  MiniDisc,
  SiteHeader,
  SprayDisc,
} from "../components/brand"
import {
  AppLink,
  Button,
  Eyebrow,
  Heading,
  Input,
  Textarea,
} from "../components/ui"
import { api } from "../lib/api"
import { formatMoney, shop } from "../lib/data"
import type { Barber, Review, Service } from "../lib/types"

const initials = (name: string) =>
  name
    .split(" ")
    .map((part) => part[0])
    .join("")
    .slice(0, 2)
const gallery = [
  [
    "https://images.unsplash.com/photo-1589985494639-69e60c82cab2?auto=format&fit=crop&w=900&q=80",
    "Fresh haircut in the shop",
  ],
  [
    "https://images.unsplash.com/photo-1770253980751-ba1ebc8fdf48?auto=format&fit=crop&w=900&q=80",
    "Barber shaping a client’s hair",
  ],
  [
    "https://images.unsplash.com/photo-1787008541480-5c3661657fa0?auto=format&fit=crop&w=900&q=80",
    "Detail work in the barber chair",
  ],
  [
    "https://images.unsplash.com/photo-1589985502143-057e63eef1c9?auto=format&fit=crop&w=900&q=80",
    "Finished cut",
  ],
  [
    "https://images.unsplash.com/photo-1788985375145-81da8cc731a2?auto=format&fit=crop&w=900&q=80",
    "Fade Street chair and mirror",
  ],
  [
    "https://images.unsplash.com/photo-1590360316066-357b23e0dd15?auto=format&fit=crop&w=900&q=80",
    "Classic barber chair",
  ],
]
const dayOrder = [
  "TUESDAY",
  "WEDNESDAY",
  "THURSDAY",
  "FRIDAY",
  "SATURDAY",
  "SUNDAY",
] as const
const dayLabel: Record<typeof dayOrder[number], string> = {
  TUESDAY: "Tue",
  WEDNESDAY: "Wed",
  THURSDAY: "Thu",
  FRIDAY: "Fri",
  SATURDAY: "Sat",
  SUNDAY: "Sun",
}

export default function Home() {
  const [services, setServices] = useState<Service[]>([])
  const [barbers, setBarbers] = useState<Barber[]>([])
  const [reviewData, setReviewData] = useState<{
    averageRating: number
    count: number
    reviews: Review[]
  } | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [reviewSent, setReviewSent] = useState(false)
  const [messageSent, setMessageSent] = useState(false)
  async function load() {
    setLoading(true)
    setError("")
    try {
      const [serviceData, barberData, reviews] = await Promise.all([
        api<Service[]>("/services"),
        api<Barber[]>("/barbers"),
        api<{ averageRating: number; count: number; reviews: Review[] }>(
          "/reviews",
        ),
      ])
      setServices(serviceData)
      setBarbers(barberData)
      setReviewData(reviews)
    } catch (reason) {
      setError(
        reason instanceof Error ? reason.message : "Could not load the shop.",
      )
    } finally {
      setLoading(false)
    }
  }
  useEffect(() => {
    load()
  }, [])
  useEffect(() => {
    const id = window.location.hash.slice(1)
    if (id)
      window.setTimeout(
        () =>
          document.getElementById(id)?.scrollIntoView({ behavior: "smooth" }),
        60,
      )
  }, [])
  async function sendReview(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    await api("/reviews", {
      method: "POST",
      body: JSON.stringify({
        name: data.get("name"),
        rating: Number(data.get("rating")),
        text: data.get("text"),
      }),
    })
    setReviewSent(true)
  }
  async function sendMessage(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    await api("/messages", {
      method: "POST",
      body: JSON.stringify({
        name: data.get("name"),
        contact: data.get("contact"),
        text: data.get("text"),
      }),
    })
    setMessageSent(true)
  }
  return (
    <main>
      <section className="hero">
        <GraffitiBackdrop />
        <SiteHeader />
        <div className="hero-grid wrap">
          <div className="hero-copy">
            <Eyebrow>Plovdiv cuts, remixed</Eyebrow>
            <Heading level={1}>
              Sharp cuts.
              <br />
              <span>Loud style.</span>
            </Heading>
            <p className="hero-lede">
              A neighborhood barbershop built for clean lines, good energy and
              cuts that hit different.
            </p>
            <div className="hero-actions">
              <AppLink to="/book/service" variant="primary">
                Book your chair <ArrowRight />
              </AppLink>
              <AppLink to="/#barbers" variant="secondary">
                Meet the crew
              </AppLink>
            </div>
            <div className="hero-meta">
              <span>
                <MapPin /> Plovdiv, BG
              </span>
              <span>
                <Clock3 /> Open Tue–Sun
              </span>
            </div>
          </div>
          <div
            className="hero-art"
            aria-label="Abstract spray can cap collection"
          >
            {barbers.map((barber, index) => (
              <div
                className={`hero-disc hero-disc-${index + 1}`}
                key={barber.id}
              >
                <SprayDisc accent={barber.accent} size="lg" />
              </div>
            ))}
            <span className="hero-sticker">
              WALK IN
              <br />
              STAND OUT
            </span>
          </div>
        </div>
      </section>
      {loading ? (
        <section className="section">
          <div className="loading-panel">
            <div className="spinner" />
            <p>Loading the shop…</p>
          </div>
        </section>
      ) : null}
      {error ? (
        <section className="section">
          <div className="error-panel">
            <Heading level={3}>The signal dropped.</Heading>
            <p>{error}</p>
            <Button onClick={load}>Try again</Button>
          </div>
        </section>
      ) : null}
      {!loading && !error ? (
        <>
          <section className="section services-section" id="services">
            <div className="wrap">
              <div className="section-heading">
                <div>
                  <Eyebrow>Pick your track</Eyebrow>
                  <Heading level={2}>The cut list</Heading>
                </div>
                <p>
                  Every service starts with a real consultation and ends with
                  the details dialed in.
                </p>
              </div>
              {services.length ? (
                <div className="service-grid">
                  {services.map((service) => (
                    <MiniDisc
                      key={service.id}
                      className={`palette-${service.palette}`}
                      label={service.label}
                    >
                      <div className="disc-window">
                        <span />
                      </div>
                      <div className="disc-copy">
                        <Heading level={3}>{service.name}</Heading>
                        <p>{service.description}</p>
                        <div>
                          <span>One-hour slot</span>
                          <strong>{formatMoney(service.price)}</strong>
                        </div>
                      </div>
                    </MiniDisc>
                  ))}
                </div>
              ) : (
                <div className="empty-state">
                  <Heading level={3}>No cuts on the list.</Heading>
                  <p>Please check back soon.</p>
                </div>
              )}
            </div>
          </section>
          <section className="section barber-section" id="barbers">
            <div className="wrap">
              <div className="section-heading">
                <div>
                  <Eyebrow>Six chairs, one frequency</Eyebrow>
                  <Heading level={2}>Meet the crew</Heading>
                </div>
                <p>
                  Different signatures. Same standard. Every barber offers every
                  service.
                </p>
              </div>
              <div className="barber-grid">
                {barbers.map((barber) => (
                  <article
                    className={`barber-card accent-${barber.accent}`}
                    key={barber.id}
                  >
                    <SprayDisc
                      accent={barber.accent}
                      initials={initials(barber.name)}
                      size="lg"
                    />
                    <span className="barber-handle">{barber.handle}</span>
                    <Heading level={3}>{barber.name}</Heading>
                    <strong>{barber.specialty}</strong>
                    <p>{barber.bio}</p>
                    <AppLink
                      to={`/book/barber?barber=${barber.id}`}
                      className="text-link"
                    >
                      Book with {barber.name.split(" ")[0]} <ArrowRight />
                    </AppLink>
                  </article>
                ))}
              </div>
            </div>
          </section>
          <section className="section how-section">
            <div className="wrap">
              <Eyebrow>Easy in, fresh out</Eyebrow>
              <Heading level={2}>Four steps. Zero hassle.</Heading>
              <div className="steps-row">
                {[
                  [
                    "01",
                    "Choose a cut",
                    "Pick the service that fits the reset.",
                  ],
                  [
                    "02",
                    "Find your barber",
                    "Choose your favorite or any open chair.",
                  ],
                  ["03", "Lock the time", "See seven days in shop time."],
                  ["04", "Show up", "We’ll hold the chair. Pay at the shop."],
                ].map(([n, t, x]) => (
                  <div className="how-step" key={n}>
                    <span>{n}</span>
                    <Heading level={3}>{t}</Heading>
                    <p>{x}</p>
                  </div>
                ))}
              </div>
            </div>
          </section>
          <section className="section reviews-section">
            <div className="wrap split-section">
              <div>
                <Eyebrow>Word on the street</Eyebrow>
                <Heading level={2}>
                  {reviewData?.averageRating.toFixed(1)} / 5
                </Heading>
                <p>{reviewData?.count} approved reviews</p>
                <div className="review-list">
                  {reviewData?.reviews.map((review) => (
                    <article key={review.id}>
                      <span>
                        {Array.from({ length: review.rating }, (_, i) => (
                          <Star key={i} />
                        ))}
                      </span>
                      <p>“{review.text}”</p>
                      <strong>{review.name}</strong>
                    </article>
                  ))}
                </div>
              </div>
              <form className="details-form" onSubmit={sendReview}>
                {reviewSent ? (
                  <div className="success-panel">
                    <Heading level={3}>Thanks!</Heading>
                    <p>Your review will appear after approval.</p>
                  </div>
                ) : (
                  <>
                    <Heading level={3}>Leave a review</Heading>
                    <Input name="name" label="Name" required />
                    <Input
                      name="rating"
                      label="Stars (1–5)"
                      type="number"
                      min="1"
                      max="5"
                      required
                    />
                    <Textarea
                      name="text"
                      label="Your review"
                      rows={4}
                      required
                    />
                    <Button type="submit">Send review</Button>
                  </>
                )}
              </form>
            </div>
          </section>
          <section className="section gallery-section">
            <div className="wrap">
              <Eyebrow>From the shop floor</Eyebrow>
              <Heading level={2}>Fade Street frames.</Heading>
              <div className="gallery-grid">
                {gallery.map(([src, alt]) => (
                  <img key={src} src={src} alt={alt} loading="lazy" />
                ))}
              </div>
            </div>
          </section>
          <section className="section visit-section">
            <div className="wrap visit-grid">
              <div>
                <Eyebrow>Come through</Eyebrow>
                <Heading level={2}>Your next cut lives here.</Heading>
                <p>{shop.address}</p>
                <p>
                  {shop.phone}
                  <br />
                  {shop.email}
                </p>
                <AppLink to="/book/service" variant="primary">
                  Book your chair <ArrowRight />
                </AppLink>
              </div>
              <div className="visit-panel">
                <div className="shop-fs-art">
                  <img
                    src="/fade-street-graffiti-logo.webp"
                    alt="Fade Street Barbershop graffiti logo"
                  />
                </div>
                <div className="visit-panel-copy">
                  <Sparkles className="visit-icon" />
                  <Heading level={3}>Shop hours</Heading>
                  <dl>
                    <div>
                      <dt>Mon</dt>
                      <dd>Closed</dd>
                    </div>
                    {dayOrder.map((day) => {
                      const hours = barbers
                        .flatMap((barber) => barber.weeklyHours)
                        .find((item) => item.day === day)
                      return (
                        <div key={day}>
                          <dt>{dayLabel[day]}</dt>
                          <dd>
                            {hours ? `${hours.start}–${hours.end}` : "Closed"}
                          </dd>
                        </div>
                      )
                    })}
                  </dl>
                  <span>
                    <ShieldCheck /> Online cancellation is free until 2 hours
                    before.
                  </span>
                </div>
              </div>
            </div>
          </section>
          <section className="section contact-section">
            <div className="wrap split-section">
              <div>
                <Eyebrow>Talk to us</Eyebrow>
                <Heading level={2}>Drop us a line.</Heading>
                <p>
                  Questions about the shop or your next cut? Send a message.
                </p>
              </div>
              <form className="details-form" onSubmit={sendMessage}>
                {messageSent ? (
                  <div className="success-panel">
                    <Heading level={3}>Message sent</Heading>
                  </div>
                ) : (
                  <>
                    <Input name="name" label="Name" required />
                    <Input name="contact" label="Email or phone" required />
                    <Textarea name="text" label="Message" rows={5} required />
                    <Button type="submit">Send message</Button>
                  </>
                )}
              </form>
            </div>
          </section>
        </>
      ) : null}
      <footer className="footer">
        <div className="wrap">
          <span className="brand">
            FADE <b>STREET</b>
          </span>
          <p>Original cuts. Plovdiv energy.</p>
          <div className="footer-links">
            <AppLink to="/cancel">Manage booking</AppLink>
            <AppLink to="/staff/login">Staff login</AppLink>
          </div>
        </div>
      </footer>
    </main>
  )
}
