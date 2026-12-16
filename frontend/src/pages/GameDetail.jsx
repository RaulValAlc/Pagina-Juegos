import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import {
  ArrowLeft, Calendar, Star, Award, Code2, Library, Heart, Trash2, Save, ShoppingCart, Globe, Trophy, PenLine, Target, Gamepad2
} from 'lucide-react'
import Cover from '../components/ui/Cover'
import Stars from '../components/ui/Stars'
import StatusBadge from '../components/ui/StatusBadge'
import Spinner from '../components/ui/Spinner'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import { Skeleton } from '../components/ui/Skeleton'
import EmptyState from '../components/ui/EmptyState'
import PriceComparison from '../components/prices/PriceComparison'
import PriceHistoryChart from '../components/prices/PriceHistoryChart'
import { catalogApi, gamesApi, rankingsApi, wishlistApi } from '../api/endpoints'
import { useToast } from '../context/ToastContext'
import { useAddGame } from '../context/AddGameContext'
import { getErrorMessage, getFieldErrors } from '../lib/errors'
import { COMMON_PLATFORMS, REVIEWABLE, STATUSES, STATUS_LABELS } from '../lib/constants'
import { formatDate, formatPrice } from '../lib/format'

const PC_PLATFORMS = new Set(['pc', 'windows', 'macos', 'mac', 'linux', 'steam deck'])
const isComparable = p => !p || PC_PLATFORMS.has(p.trim().toLowerCase())

export default function GameDetail() {
  const { catalogId } = useParams()
  const navigate = useNavigate()
  const toast = useToast()
  const { notifyChanged } = useAddGame()
  const [detail, setDetail] = useState(null)
  const [error, setError] = useState(null)
  const [priceRevision, setPriceRevision] = useState(0)
  const [confirm, setConfirm] = useState(null)
  const [busy, setBusy] = useState(false)
  const [expanded, setExpanded] = useState(false)

  const load = useCallback(() => {
    return catalogApi.detail(catalogId)
      .then(d => { setDetail(d); setError(null) })
      .catch(err => setError(err.response?.status === 404 ? 'notfound' : getErrorMessage(err)))
  }, [catalogId])

  useEffect(() => { setDetail(null); load() }, [load])

  if (error === 'notfound') {
    return <EmptyState icon={Gamepad2} title="Juego no encontrado" action={<Link className="btn btn-primary" to="/library">Ir a la biblioteca</Link>}>
      Este juego no existe o ya no está disponible.
    </EmptyState>
  }
  if (error) return <div className="alert alert-error" role="alert">{error}</div>
  if (!detail) return <DetailSkeleton />

  const { game, libraryEntry: entry, wishlistItem: wish } = detail
  const year = game.releaseDate ? new Date(game.releaseDate).getFullYear() : null

  const run = async (fn, success) => {
    setBusy(true)
    try {
      await fn()
      if (success) toast.success(success)
      await load()
      notifyChanged()
    } catch (err) {
      toast.error(getErrorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  const addToLibrary = () => run(() => gamesApi.add({ catalogGameId: game.id, status: 'PENDING', platform: wish?.platform || 'PC' }), 'Añadido a tu biblioteca')
  const addToWishlist = () => run(async () => {
    await wishlistApi.add({ catalogGameId: game.id, platform: 'PC' })
    setTimeout(() => setPriceRevision(r => r + 1), 4000)
  }, 'Añadido a tu lista de deseos. Buscando precios…')

  return (
    <>
      <button className="btn btn-ghost btn-sm" onClick={() => navigate(-1)} style={{ marginBottom: 14, marginLeft: -8 }}>
        <ArrowLeft size={16} /> Volver
      </button>

      <section className="detail-hero">
        {game.coverUrl && <div className="detail-hero-bg" style={{ backgroundImage: `url("${game.coverUrl}")` }} aria-hidden="true" />}
        <div className="detail-hero-inner">
          <div className="detail-cover"><Cover src={game.coverUrl} alt={`Portada de ${game.name}`} eager /></div>
          <div style={{ minWidth: 0 }}>
            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: 10 }}>
              {entry && <StatusBadge status={entry.status} />}
              {wish && <span className="badge badge-accent"><Heart size={12} /> En tu lista de deseos</span>}
            </div>
            <h1 className="detail-title">{game.name}</h1>
            <div className="detail-meta">
              {year && <span><Calendar size={15} /> {formatDate(game.releaseDate)}</span>}
              {game.rating != null && Number(game.rating) > 0 && <span><Star size={15} /> {Number(game.rating).toFixed(1)} / 5 (RAWG)</span>}
              {game.metacritic && <span><Award size={15} /> Metacritic {game.metacritic}</span>}
              {game.developers?.length > 0 && <span><Code2 size={15} /> {game.developers.join(', ')}</span>}
            </div>
            <div className="detail-tags">
              {game.genres?.map(g => <span key={g} className="badge">{g}</span>)}
            </div>
            {game.platforms?.length > 0 && <p className="small faint" style={{ marginTop: 10 }}>{game.platforms.join(' · ')}</p>}
            <div className="detail-actions">
              {!entry && <button className="btn btn-primary" onClick={addToLibrary} disabled={busy}><Library size={17} /> Añadir a la biblioteca</button>}
              {!wish && !entry && <button className="btn btn-secondary" onClick={addToWishlist} disabled={busy}><Heart size={17} /> Añadir a la lista de deseos</button>}
              {!wish && entry && <button className="btn btn-secondary" onClick={addToWishlist} disabled={busy}><Heart size={17} /> Seguir su precio</button>}
              {game.website && (
                <a className="btn btn-ghost" href={game.website} target="_blank" rel="noopener noreferrer"><Globe size={17} /> Web oficial</a>
              )}
            </div>
          </div>
        </div>
      </section>

      <div className="detail-grid">
        <div>
          {game.description && (
            <section className="card">
              <h2 className="card-title">Descripción</h2>
              <p className={`description ${expanded ? '' : 'clamped'}`}>{game.description}</p>
              {game.description.length > 500 && (
                <button className="btn btn-ghost btn-sm" style={{ marginTop: 8, marginLeft: -8 }} onClick={() => setExpanded(v => !v)}>
                  {expanded ? 'Mostrar menos' : 'Leer más'}
                </button>
              )}
              {game.rawgId && <p className="attribution">Datos del juego: <a href={`https://rawg.io/games/${game.slug || game.rawgId}`} target="_blank" rel="noreferrer">RAWG</a></p>}
            </section>
          )}

          {entry && REVIEWABLE.has(entry.status) && <ReviewCard entry={entry} onSaved={load} />}

          <PriceComparison
            key={`${game.id}-${priceRevision}`}
            catalogGameId={game.id}
            comparable={isComparable(wish?.platform ?? entry?.platform)}
            onUpdated={() => setPriceRevision(r => r + 1)}
          />
          {isComparable(wish?.platform ?? entry?.platform) && <PriceHistoryChart catalogGameId={game.id} revision={priceRevision} />}
        </div>

        <div>
          {entry && <PersonalDataCard entry={entry} onSaved={() => { load(); notifyChanged() }} onDelete={() => setConfirm('library')} />}
          {wish && (
            <WishlistCard wish={wish}
              onSaved={() => { load(); setPriceRevision(r => r + 1) }}
              onPurchase={() => run(() => wishlistApi.purchase(wish.id), 'Marcado como comprado y movido a tu biblioteca')}
              onRemove={() => setConfirm('wishlist')} />
          )}
          {entry && <RankingCard entry={entry} />}
          <section className="card">
            <h2 className="card-title">Información</h2>
            <dl className="kv">
              <dt>Lanzamiento</dt><dd>{formatDate(game.releaseDate)}</dd>
              {game.developers?.length > 0 && <><dt>Desarrollo</dt><dd>{game.developers.join(', ')}</dd></>}
              {game.publishers?.length > 0 && <><dt>Edición</dt><dd>{game.publishers.join(', ')}</dd></>}
              {game.steamAppId && <><dt>Steam</dt><dd><a href={`https://store.steampowered.com/app/${game.steamAppId}/`} target="_blank" rel="noreferrer" style={{ textDecoration: 'underline' }}>App {game.steamAppId}</a></dd></>}
              {game.rawgId && <><dt>RAWG ID</dt><dd>{game.rawgId}</dd></>}
            </dl>
          </section>
        </div>
      </div>

      <ConfirmDialog
        open={confirm === 'library'}
        title="Eliminar de la biblioteca"
        message={`¿Eliminar «${game.name}» de tu biblioteca? Se borrarán también tu reseña y su posición en los rankings.`}
        confirmLabel="Eliminar"
        danger
        onConfirm={async () => {
          await gamesApi.remove(entry.id).catch(err => { toast.error(getErrorMessage(err)); throw err })
          toast.success('Eliminado de tu biblioteca')
          notifyChanged()
          await load()
        }}
        onClose={() => setConfirm(null)}
      />
      <ConfirmDialog
        open={confirm === 'wishlist'}
        title="Quitar de la lista de deseos"
        message={`¿Quitar «${game.name}» de tu lista de deseos? Dejarás de recibir alertas de precio.`}
        confirmLabel="Quitar"
        danger
        onConfirm={async () => {
          await wishlistApi.remove(wish.id).catch(err => { toast.error(getErrorMessage(err)); throw err })
          toast.success('Quitado de tu lista de deseos')
          notifyChanged()
          await load()
        }}
        onClose={() => setConfirm(null)}
      />
    </>
  )
}

function PersonalDataCard({ entry, onSaved, onDelete }) {
  const toast = useToast()
  const [form, setForm] = useState(() => toForm(entry))
  const [saving, setSaving] = useState(false)
  const [errors, setErrors] = useState({})
  useEffect(() => setForm(toForm(entry)), [entry])

  const set = (k, v) => setForm(f => ({ ...f, [k]: v }))
  const dirty = JSON.stringify(form) !== JSON.stringify(toForm(entry))
  const platforms = [...new Set([...(form.platform ? [form.platform] : []), ...COMMON_PLATFORMS])]

  const save = async e => {
    e.preventDefault()
    setSaving(true)
    setErrors({})
    try {
      await gamesApi.update(entry.id, {
        platform: form.platform || null,
        status: form.status,
        personalRating: form.personalRating || null,
        hoursPlayed: form.hoursPlayed === '' ? null : Number(form.hoursPlayed),
        startedOn: form.startedOn || null,
        finishedOn: form.finishedOn || null
      })
      toast.success('Cambios guardados')
      onSaved()
    } catch (err) {
      setErrors(getFieldErrors(err))
      toast.error(getErrorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  return (
    <section className="card">
      <h2 className="card-title"><Library size={18} /> En tu biblioteca</h2>
      <form onSubmit={save} noValidate>
        <div className="field">
          <label htmlFor="pd-status">Estado</label>
          <select id="pd-status" className="select" value={form.status} onChange={e => set('status', e.target.value)}>
            {STATUSES.map(s => <option key={s} value={s}>{STATUS_LABELS[s]}</option>)}
          </select>
        </div>
        <div className="field">
          <label htmlFor="pd-platform">Plataforma</label>
          <select id="pd-platform" className="select" value={form.platform} onChange={e => set('platform', e.target.value)}>
            <option value="">Sin especificar</option>
            {platforms.map(p => <option key={p} value={p}>{p}</option>)}
          </select>
        </div>
        {REVIEWABLE.has(form.status) && (
          <div className="field">
            <span className="label">Tu puntuación</span>
            <Stars value={form.personalRating} onChange={v => set('personalRating', v)} size={22} />
          </div>
        )}
        <div className="field">
          <label htmlFor="pd-hours">Horas jugadas</label>
          <input id="pd-hours" className="input" type="number" min="0" max="100000" value={form.hoursPlayed}
            onChange={e => set('hoursPlayed', e.target.value)} aria-invalid={!!errors.hoursPlayed} />
          {errors.hoursPlayed && <span className="field-error">{errors.hoursPlayed}</span>}
        </div>
        <div className="form-row" style={{ marginTop: 14 }}>
          <div className="field">
            <label htmlFor="pd-start">Empezado</label>
            <input id="pd-start" className="input" type="date" value={form.startedOn} onChange={e => set('startedOn', e.target.value)} />
          </div>
          <div className="field">
            <label htmlFor="pd-end">Terminado</label>
            <input id="pd-end" className="input" type="date" value={form.finishedOn} onChange={e => set('finishedOn', e.target.value)} />
          </div>
        </div>
        {(errors.dateRangeValid || errors.dates) && <p className="field-error" style={{ marginTop: 6 }}>{errors.dateRangeValid || errors.dates}</p>}
        <div className="form-actions" style={{ justifyContent: 'space-between' }}>
          <button type="button" className="btn btn-danger-ghost btn-sm" onClick={onDelete}><Trash2 size={15} /> Eliminar</button>
          <button type="submit" className="btn btn-primary btn-sm" disabled={!dirty || saving}>
            {saving ? <Spinner size={14} /> : <Save size={15} />} Guardar
          </button>
        </div>
      </form>
    </section>
  )
}

function toForm(entry) {
  return {
    status: entry.status,
    platform: entry.platform || '',
    personalRating: entry.personalRating || null,
    hoursPlayed: entry.hoursPlayed ?? '',
    startedOn: entry.startedOn || '',
    finishedOn: entry.finishedOn || ''
  }
}

function ReviewCard({ entry, onSaved }) {
  const toast = useToast()
  const review = entry.review
  const [editing, setEditing] = useState(!review)
  const [rating, setRating] = useState(review?.rating || entry.personalRating || null)
  const [opinion, setOpinion] = useState(review?.opinion || '')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState(null)

  useEffect(() => {
    setRating(entry.review?.rating || entry.personalRating || null)
    setOpinion(entry.review?.opinion || '')
  }, [entry])

  const save = async e => {
    e.preventDefault()
    if (!rating) { setError('Elige una puntuación'); return }
    setSaving(true)
    setError(null)
    try {
      await gamesApi.saveReview(entry.id, { rating, opinion: opinion.trim() || null })
      toast.success('Reseña guardada')
      setEditing(false)
      onSaved()
    } catch (err) {
      setError(getErrorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  const remove = async () => {
    try {
      await gamesApi.deleteReview(entry.id)
      toast.success('Reseña eliminada')
      setEditing(true)
      onSaved()
    } catch (err) {
      toast.error(getErrorMessage(err))
    }
  }

  return (
    <section className="card">
      <div className="section-head" style={{ marginBottom: 10 }}>
        <h2 className="card-title" style={{ margin: 0 }}><PenLine size={18} /> Tu reseña</h2>
        {review && !editing && (
          <div style={{ display: 'flex', gap: 4 }}>
            <button className="btn btn-ghost btn-sm" onClick={() => setEditing(true)}>Editar</button>
            <button className="btn btn-danger-ghost btn-sm" onClick={remove}>Eliminar</button>
          </div>
        )}
      </div>
      {review && !editing ? (
        <>
          <Stars value={review.rating} size={18} />
          {review.opinion ? <p className="description" style={{ marginTop: 10 }}>{review.opinion}</p> : <p className="faint small" style={{ marginTop: 8 }}>Sin comentario.</p>}
          <p className="tiny faint" style={{ marginTop: 10 }}>Actualizada el {formatDate(review.updatedAt || review.createdAt)}</p>
        </>
      ) : (
        <form onSubmit={save} noValidate>
          <Stars value={rating} onChange={setRating} size={24} label="Puntuación de la reseña" />
          <div className="field" style={{ marginTop: 12 }}>
            <label htmlFor="opinion" className="sr-only">Opinión</label>
            <textarea id="opinion" className="textarea" placeholder="¿Qué te ha parecido? (opcional)" value={opinion}
              onChange={e => setOpinion(e.target.value)} maxLength={5000} />
            <span className="field-hint" style={{ textAlign: 'right' }}>{opinion.length}/5000</span>
          </div>
          {error && <div className="alert alert-error" role="alert" style={{ marginTop: 10 }}>{error}</div>}
          <div className="form-actions" style={{ marginTop: 10 }}>
            {review && <button type="button" className="btn btn-secondary btn-sm" onClick={() => setEditing(false)}>Cancelar</button>}
            <button type="submit" className="btn btn-primary btn-sm" disabled={saving}>{saving && <Spinner size={14} />} Guardar reseña</button>
          </div>
        </form>
      )}
    </section>
  )
}

function WishlistCard({ wish, onSaved, onPurchase, onRemove }) {
  const toast = useToast()
  const [platform, setPlatform] = useState(wish.platform || 'PC')
  const [target, setTarget] = useState(wish.targetPrice ?? '')
  const [saving, setSaving] = useState(false)
  const [errors, setErrors] = useState({})
  useEffect(() => { setPlatform(wish.platform || 'PC'); setTarget(wish.targetPrice ?? '') }, [wish])
  const dirty = platform !== (wish.platform || 'PC') || String(target) !== String(wish.targetPrice ?? '')
  const platforms = [...new Set([platform, ...COMMON_PLATFORMS])]

  const save = async e => {
    e.preventDefault()
    setSaving(true)
    setErrors({})
    try {
      await wishlistApi.update(wish.id, { platform, targetPrice: target === '' ? null : Number(target) })
      toast.success('Lista de deseos actualizada')
      onSaved()
    } catch (err) {
      setErrors(getFieldErrors(err))
      toast.error(getErrorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  return (
    <section className="card">
      <h2 className="card-title"><Heart size={18} /> En tu lista de deseos</h2>
      {wish.targetReached && (
        <div className="alert alert-info" style={{ marginBottom: 12 }}><Target size={18} />
          <div>¡Ha alcanzado tu precio objetivo de {formatPrice(wish.targetPrice, wish.pricing?.currency)}!</div>
        </div>
      )}
      <form onSubmit={save} noValidate>
        <div className="field">
          <label htmlFor="w-platform">Plataforma</label>
          <select id="w-platform" className="select" value={platform} onChange={e => setPlatform(e.target.value)}>
            {platforms.map(p => <option key={p} value={p}>{p}</option>)}
          </select>
        </div>
        <div className="field">
          <label htmlFor="w-target">Precio objetivo</label>
          <input id="w-target" className="input" type="number" min="0" step="0.01" inputMode="decimal" placeholder="Sin objetivo"
            value={target} onChange={e => setTarget(e.target.value)} aria-invalid={!!errors.targetPrice} />
          {errors.targetPrice ? <span className="field-error">{errors.targetPrice}</span>
            : <span className="field-hint">Te avisaremos cuando el mejor precio sea igual o inferior.</span>}
        </div>
        <div className="form-actions" style={{ flexWrap: 'wrap' }}>
          <button type="submit" className="btn btn-primary btn-sm" disabled={!dirty || saving}>{saving ? <Spinner size={14} /> : <Save size={15} />} Guardar</button>
        </div>
      </form>
      <div className="dropdown-sep" style={{ margin: '16px 0' }} />
      <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
        <button className="btn btn-secondary btn-sm" onClick={onPurchase}><ShoppingCart size={15} /> Ya lo he comprado</button>
        <button className="btn btn-danger-ghost btn-sm" onClick={onRemove}><Trash2 size={15} /> Quitar</button>
      </div>
    </section>
  )
}

function RankingCard({ entry }) {
  const toast = useToast()
  const [lists, setLists] = useState(null)
  const [listName, setListName] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => { rankingsApi.lists().then(l => { setLists(l); setListName(l[0] || 'Mis favoritos') }).catch(() => setLists([])) }, [])

  const add = async e => {
    e.preventDefault()
    if (!listName.trim()) return
    setSaving(true)
    try {
      const r = await rankingsApi.add({ listName: listName.trim(), gameId: entry.id })
      toast.success(`Añadido a «${r.listName}» en la posición ${r.position}`)
    } catch (err) {
      toast.error(getErrorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  return (
    <section className="card">
      <h2 className="card-title"><Trophy size={18} /> Añadir a un ranking</h2>
      <form onSubmit={add} style={{ display: 'flex', gap: 8 }}>
        <input className="input" list="ranking-lists" value={listName} onChange={e => setListName(e.target.value)}
          placeholder="Nombre de la lista" aria-label="Nombre de la lista" maxLength={100} />
        <datalist id="ranking-lists">{lists?.map(l => <option key={l} value={l} />)}</datalist>
        <button className="btn btn-secondary" disabled={saving || !listName.trim()}>{saving ? <Spinner size={14} /> : 'Añadir'}</button>
      </form>
    </section>
  )
}

function DetailSkeleton() {
  return (
    <div aria-busy="true" aria-label="Cargando">
      <Skeleton height={300} style={{ borderRadius: 18 }} />
      <div className="detail-grid">
        <div><Skeleton height={180} style={{ borderRadius: 12 }} /><Skeleton height={260} style={{ borderRadius: 12 }} /></div>
        <div><Skeleton height={320} style={{ borderRadius: 12 }} /></div>
      </div>
    </div>
  )
}
