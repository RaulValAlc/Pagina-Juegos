import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Library, Gamepad2, CheckCircle2, Clock, Heart, Plus, ChevronRight, Flame, Star, BellRing } from 'lucide-react'
import { dashboardApi } from '../api/endpoints'
import { useAuth } from '../context/AuthContext'
import { useAddGame } from '../context/AddGameContext'
import GameCard from '../components/games/GameCard'
import Cover from '../components/ui/Cover'
import DealBadge from '../components/prices/DealBadge'
import EmptyState from '../components/ui/EmptyState'
import { Skeleton, CardGridSkeleton } from '../components/ui/Skeleton'
import { getErrorMessage } from '../lib/errors'
import { STATUSES, STATUS_LABELS } from '../lib/constants'
import { formatPrice } from '../lib/format'

const STATUS_COLORS = {
  PLAYING: 'var(--blue)', PLAYED: 'var(--green)', PENDING: 'var(--orange)',
  PURCHASED: 'var(--accent)', ABANDONED: 'var(--red)', WISHED: 'var(--text-faint)'
}

export default function Dashboard() {
  const { user } = useAuth()
  const { openAddGame, revision } = useAddGame()
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    dashboardApi.get().then(setData).catch(err => setError(getErrorMessage(err)))
  }, [revision])

  const hour = new Date().getHours()
  const greeting = hour < 7 ? 'Buenas noches' : hour < 14 ? 'Buenos días' : hour < 21 ? 'Buenas tardes' : 'Buenas noches'

  return (
    <>
      <div className="hero-welcome">
        <div>
          <h1>{greeting}, {user?.username}</h1>
          <p>{data ? summary(data) : 'Cargando tu resumen…'}</p>
        </div>
        <button className="btn btn-primary btn-lg" onClick={() => openAddGame('library')}><Plus size={18} /> Añadir juego</button>
      </div>

      {error && <div className="alert alert-error" role="alert">{error}</div>}

      <div className="stats-grid">
        {data ? (
          <>
            <StatCard to="/library" icon={Library} tone="accent" value={data.totalGames} label="Juegos en biblioteca" />
            <StatCard to="/library?status=PLAYING" icon={Gamepad2} tone="blue" value={data.playingGames} label="Jugando ahora" />
            <StatCard to="/library?status=PLAYED" icon={CheckCircle2} tone="green" value={data.playedGames} label="Completados" />
            <StatCard to="/library?status=PENDING" icon={Clock} tone="orange" value={data.pendingGames} label="Pendientes" />
            <StatCard to="/wishlist" icon={Heart} tone="red" value={data.wishlistCount} label="En lista de deseos" />
          </>
        ) : [0, 1, 2, 3, 4].map(i => <Skeleton key={i} height={76} style={{ borderRadius: 12 }} />)}
      </div>

      {data?.featuredDeals?.length > 0 && (
        <section className="section">
          <div className="section-head">
            <h2><Flame size={19} className="text-orange" /> Ofertas destacadas de tu lista</h2>
            <Link to="/wishlist" className="link-more">Ver lista <ChevronRight size={16} /></Link>
          </div>
          <div className="deals-grid">
            {data.featuredDeals.map(d => <DealCard key={d.id} item={d} />)}
          </div>
        </section>
      )}

      <div className="two-col section">
        <section>
          <div className="section-head">
            <h2>Añadidos recientemente</h2>
            <Link to="/library" className="link-more">Ver biblioteca <ChevronRight size={16} /></Link>
          </div>
          {!data && <CardGridSkeleton count={4} />}
          {data?.recentGames?.length === 0 && (
            <EmptyState icon={Gamepad2} title="Empieza tu colección"
              action={<button className="btn btn-primary" onClick={() => openAddGame('library')}><Plus size={18} /> Añadir juego</button>}>
              Busca un juego por su nombre y añádelo a tu biblioteca o a tu lista de deseos.
            </EmptyState>
          )}
          {data?.recentGames?.length > 0 && (
            <div className="grid-games" style={{ gridTemplateColumns: 'repeat(auto-fill, minmax(150px, 1fr))' }}>
              {data.recentGames.slice(0, 8).map(g => <GameCard key={g.id} game={g} />)}
            </div>
          )}
        </section>

        <aside style={{ display: 'flex', flexDirection: 'column', gap: 20 }}>
          <section className="card">
            <h2 className="card-title">Tu biblioteca por estado</h2>
            {data ? <StatusBars counts={data.statusCounts} total={data.totalGames} /> : <Skeleton height={160} />}
          </section>
          {data?.topRated?.length > 0 && (
            <section className="card">
              <h2 className="card-title"><Star size={17} className="text-orange" /> Tus mejor valorados</h2>
              <ol style={{ listStyle: 'none', padding: 0, margin: 0, display: 'flex', flexDirection: 'column', gap: 10 }}>
                {data.topRated.map(g => (
                  <li key={g.id}>
                    <Link to={`/games/${g.catalogGameId}`} style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
                      <div className="rank-cover" style={{ width: 36, height: 48 }}><Cover src={g.coverUrl} alt="" /></div>
                      <span style={{ flex: 1, minWidth: 0, fontWeight: 600, fontSize: 14 }}>{g.name}</span>
                      <span className="badge badge-orange">{g.personalRating} ★</span>
                    </Link>
                  </li>
                ))}
              </ol>
            </section>
          )}
          {data?.unreadNotifications > 0 && (
            <div className="alert alert-info"><BellRing size={18} />
              <div>Tienes {data.unreadNotifications} {data.unreadNotifications === 1 ? 'aviso de precio sin leer' : 'avisos de precio sin leer'}. Ábrelos desde la campana.</div>
            </div>
          )}
        </aside>
      </div>
    </>
  )
}

function summary(d) {
  if (!d.totalGames && !d.wishlistCount) return 'Tu biblioteca está vacía. Añade tu primer juego para empezar.'
  const parts = []
  if (d.playingGames) parts.push(`estás jugando a ${d.playingGames} ${d.playingGames === 1 ? 'juego' : 'juegos'}`)
  if (d.featuredDeals?.length) parts.push(`${d.featuredDeals.length} ${d.featuredDeals.length === 1 ? 'juego de tu lista está' : 'juegos de tu lista están'} de oferta`)
  if (!parts.length) return `Tienes ${d.totalGames} juegos en tu biblioteca.`
  const text = parts.join(' y ')
  return text.charAt(0).toUpperCase() + text.slice(1) + '.'
}

function StatCard({ to, icon: Icon, tone, value, label }) {
  return (
    <Link to={to} className="stat-card">
      <div className={`stat-icon tone-${tone}`}><Icon size={20} aria-hidden="true" /></div>
      <div>
        <div className="stat-value">{value}</div>
        <div className="stat-label">{label}</div>
      </div>
    </Link>
  )
}

function StatusBars({ counts = {}, total }) {
  if (!total) return <p className="muted small">Aún no hay juegos en tu biblioteca.</p>
  return (
    <div className="status-bars">
      {STATUSES.filter(s => counts[s]).map(s => (
        <div className="status-bar-row" key={s}>
          <span className="muted">{STATUS_LABELS[s]}</span>
          <div className="status-bar-track" role="img" aria-label={`${STATUS_LABELS[s]}: ${counts[s]} de ${total}`}>
            <div className="status-bar-fill" style={{ width: `${(counts[s] / total) * 100}%`, background: STATUS_COLORS[s] }} />
          </div>
          <span className="tabular" style={{ textAlign: 'right', fontWeight: 600 }}>{counts[s]}</span>
        </div>
      ))}
    </div>
  )
}

function DealCard({ item }) {
  const best = item.pricing?.bestOffer
  return (
    <Link to={`/games/${item.catalogGameId}`} className="deal-card">
      <div className="wish-cover"><Cover src={item.coverUrl} alt="" /></div>
      <div style={{ minWidth: 0, flex: 1, display: 'flex', flexDirection: 'column', gap: 6 }}>
        <strong style={{ fontSize: 14, lineHeight: 1.3 }}>{item.name}</strong>
        <DealBadge status={item.pricing?.dealStatus} />
        {best && (
          <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginTop: 'auto' }}>
            {best.discountPercent > 0 && <span className="discount-tag">-{best.discountPercent}%</span>}
            <strong className="tabular" style={{ fontSize: 17 }}>{formatPrice(best.price, best.currency)}</strong>
            <span className="tiny faint" style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{best.storeName}</span>
          </div>
        )}
      </div>
    </Link>
  )
}
