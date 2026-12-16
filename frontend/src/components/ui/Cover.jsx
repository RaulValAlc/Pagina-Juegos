import { useState } from 'react'
import { Gamepad2 } from 'lucide-react'

/** Portada con carga diferida y alternativa si la imagen no existe o falla. */
export default function Cover({ src, alt, className = '', eager = false }) {
  const [failed, setFailed] = useState(false)
  if (!src || failed) {
    return (
      <div className={`cover-fallback ${className}`} role="img" aria-label={alt}>
        <Gamepad2 size={28} aria-hidden="true" />
      </div>
    )
  }
  return (
    <img
      className={className}
      src={src}
      alt={alt}
      loading={eager ? 'eager' : 'lazy'}
      decoding="async"
      referrerPolicy="no-referrer"
      onError={() => setFailed(true)}
    />
  )
}
