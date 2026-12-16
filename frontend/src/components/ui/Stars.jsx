import { Star } from 'lucide-react'

/** Puntuación de 1 a 5. Si recibe onChange es editable (y accesible como grupo de radio). */
export default function Stars({ value = 0, onChange, size = 16, label = 'Puntuación' }) {
  const current = value || 0
  if (!onChange) {
    return (
      <span className="stars" aria-label={current ? `${current} de 5 estrellas` : 'Sin puntuar'} role="img">
        {[1, 2, 3, 4, 5].map(n => (
          <Star key={n} size={size} fill={n <= current ? 'currentColor' : 'none'} className={n <= current ? '' : 'off'} />
        ))}
      </span>
    )
  }
  return (
    <span className="stars" role="radiogroup" aria-label={label}>
      {[1, 2, 3, 4, 5].map(n => (
        <button
          key={n}
          type="button"
          role="radio"
          aria-checked={n === current}
          aria-label={`${n} ${n === 1 ? 'estrella' : 'estrellas'}`}
          className={n <= current ? 'on' : ''}
          onClick={() => onChange(n === current ? null : n)}
        >
          <Star size={size} fill={n <= current ? 'currentColor' : 'none'} />
        </button>
      ))}
    </span>
  )
}
