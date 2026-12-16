import { STATUS_LABELS } from '../../lib/constants'

export default function StatusBadge({ status, className = '' }) {
  if (!status) return null
  return <span className={`badge status-${status} ${className}`}>{STATUS_LABELS[status] || status}</span>
}
