const currencyFormatters = new Map()

export function formatPrice(value, currency = 'EUR') {
  if (value === null || value === undefined || value === '') return '—'
  const key = currency || 'EUR'
  if (!currencyFormatters.has(key)) {
    currencyFormatters.set(key, new Intl.NumberFormat('es-ES', { style: 'currency', currency: key }))
  }
  return currencyFormatters.get(key).format(Number(value))
}

export function formatSignedPrice(value, currency = 'EUR') {
  if (value === null || value === undefined) return '—'
  const n = Number(value)
  if (n === 0) return formatPrice(0, currency)
  return `${n > 0 ? '+' : '−'}${formatPrice(Math.abs(n), currency)}`
}

const dateFormatter = new Intl.DateTimeFormat('es-ES', { day: 'numeric', month: 'short', year: 'numeric' })
const dateTimeFormatter = new Intl.DateTimeFormat('es-ES', {
  day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit'
})

export function formatDate(value) {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '—' : dateFormatter.format(date)
}

export function formatDateTime(value) {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '—' : dateTimeFormatter.format(date)
}

const relative = new Intl.RelativeTimeFormat('es-ES', { numeric: 'auto' })

export function formatRelative(value) {
  if (!value) return 'nunca'
  const diff = (new Date(value).getTime() - Date.now()) / 1000
  const abs = Math.abs(diff)
  if (abs < 60) return 'hace un momento'
  if (abs < 3600) return relative.format(Math.round(diff / 60), 'minute')
  if (abs < 86400) return relative.format(Math.round(diff / 3600), 'hour')
  if (abs < 2592000) return relative.format(Math.round(diff / 86400), 'day')
  return formatDate(value)
}

export function yearOf(date) {
  if (!date) return null
  const y = new Date(date).getFullYear()
  return Number.isNaN(y) ? null : y
}
