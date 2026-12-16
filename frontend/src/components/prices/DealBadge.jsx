import { DEAL_STATUS } from '../../lib/constants'

/** Indicador de oferta con color y texto (el color nunca es la única señal). */
export default function DealBadge({ status }) {
  const info = DEAL_STATUS[status]
  if (!info) return null
  const cls = info.tone === 'neutral' ? '' : `badge-${info.tone}`
  return (
    <span className={`badge badge-dot ${cls}`} title={info.description}>
      {info.label}
    </span>
  )
}

export function dealTone(status) {
  return DEAL_STATUS[status]?.tone || 'neutral'
}
