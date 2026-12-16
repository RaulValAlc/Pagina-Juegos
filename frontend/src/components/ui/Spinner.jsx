import { Loader2 } from 'lucide-react'

export default function Spinner({ size = 18, label }) {
  return (
    <>
      <Loader2 size={size} className="spin" aria-hidden="true" />
      {label && <span className="sr-only">{label}</span>}
    </>
  )
}
