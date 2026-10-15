import {
  createContext,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react"

type DraftSlot = {
  date: string
  time: string
  startsAt: string
  freeBarbers: number
}

type DraftCustomer = {
  name: string
  email: string
  phone: string
  notes: string
}

export type BookingDraft = {
  serviceId: string
  barberId: string
  slot: DraftSlot | null
  customer: DraftCustomer
}

const emptyDraft: BookingDraft = {
  serviceId: "",
  barberId: "",
  slot: null,
  customer: { name: "", email: "", phone: "", notes: "" },
}

type BookingContextValue = {
  draft: BookingDraft
  update: (patch: Partial<BookingDraft>) => void
  reset: () => void
}

const BookingContext = createContext<BookingContextValue | null>(null)

export function BookingProvider({ children }: { children: ReactNode }) {
  const [draft, setDraft] = useState<BookingDraft>(() => {
    try {
      const saved = sessionStorage.getItem("fade-street-booking")
      return saved
        ? { ...emptyDraft, ...JSON.parse(saved), customer: emptyDraft.customer }
        : emptyDraft
    } catch {
      return emptyDraft
    }
  })

  useEffect(() => {
    sessionStorage.setItem(
      "fade-street-booking",
      JSON.stringify({ ...draft, customer: emptyDraft.customer }),
    )
  }, [draft])

  const value = useMemo<BookingContextValue>(
    () => ({
      draft,
      update: (patch) => setDraft((current) => ({ ...current, ...patch })),
      reset: () => setDraft(emptyDraft),
    }),
    [draft],
  )

  return (
    <BookingContext.Provider value={value}>{children}</BookingContext.Provider>
  )
}

export function useBooking() {
  const value = useContext(BookingContext)
  if (!value) throw new Error("useBooking must be used inside BookingProvider")
  return value
}
