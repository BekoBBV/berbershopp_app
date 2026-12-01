import type { ReactNode } from "react"

/*
 * The hero art: big barber scissors next to a hair clipper, drawn as die-cut stickers (a
 * paper-coloured outline around each tool) in the shop's colours. Each SVG draws its outline
 * first (its shapes again with a thick paper stroke), then the tool itself. No filters, so it
 * stays cheap to paint while scrolling.
 */

// The same scissors shape as the service cards: two blades, the shanks and two finger rings
const blades = "M36 3C25 11 25 25 31 35l16 21 8-9zM64 3c11 8 11 22 5 32L53 56l-8-9z"
const shanks = "M54 54 37 71M46 54l17 17"
const rings = [28, 72]

function Scissors() {
  return (
    <svg className="tool tool-scissors" viewBox="-8 -8 116 116">
      <g className="s-cut">
        <path d={blades} />
        <path className="s-cut-line" d={shanks} />
        {rings.map((x) => (
          <circle key={x} className="s-cut-ring" cx={x} cy="80" r="12" />
        ))}
      </g>
      {/* Lime handles with a dark edge: a wider dark stroke under a lime one */}
      <path className="s-edge s-shank" d={shanks} />
      {rings.map((x) => (
        <circle key={x} className="s-edge s-ring" cx={x} cy="80" r="12" />
      ))}
      <path className="s-lime s-shank" d={shanks} />
      {rings.map((x) => (
        <circle key={x} className="s-lime s-ring" cx={x} cy="80" r="12" />
      ))}
      {/* Steel blades with a shine along each, and the pivot screw */}
      <path className="s-steel" d={blades} />
      <path className="s-shine" d="M34 9c-5 7-5 15-1 22M66 9c5 7 5 15 1 22" />
      <circle className="s-steel" cx="50" cy="50" r="6.5" />
      <circle className="s-screw" cx="50" cy="50" r="2.2" />
    </svg>
  )
}

const clipperBody = "M24 52h112l-8 184q-2 54-48 54t-48-54z"
const cord = "M80 288c0 26 30 22 34 48"

function Clipper() {
  return (
    <svg className="tool tool-clipper" viewBox="0 0 160 350">
      <g className="t-cut">
        <rect x="30" y="14" width="100" height="42" rx="6" />
        <rect x="6" y="74" width="28" height="14" rx="7" />
        <path d={clipperBody} />
        <path d={cord} className="t-cut-line" />
      </g>
      <path className="t-cord" d={cord} />
      <rect className="t-steel t-stroke" x="6" y="74" width="28" height="14" rx="7" />
      <rect className="t-steel t-stroke" x="30" y="14" width="100" height="42" rx="6" />
      <path
        className="t-line"
        d={Array.from({ length: 13 }, (_, i) => `M${38 + i * 7} 14v16`).join("")}
      />
      <path className="t-line" d="M32 38h96" />
      <path className="t-purple t-stroke" d={clipperBody} />
      <rect className="t-ink" x="26" y="50" width="108" height="14" rx="3" />
      <rect className="t-ink" x="64" y="94" width="32" height="62" rx="16" />
      <rect className="t-paper" x="71" y="102" width="18" height="22" rx="9" />
      <text className="t-logo" x="80" y="190" textAnchor="middle">
        FS
      </text>
      <path className="t-grip" d="M50 212h60M52 226h56M56 240h48M62 254h36" />
      <path className="t-shine-line" d="M42 74l-4 160" />
    </svg>
  )
}

export function BarberTools({ children }: { children?: ReactNode }) {
  return (
    <div className="tools">
      <div aria-hidden="true">
        <Clipper />
        <Scissors />
      </div>
      {children}
    </div>
  )
}
