import { useEffect, useMemo, useState } from 'react'
import { LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, ReferenceLine } from 'recharts'
import { History, TrendingDown, TrendingUp, Table2, LineChart as LineIcon } from 'lucide-react'
import { catalogApi } from '../../api/endpoints'
import { getErrorMessage } from '../../lib/errors'
import { formatDate, formatDateTime, formatPrice, formatSignedPrice } from '../../lib/format'
import { Skeleton } from '../ui/Skeleton'
import { useTheme } from '../../context/ThemeContext'

const RANGES = [
  { value: '7d', label: '7 días' },
  { value: '30d', label: '30 días' },
  { value: '90d', label: '90 días' },
  { value: '1y', label: '1 año' },
  { value: 'all', label: 'Todo' }
]

// Paleta categórica validada (orden fijo; el color sigue a la tienda, no a su posición en el ranking).
const SERIES = {
  dark: ['#338ced', '#e76624', '#00a888', '#d28e05', '#e24d8b', '#0aac23', '#9887ef', '#eb6263'],
  light: ['#257de0', '#f47230', '#00b894', '#f2a600', '#ee7fac', '#008a17', '#6a4ce2', '#ec4647']
}

/** Historial de precios por tienda: líneas escalonadas, filtros de periodo y tiendas, tooltip y vista de tabla. */
export default function PriceHistoryChart({ catalogGameId, revision = 0 }) {
  const { theme } = useTheme()
  const [range, setRange] = useState('90d')
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [hidden, setHidden] = useState(() => new Set())
  const [view, setView] = useState('chart')

  useEffect(() => {
    let active = true
    setError(null)
    catalogApi.history(catalogGameId, range)
      .then(res => { if (active) setData(res) })
      .catch(err => { if (active) setError(getErrorMessage(err, 'No se ha podido cargar el historial')) })
    return () => { active = false }
  }, [catalogGameId, range, revision])

  const palette = SERIES[theme === 'light' ? 'light' : 'dark']
  // Color estable por tienda: orden alfabético de la clave, independiente del filtro.
  const colorOf = useMemo(() => {
    const keys = [...new Set((data?.stores || []).map(s => s.storeKey))].sort()
    return key => palette[keys.indexOf(key) % palette.length]
  }, [data, palette])

  const { rows, changes } = useMemo(() => buildRows(data, hidden), [data, hidden])
  const currency = data?.currency || 'EUR'
  const stats = data?.stats
  const visibleStores = (data?.stores || []).filter(s => !hidden.has(s.storeKey))

  const toggle = key => setHidden(prev => {
    const next = new Set(prev)
    next.has(key) ? next.delete(key) : next.add(key)
    return next
  })

  const css = getComputedStyle(document.documentElement)
  const axisColor = css.getPropertyValue('--text-faint').trim() || '#888'
  const gridColor = css.getPropertyValue('--border').trim() || '#333'

  return (
    <section className="card" aria-labelledby="history-title">
      <div className="chart-toolbar">
        <h2 id="history-title" className="card-title" style={{ margin: 0 }}><History size={18} /> Historial de precios</h2>
        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <div className="segmented" role="group" aria-label="Periodo">
            {RANGES.map(r => (
              <button key={r.value} aria-pressed={range === r.value} onClick={() => setRange(r.value)}>{r.label}</button>
            ))}
          </div>
          <div className="segmented" role="group" aria-label="Vista">
            <button aria-pressed={view === 'chart'} onClick={() => setView('chart')} aria-label="Gráfico"><LineIcon size={15} /></button>
            <button aria-pressed={view === 'table'} onClick={() => setView('table')} aria-label="Tabla"><Table2 size={15} /></button>
          </div>
        </div>
      </div>

      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {!data && !error && <Skeleton height={320} style={{ borderRadius: 8 }} />}

      {data && (
        <>
          <div className="price-summary">
            <Stat label="Precio más bajo actual" value={formatPrice(stats?.currentLowest, currency)} sub={stats?.currentLowestStore} />
            <Stat label="Mínimo registrado" value={formatPrice(stats?.recordedLow, currency)} sub={stats?.recordedLowAt ? formatDate(stats.recordedLowAt) : 'Sin datos'} tone="green" />
            <Stat label="Máximo registrado" value={formatPrice(stats?.recordedHigh, currency)} />
            <Stat label="Precio medio registrado" value={formatPrice(stats?.recordedAverage, currency)} />
            <Stat label="Vs. mínimo registrado" value={stats?.diffFromRecordedLow != null ? formatSignedPrice(stats.diffFromRecordedLow, currency) : '—'}
              tone={stats?.diffFromRecordedLow > 0 ? 'red' : stats?.diffFromRecordedLow === 0 ? 'green' : undefined} />
            {stats?.globalLow != null && <Stat label="Mínimo histórico global" value={formatPrice(stats.globalLow, currency)} sub={stats.globalLowSource} />}
          </div>
          <p className="tiny faint" style={{ marginTop: -8, marginBottom: 14 }}>
            «Registrado» = precios guardados por esta aplicación desde {stats?.recordedSince ? formatDate(stats.recordedSince) : 'que empezó a seguir el juego'}.
            Último registro: {stats?.lastRecordedAt ? formatDateTime(stats.lastRecordedAt) : '—'}.
            {stats?.globalLow != null && ' El mínimo global procede del proveedor externo indicado.'}
          </p>

          {data.stores.length === 0 ? (
            <p className="muted small" style={{ padding: '30px 0', textAlign: 'center' }}>
              Todavía no hay historial en este periodo. Los precios se registran automáticamente cada pocas horas
              mientras el juego esté en alguna lista de deseos.
            </p>
          ) : (
            <>
              {data.stores.length > 1 && (
                <div className="legend-toggles" role="group" aria-label="Tiendas visibles" style={{ marginBottom: 10 }}>
                  {data.stores.map(s => (
                    <button key={s.storeKey} className="legend-toggle" aria-pressed={!hidden.has(s.storeKey)} onClick={() => toggle(s.storeKey)}>
                      <span className="swatch" style={{ background: colorOf(s.storeKey) }} /> {s.storeName}
                    </button>
                  ))}
                </div>
              )}

              {view === 'chart' ? (
                <div className="chart-wrap" role="img" aria-label={`Evolución del precio por tienda (${RANGES.find(r => r.value === range).label}). Usa la vista de tabla para ver los valores.`}>
                  <ResponsiveContainer width="100%" height="100%">
                    <LineChart data={rows} margin={{ top: 8, right: 16, left: 4, bottom: 0 }}>
                      <CartesianGrid stroke={gridColor} strokeDasharray="0" vertical={false} />
                      <XAxis dataKey="t" type="number" scale="time" domain={['dataMin', 'dataMax']}
                        tickFormatter={v => new Date(v).toLocaleDateString('es-ES', { day: 'numeric', month: 'short' })}
                        stroke={axisColor} tick={{ fontSize: 12 }} tickLine={false} axisLine={false} minTickGap={36} />
                      <YAxis stroke={axisColor} tick={{ fontSize: 12 }} tickLine={false} axisLine={false} width={64}
                        tickFormatter={v => formatPrice(v, currency)} domain={['auto', 'auto']} />
                      {stats?.recordedLow != null && (
                        <ReferenceLine y={Number(stats.recordedLow)} stroke={axisColor} strokeDasharray="4 4"
                          label={{ value: 'Mínimo registrado', position: 'insideBottomLeft', fill: axisColor, fontSize: 11 }} />
                      )}
                      <Tooltip content={<ChartTooltip stores={visibleStores} colorOf={colorOf} currency={currency} />}
                        cursor={{ stroke: axisColor, strokeWidth: 1 }} />
                      {visibleStores.map(s => (
                        <Line key={s.storeKey} type="stepAfter" dataKey={s.storeKey} name={s.storeName}
                          stroke={colorOf(s.storeKey)} strokeWidth={2} dot={false} connectNulls
                          activeDot={{ r: 5, strokeWidth: 2, stroke: 'var(--surface)' }} isAnimationActive={false} />
                      ))}
                    </LineChart>
                  </ResponsiveContainer>
                </div>
              ) : (
                <HistoryTable stores={visibleStores} currency={currency} />
              )}

              {changes.length > 0 && (
                <div style={{ marginTop: 18 }}>
                  <div className="label" style={{ marginBottom: 6 }}>Últimos cambios de precio</div>
                  <ul className="change-list">
                    {changes.slice(0, 6).map((c, i) => (
                      <li key={i}>
                        <span>
                          {c.diff < 0 ? <TrendingDown size={14} className="text-green" /> : <TrendingUp size={14} className="text-red" />}{' '}
                          <strong>{c.store}</strong> <span className="faint">{formatDateTime(c.t)}</span>
                        </span>
                        <span className="tabular">
                          {formatPrice(c.from, currency)} → <strong>{formatPrice(c.to, currency)}</strong>{' '}
                          <span className={c.diff < 0 ? 'text-green' : 'text-red'}>({c.diff < 0 ? 'baja' : 'sube'} {formatPrice(Math.abs(c.diff), currency)})</span>
                        </span>
                      </li>
                    ))}
                  </ul>
                </div>
              )}
            </>
          )}
        </>
      )}
    </section>
  )
}

function Stat({ label, value, sub, tone }) {
  return (
    <div className="price-stat">
      <div className="label">{label}</div>
      <div className={`value ${tone ? `text-${tone}` : ''}`}>{value}</div>
      {sub && <div className="sub">{sub}</div>}
    </div>
  )
}

function ChartTooltip({ active, payload, label, stores, colorOf, currency }) {
  if (!active || !payload?.length) return null
  const row = payload[0].payload
  return (
    <div className="chart-tooltip">
      <div className="small faint">{formatDateTime(label)}</div>
      {stores.filter(s => row[s.storeKey] != null).sort((a, b) => row[a.storeKey] - row[b.storeKey]).map(s => (
        <div className="row" key={s.storeKey}>
          <span><span className="swatch" style={{ background: colorOf(s.storeKey) }} />{s.storeName}</span>
          <strong className="tabular">
            {formatPrice(row[s.storeKey], currency)}
            {row[`${s.storeKey}__cut`] > 0 && <span className="text-green"> -{row[`${s.storeKey}__cut`]}%</span>}
          </strong>
        </div>
      ))}
    </div>
  )
}

function HistoryTable({ stores, currency }) {
  const rows = stores.flatMap(s => s.points.map(p => ({ store: s.storeName, ...p }))).sort((a, b) => new Date(b.t) - new Date(a.t))
  return (
    <div style={{ maxHeight: 320, overflowY: 'auto' }}>
      <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: 13 }}>
        <thead>
          <tr style={{ textAlign: 'left', color: 'var(--text-faint)' }}>
            <th style={{ padding: 6 }}>Fecha</th><th style={{ padding: 6 }}>Tienda</th>
            <th style={{ padding: 6, textAlign: 'right' }}>Precio</th><th style={{ padding: 6, textAlign: 'right' }}>Descuento</th>
            <th style={{ padding: 6 }}>Origen</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((r, i) => (
            <tr key={i} style={{ borderTop: '1px solid var(--border)' }}>
              <td style={{ padding: 6 }}>{formatDateTime(r.t)}</td>
              <td style={{ padding: 6 }}>{r.store}</td>
              <td style={{ padding: 6, textAlign: 'right' }} className="tabular">{formatPrice(r.price, currency)}</td>
              <td style={{ padding: 6, textAlign: 'right' }}>{r.discountPercent ? `-${r.discountPercent}%` : '—'}</td>
              <td style={{ padding: 6 }} className="faint">{r.source === 'ITAD' ? 'IsThereAnyDeal' : 'Registrado'}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

/** Une las series de cada tienda en filas por instante (para Recharts) y detecta subidas y bajadas. */
export function buildRows(data, hidden = new Set()) {
  if (!data?.stores?.length) return { rows: [], changes: [] }
  const byTime = new Map()
  const changes = []
  for (const s of data.stores) {
    let prev = null
    for (const p of s.points) {
      const t = new Date(p.t).getTime()
      const price = Number(p.price)
      if (!hidden.has(s.storeKey)) {
        const row = byTime.get(t) || { t }
        row[s.storeKey] = price
        row[`${s.storeKey}__cut`] = p.discountPercent
        byTime.set(t, row)
      }
      if (prev !== null && price !== prev) {
        changes.push({ store: s.storeName, t: p.t, from: prev, to: price, diff: price - prev })
      }
      prev = price
    }
  }
  const rows = [...byTime.values()].sort((a, b) => a.t - b.t)
  // Prolonga cada serie hasta "ahora" para que el último precio se vea vigente.
  if (rows.length) {
    const last = { t: Date.now() }
    for (const s of data.stores) {
      if (hidden.has(s.storeKey) || !s.points.length) continue
      last[s.storeKey] = Number(s.points[s.points.length - 1].price)
    }
    if (last.t > rows[rows.length - 1].t) rows.push(last)
  }
  changes.sort((a, b) => new Date(b.t) - new Date(a.t))
  return { rows, changes }
}
