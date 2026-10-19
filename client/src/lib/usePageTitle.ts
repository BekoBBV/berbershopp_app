import { useEffect } from "react"

const SITE = "Fade Street"
export const HOME_TITLE = "Fade Street — Plovdiv Barbershop"

/** Sets the browser tab title, e.g. "Pick a time · Fade Street"; no title means the home title. */
export function usePageTitle(title?: string) {
  useEffect(() => {
    document.title = title ? `${title} · ${SITE}` : HOME_TITLE
  }, [title])
}
