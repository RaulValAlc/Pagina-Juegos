import { useEffect, useMemo, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Search, Library, Heart, ArrowLeft, Check, AlertTriangle, PenLine, Info } from 'lucide-react'
import Modal from '../ui/Modal'
import Spinner from '../ui/Spinner'
import Stars from '../ui/Stars'
import Cover from '../ui/Cover'
import useCatalogSearch, { markCached } from '../../hooks/useCatalogSearch'
import { catalogApi, gamesApi, wishlistApi } from '../../api/endpoints'
import { getErrorMessage, getFieldErrors } from '../../lib/errors'
import { STATUSES, STATUS_LABELS, COMMON_PLATFORMS, REVIEWABLE } from '../../lib/constants'
import { useToast } from '../../context/ToastContext'

const LIBRARY_STATUSES = STATUSES.filter(s => s !== 'WISHED')

/**
 * Flujo de alta: buscar en RAWG (con debounce) → seleccionar → elegir destino,
 * plataforma y estado (o precio objetivo) → añadir. Los datos del juego se obtienen solos.
 */
export default function AddGameModal({ initialDestination = 'library', onClose, onAdded }) {
  const [query, setQuery] = useState('')
  const [active, setActive] = useState(0)
  const [selected, setSelected] = useState(null)
  const [manualMode, setManualMode] = useState(false)
  const [searchAvailable, setSearchAvailable] = useState(true)
  const inputRef = useRef(null)
  const listRef = useRef(null)

  useEffect(() => {
    catalogApi.status().then(s => setSearchAvailable(s.searchAvailable)).catch(() => {})
  }, [])

  const { results, loading, error, unavailable, minLength } = useCatalogSearch(query, {
    enabled: searchAvailable && !selected && !manualMode
  })
  const offline = !searchAvailable || unavailable

  useEffect(() => setActive(0), [results])

  useEffect(() => {
    listRef.current?.querySelector(`[data-index="${active}"]`)?.scrollIntoView({ block: 'nearest' })
  }, [active])

  const onKeyDown = e => {
    if (!results.length) return
    if (e.key === 'ArrowDown') { e.preventDefault(); setActive(i => Math.min(i + 1, results.length - 1)) }
    if (e.key === 'ArrowUp') { e.preventDefault(); setActive(i => Math.max(i - 1, 0)) }
    if (e.key === 'Enter') { e.preventDefault(); setSelected(results[active]) }
  }

  const back = () => {
    setSelected(null)
    setManualMode(false)
    setTimeout(() => inputRef.current?.focus(), 0)
  }

  const title = selected || manualMode ? 'Añadir juego' : 'Buscar juego'

  return (
    <Modal open onClose={onClose} title={title} size="lg" initialFocus={selected || manualMode ? undefined : inputRef}>
      {selected || manualMode ? (
        <AddGameForm
          game={selected}
          manual={manualMode}
          initialName={manualMode ? query.trim() : ''}
          initialDestination={initialDestination}
          onBack={back}
          onDone={() => { onAdded?.(); onClose() }}
        />
      ) : (
        <>
          <div className="input-group">
            <Search size={18} />
            <input
              ref={inputRef}
              className="input"
              type="search"
              placeholder={offline ? 'Escribe el nombre del juego' : 'Busca por nombre: Hollow Knight, Elden Ring…'}
              value={query}
              onChange={e => setQuery(e.target.value)}
              onKeyDown={onKeyDown}
              role="combobox"
              aria-expanded={results.length > 0}
              aria-controls="search-results"
              aria-activedescendant={results.length ? `result-${active}` : undefined}
              aria-label="Buscar juego"
              autoComplete="off"
              maxLength={100}
            />
            {loading && <span className="input-suffix" style={{ right: 12 }}><Spinner size={16} label="Buscando" /></span>}
          </div>

          {offline && (
            <div className="alert alert-warning" style={{ marginTop: 12 }}>
              <AlertTriangle size={18} />
              <div>
                <strong>Buscador no disponible.</strong> {error || 'Falta configurar RAWG_API_KEY en el servidor.'}{' '}
                Puedes añadir el juego indicando solo su nombre; podrás completar los datos más adelante.
              </div>
            </div>
          )}

          {!offline && error && (
            <div className="alert alert-error" style={{ marginTop: 12 }} role="alert">
              <AlertTriangle size={18} /> {error}
            </div>
          )}

          <div className="search-results" id="search-results" role="listbox" ref={listRef} aria-label="Resultados">
            {!offline && query.trim().length >= minLength && !loading && !error && results.length === 0 && (
              <p className="muted small" style={{ padding: '18px 4px', textAlign: 'center' }}>
                No se han encontrado juegos para «{query.trim()}».
              </p>
            )}
            {!offline && query.trim().length < minLength && (
              <p className="faint small" style={{ padding: '18px 4px', textAlign: 'center' }}>
                Escribe al menos {minLength} caracteres para buscar. Usa ↑ ↓ y Enter para elegir.
              </p>
            )}
            {results.map((r, i) => (
              <button
                key={r.rawgId}
                id={`result-${i}`}
                data-index={i}
                role="option"
                aria-selected={i === active}
                className={`search-result ${i === active ? 'active' : ''}`}
                onMouseEnter={() => setActive(i)}
                onClick={() => setSelected(r)}
              >
                <div className="search-thumb"><Cover src={r.coverUrl} alt="" /></div>
                <div className="info">
                  <div className="title">
                    {r.name}
                    {r.year && <span className="faint small">{r.year}</span>}
                    {r.inLibrary && <span className="badge badge-green">En tu biblioteca</span>}
                    {r.inWishlist && <span className="badge badge-accent">En tu lista</span>}
                  </div>
                  <div className="sub">{r.platforms?.length ? r.platforms.join(' · ') : 'Plataformas desconocidas'}</div>
                  {r.genres?.length > 0 && <div className="sub">{r.genres.slice(0, 3).join(', ')}</div>}
                </div>
              </button>
            ))}
          </div>

          <div style={{ marginTop: 14, display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10, flexWrap: 'wrap' }}>
            <span className="tiny faint">
              {offline ? '' : <>Datos de juegos por <a href="https://rawg.io" target="_blank" rel="noreferrer" style={{ textDecoration: 'underline' }}>RAWG</a></>}
            </span>
            <button className="btn btn-ghost btn-sm" onClick={() => setManualMode(true)} disabled={!query.trim() && !offline}>
              <PenLine size={15} /> {offline ? 'Añadir manualmente' : '¿No aparece? Añadir manualmente'}
            </button>
          </div>
        </>
      )}
    </Modal>
  )
}

function AddGameForm({ game, manual, initialName, initialDestination, onBack, onDone }) {
  const toast = useToast()
  const navigate = useNavigate()
  const alreadyInLibrary = game?.inLibrary
  const alreadyInWishlist = game?.inWishlist
  const [destination, setDestination] = useState(
    initialDestination === 'wishlist' && !alreadyInWishlist ? 'wishlist' : alreadyInLibrary ? 'wishlist' : 'library'
  )
  const platforms = useMemo(() => {
    const list = game?.platforms?.length ? game.platforms : COMMON_PLATFORMS
    return list
  }, [game])
  const [name, setName] = useState(initialName)
  const [platform, setPlatform] = useState(() => (platforms.includes('PC') ? 'PC' : platforms[0] || ''))
  const [customPlatform, setCustomPlatform] = useState('')
  const [status, setStatus] = useState('PENDING')
  const [rating, setRating] = useState(null)
  const [targetPrice, setTargetPrice] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})

  const blocked = (destination === 'library' && alreadyInLibrary) || (destination === 'wishlist' && alreadyInWishlist)
  const finalPlatform = platform === '__other' ? customPlatform.trim() : platform

  const submit = async e => {
    e.preventDefault()
    if (blocked) return
    setError(null)
    setFieldErrors({})
    if (manual && !name.trim()) {
      setFieldErrors({ name: 'Indica el nombre del juego' })
      return
    }
    setBusy(true)
    const identity = manual ? { name: name.trim() } : { rawgId: game.rawgId }
    try {
      if (destination === 'library') {
        const created = await gamesApi.add({
          ...identity,
          platform: finalPlatform || null,
          status,
          personalRating: REVIEWABLE.has(status) ? rating : null
        })
        if (game) markCached(game.rawgId, 'inLibrary')
        toast.success(`«${created.name}» añadido a tu biblioteca`)
        onDone()
        navigate(`/games/${created.catalogGameId}`)
      } else {
        const created = await wishlistApi.add({
          ...identity,
          platform: finalPlatform || 'PC',
          targetPrice: targetPrice === '' ? null : Number(targetPrice)
        })
        if (game) markCached(game.rawgId, 'inWishlist')
        toast.success(`«${created.name}» añadido a tu lista de deseos. Buscando precios…`)
        onDone()
        navigate(`/games/${created.catalogGameId}`)
      }
    } catch (err) {
      setError(getErrorMessage(err))
      setFieldErrors(getFieldErrors(err))
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} noValidate>
      <button type="button" className="btn btn-ghost btn-sm" onClick={onBack} style={{ marginBottom: 12, marginLeft: -8 }}>
        <ArrowLeft size={16} /> Volver a la búsqueda
      </button>

      {game ? (
        <div className="selected-game">
          <div className="search-thumb"><Cover src={game.coverUrl} alt="" eager /></div>
          <div style={{ minWidth: 0 }}>
            <div style={{ fontWeight: 700, fontSize: 17 }}>{game.name}</div>
            <div className="small muted">{[game.year, game.genres?.slice(0, 3).join(', ')].filter(Boolean).join(' · ')}</div>
            <div className="tiny faint" style={{ marginTop: 4 }}>
              Portada, descripción, géneros, desarrolladores y fecha se completan automáticamente.
            </div>
          </div>
        </div>
      ) : (
        <div className="field" style={{ marginBottom: 16 }}>
          <label htmlFor="manual-name">Nombre del juego</label>
          <input
            id="manual-name"
            className="input"
            value={name}
            onChange={e => setName(e.target.value)}
            maxLength={200}
            aria-invalid={!!fieldErrors.name}
            autoFocus
          />
          {fieldErrors.name && <span className="field-error">{fieldErrors.name}</span>}
          <span className="field-hint">Sin conexión con RAWG no se pueden obtener portada ni datos automáticamente.</span>
        </div>
      )}

      <div className="label" style={{ marginBottom: 8 }}>Añadir a</div>
      <div className="dest-toggle" role="group" aria-label="Destino">
        <button type="button" className="dest-option" aria-pressed={destination === 'library'} onClick={() => setDestination('library')}>
          <Library size={20} />
          <span>Biblioteca<small>{alreadyInLibrary ? 'Ya está en tu biblioteca' : 'Juegos que tienes o has jugado'}</small></span>
        </button>
        <button type="button" className="dest-option" aria-pressed={destination === 'wishlist'} onClick={() => setDestination('wishlist')}>
          <Heart size={20} />
          <span>Lista de deseos<small>{alreadyInWishlist ? 'Ya está en tu lista' : 'Compara precios y recibe alertas'}</small></span>
        </button>
      </div>

      {blocked ? (
        <div className="alert alert-info">
          <Info size={18} />
          <div>Este juego ya está en tu {destination === 'library' ? 'biblioteca' : 'lista de deseos'}.</div>
        </div>
      ) : (
        <>
          <div className="form-row">
            <div className="field">
              <label htmlFor="platform">Plataforma</label>
              <select id="platform" className="select" value={platform} onChange={e => setPlatform(e.target.value)}>
                {platforms.map(p => <option key={p} value={p}>{p}</option>)}
                <option value="__other">Otra…</option>
              </select>
            </div>
            {platform === '__other' && (
              <div className="field">
                <label htmlFor="custom-platform">¿Cuál?</label>
                <input id="custom-platform" className="input" value={customPlatform} maxLength={100}
                  onChange={e => setCustomPlatform(e.target.value)} />
              </div>
            )}
            {destination === 'library' ? (
              <div className="field">
                <label htmlFor="status">Estado</label>
                <select id="status" className="select" value={status} onChange={e => setStatus(e.target.value)}>
                  {LIBRARY_STATUSES.map(s => <option key={s} value={s}>{STATUS_LABELS[s]}</option>)}
                </select>
              </div>
            ) : (
              <div className="field">
                <label htmlFor="target">Precio objetivo (opcional)</label>
                <input id="target" className="input" type="number" min="0" step="0.01" inputMode="decimal"
                  placeholder="Ej. 19,99" value={targetPrice} onChange={e => setTargetPrice(e.target.value)}
                  aria-invalid={!!fieldErrors.targetPrice} />
                {fieldErrors.targetPrice && <span className="field-error">{fieldErrors.targetPrice}</span>}
              </div>
            )}
          </div>

          {destination === 'library' && REVIEWABLE.has(status) && (
            <div className="field" style={{ marginTop: 14 }}>
              <span className="label">Tu puntuación (opcional)</span>
              <Stars value={rating} onChange={setRating} size={22} />
            </div>
          )}

          {destination === 'wishlist' && finalPlatform && finalPlatform.toLowerCase() !== 'pc' && (
            <p className="field-hint" style={{ marginTop: 10 }}>
              Las tiendas integradas en el comparador venden juegos de PC; para otras plataformas no se compararán precios.
            </p>
          )}
        </>
      )}

      {error && (
        <div className="alert alert-error" style={{ marginTop: 16 }} role="alert">
          <AlertTriangle size={18} /> {error}
        </div>
      )}

      <div className="form-actions">
        <button type="button" className="btn btn-secondary" onClick={onBack} disabled={busy}>Cancelar</button>
        <button type="submit" className="btn btn-primary" disabled={busy || blocked}>
          {busy ? <Spinner size={16} /> : <Check size={17} />}
          {destination === 'library' ? 'Añadir a la biblioteca' : 'Añadir a la lista'}
        </button>
      </div>
    </form>
  )
}
