import { useCallback, useEffect, useMemo, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { Search, Library as LibraryIcon, Plus, X, ChevronLeft, ChevronRight, SlidersHorizontal } from 'lucide-react'
import GameCard from '../components/games/GameCard'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import EmptyState from '../components/ui/EmptyState'
import { CardGridSkeleton } from '../components/ui/Skeleton'
import { gamesApi } from '../api/endpoints'
import useDebounce from '../hooks/useDebounce'
import useLibraryActions from '../hooks/useLibraryActions'
import { useAddGame } from '../context/AddGameContext'
import { getErrorMessage } from '../lib/errors'
import { LIBRARY_SORTS, STATUSES, STATUS_LABELS } from '../lib/constants'

const PAGE_SIZE = 24

export default function Library() {
  const [params, setParams] = useSearchParams()
  const { openAddGame, revision } = useAddGame()
  const [searchText, setSearchText] = useState(params.get('search') || '')
  const search = useDebounce(searchText.trim(), 300)
  const [filtersMeta, setFiltersMeta] = useState({ genres: [], platforms: [] })
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [reload, setReload] = useState(0)
  const [showFilters, setShowFilters] = useState(false)

  const statuses = useMemo(() => (params.get('status') ? params.get('status').split(',') : []), [params])
  const genre = params.get('genre') || ''
  const platform = params.get('platform') || ''
  const minRating = params.get('minRating') || ''
  const reviewed = params.get('reviewed') || ''
  const sort = params.get('sort') || 'recent'
  const page = Number(params.get('page') || 0)

  const update = useCallback((changes, resetPage = true) => {
    setParams(prev => {
      const next = new URLSearchParams(prev)
      Object.entries(changes).forEach(([k, v]) => (v === '' || v === null || v === undefined ? next.delete(k) : next.set(k, v)))
      if (resetPage) next.delete('page')
      return next
    }, { replace: true })
  }, [setParams])

  useEffect(() => {
    if ((params.get('search') || '') !== search) update({ search })
  }, [search]) // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    gamesApi.filters().then(setFiltersMeta).catch(() => {})
  }, [revision, reload])

  useEffect(() => {
    let active = true
    setError(null)
    setData(d => (d ? { ...d, refreshing: true } : null))
    gamesApi.list({
      status: statuses.join(',') || undefined,
      search: params.get('search') || undefined,
      genre: genre || undefined,
      platform: platform || undefined,
      minRating: minRating || undefined,
      reviewed: reviewed || undefined,
      sort,
      page,
      size: PAGE_SIZE
    })
      .then(res => { if (active) setData(res) })
      .catch(err => { if (active) { setError(getErrorMessage(err)); setData(null) } })
    return () => { active = false }
  }, [params, revision, reload]) // eslint-disable-line react-hooks/exhaustive-deps

  const refresh = useCallback(() => setReload(r => r + 1), [])
  const actions = useLibraryActions({ onChanged: refresh, onRemoved: refresh })

  const toggleStatus = s => {
    const next = statuses.includes(s) ? statuses.filter(x => x !== s) : [...statuses, s]
    update({ status: next.join(',') })
  }

  const activeFilters = statuses.length + (genre ? 1 : 0) + (platform ? 1 : 0) + (minRating ? 1 : 0) + (reviewed ? 1 : 0) + (search ? 1 : 0)
  const clearAll = () => { setSearchText(''); setParams({ sort }, { replace: true }) }

  const total = data?.page?.totalElements ?? 0
  const totalPages = data?.page?.totalPages ?? 0

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Biblioteca</h1>
          <p>Todos tus juegos, con tu estado, puntuación y reseñas.</p>
        </div>
        <div className="page-actions">
          <button className="btn btn-primary" onClick={() => openAddGame('library')}><Plus size={18} /> Añadir juego</button>
        </div>
      </div>

      <div className="toolbar">
        <div className="input-group grow">
          <Search size={17} />
          <input className="input" type="search" placeholder="Buscar en tu biblioteca…" value={searchText}
            onChange={e => setSearchText(e.target.value)} aria-label="Buscar en tu biblioteca" maxLength={100} />
        </div>
        <select className="select" value={sort} onChange={e => update({ sort: e.target.value })} aria-label="Ordenar por">
          {LIBRARY_SORTS.map(s => <option key={s.value} value={s.value}>{s.label}</option>)}
        </select>
        <button className="btn btn-secondary" onClick={() => setShowFilters(v => !v)} aria-expanded={showFilters}>
          <SlidersHorizontal size={16} /> Filtros {activeFilters > 0 && <span className="badge badge-accent">{activeFilters}</span>}
        </button>
      </div>

      <div className="chips" style={{ marginBottom: 14 }} role="group" aria-label="Filtrar por estado">
        <button className="chip" aria-pressed={statuses.length === 0} onClick={() => update({ status: '' })}>Todos</button>
        {STATUSES.map(s => (
          <button key={s} className="chip" aria-pressed={statuses.includes(s)} onClick={() => toggleStatus(s)}>
            {STATUS_LABELS[s]}
          </button>
        ))}
      </div>

      {showFilters && (
        <div className="card" style={{ marginBottom: 16 }}>
          <div className="form-row">
            <div className="field">
              <label htmlFor="f-genre">Género</label>
              <select id="f-genre" className="select" value={genre} onChange={e => update({ genre: e.target.value })}>
                <option value="">Todos</option>
                {filtersMeta.genres.map(g => <option key={g} value={g}>{g}</option>)}
              </select>
            </div>
            <div className="field">
              <label htmlFor="f-platform">Plataforma</label>
              <select id="f-platform" className="select" value={platform} onChange={e => update({ platform: e.target.value })}>
                <option value="">Todas</option>
                {filtersMeta.platforms.map(p => <option key={p} value={p}>{p}</option>)}
              </select>
            </div>
            <div className="field">
              <label htmlFor="f-rating">Puntuación mínima</label>
              <select id="f-rating" className="select" value={minRating} onChange={e => update({ minRating: e.target.value })}>
                <option value="">Cualquiera</option>
                {[5, 4, 3, 2, 1].map(n => <option key={n} value={n}>{'★'.repeat(n)} {n < 5 ? 'o más' : ''}</option>)}
              </select>
            </div>
            <div className="field">
              <label htmlFor="f-review">Reseña</label>
              <select id="f-review" className="select" value={reviewed} onChange={e => update({ reviewed: e.target.value })}>
                <option value="">Indiferente</option>
                <option value="true">Con reseña</option>
                <option value="false">Sin reseña</option>
              </select>
            </div>
          </div>
        </div>
      )}

      {data && (
        <div className="result-count" aria-live="polite">
          <span>{total} {total === 1 ? 'juego' : 'juegos'}</span>
          {activeFilters > 0 && (
            <button className="btn btn-ghost btn-sm" onClick={clearAll}><X size={14} /> Limpiar filtros</button>
          )}
        </div>
      )}

      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {!data && !error && <CardGridSkeleton />}

      {data && data.content.length === 0 && (
        activeFilters > 0 ? (
          <EmptyState icon={Search} title="Sin resultados">No hay juegos que coincidan con los filtros actuales.</EmptyState>
        ) : (
          <EmptyState icon={LibraryIcon} title="Tu biblioteca está vacía"
            action={<button className="btn btn-primary" onClick={() => openAddGame('library')}><Plus size={18} /> Añadir tu primer juego</button>}>
            Busca cualquier juego y añádelo con un clic: la portada y los datos se rellenan solos.
          </EmptyState>
        )
      )}

      {data && data.content.length > 0 && (
        <div className="grid-games" style={{ opacity: data.refreshing ? 0.6 : 1, transition: 'opacity .2s' }}>
          {data.content.map(g => (
            <GameCard key={g.id} game={g} onStatusChange={actions.changeStatus} onDelete={actions.requestDelete} />
          ))}
        </div>
      )}

      {totalPages > 1 && (
        <nav className="pagination" aria-label="Paginación">
          <button className="btn btn-secondary btn-sm" disabled={page === 0} onClick={() => update({ page: page - 1 || '' }, false)}>
            <ChevronLeft size={16} /> Anterior
          </button>
          <span>Página {page + 1} de {totalPages}</span>
          <button className="btn btn-secondary btn-sm" disabled={page + 1 >= totalPages} onClick={() => update({ page: page + 1 }, false)}>
            Siguiente <ChevronRight size={16} />
          </button>
        </nav>
      )}

      <ConfirmDialog
        open={!!actions.pendingDelete}
        title="Eliminar juego"
        message={`¿Eliminar «${actions.pendingDelete?.name}» de tu biblioteca? También se borrarán tu reseña y su posición en los rankings.`}
        confirmLabel="Eliminar"
        danger
        onConfirm={actions.confirmDelete}
        onClose={actions.cancelDelete}
      />
    </>
  )
}
