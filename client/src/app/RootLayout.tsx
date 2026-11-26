import { useLayoutEffect } from "react"
import { Outlet, useLocation, useNavigationType } from "react-router"

/**
 * A new page opens at the top (instantly, before it is drawn, so e.g. the booking confirmation's
 * animation plays in view). Back/forward keep the browser's own position, and section links
 * (/#barbers) are left to the page that owns the section.
 */
function ScrollToTop() {
  const { pathname, hash } = useLocation()
  const navigationType = useNavigationType()
  useLayoutEffect(() => {
    if (navigationType !== "POP" && !hash) window.scrollTo({ top: 0, left: 0, behavior: "instant" })
  }, [pathname, hash, navigationType])
  return null
}

/** Wraps every page. */
export function RootLayout() {
  return (
    <>
      <ScrollToTop />
      <Outlet />
    </>
  )
}
