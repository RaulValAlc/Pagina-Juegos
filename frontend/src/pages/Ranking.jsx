import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Trophy, ChevronUp, ChevronDown, Trash2, Plus } from 'lucide-react'
import { gamesApi, rankingsApi } from '../api/endpoints'
import Cover from '../components/ui/Cover'
import Stars from '../components/ui/Stars'
import EmptyState from '../components/ui/EmptyState'
import Modal from '../components/ui/Modal'
import Spinner from '../components/ui/Spinner'
import { RowsSkeleton } from '../components/ui/Skeleton'
import { useToast } from '../context/ToastContext'
import { getErrorMessage } from '../lib/errors'

export default function Ranking() {
  const toast = useToast()
  const [lists, setLists] = useState(null)
  const [current, setCurrent] = useState(null)
  const [items, setItems] = useState(null)
  const [adding, setAdding] = useState(false)

  const loadLists = useCallback(() => rankingsApi.lists().then(l => {
    setLists(l)
    setCurrent(c => (c && l.includes(c) ? c : l[0] || null))
    return l
  }).catch(err => toast.error(getErrorMessage(err))), [toast])

  useEffect(() => { loadLists() }, [loadLists])

  useEffect(() => {
    if (!current) { setItems([]); return }
    setItems(null)
    rankingsApi.list(current).then(setItems).catch(err => toast.error(getErrorMessage(err)))
  }, [current, toast])

  const move = async (item, position) => {
    try {
      setItems(await rankingsApi.reorder(item.id, position))
    } catch (err) {
      toast.error(getErrorMessage(err))
    }
  }

  const remove = async item => {
    try {
      await rankingsApi.remove(item.id)
      const rest = items.filter(i => i.id !== item.id)
      if (!rest.length) await loadLists()
      else setItems(rest.map((i, idx) => ({ ...i, position: idx + 1 })))
      toast.success(`«${item.gameName}» quitado del ranking`)
    } catch (err) {
      toast.error(getErrorMessage(err))
    }
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Rankings</h1>
          <p>Crea tus propias listas ordenadas: favoritos de siempre, mejores del año…</p>
        </div>
        <button className="btn btn-primary" onClick={() => setAdding(true)}><Plus size={18} /> Añadir juego a un ranking</button>
      </div>

      {lists?.length > 0 && (
        <div className="chips" style={{ marginBottom: 18 }} role="group" aria-label="Listas">
          {lists.map(l => <button key={l} className="chip" aria-pressed={l === current} onClick={() => setCurrent(l)}>{l}</button>)}
        </div>
      )}

      {(!lists || items === null) && <RowsSkeleton count={5} height={84} />}
      {lists?.length === 0 && (
        <EmptyState icon={Trophy} title="Aún no tienes rankings"
          action={<button className="btn btn-primary" onClick={() => setAdding(true)}><Plus size={18} /> Crear un ranking</button>}>
          Ordena los juegos de tu biblioteca en listas personalizadas.
        </EmptyState>
      )}
      {items?.length > 0 && (
        <ol className="ranking-list" style={{ listStyle: 'none', padding: 0, margin: 0 }}>
          {items.map((item, idx) => (
            <li key={item.id} className="ranking-item">
              <span className="rank-pos">{item.position}</span>
              <div className="rank-cover"><Cover src={item.coverUrl} alt="" /></div>
              <div style={{ minWidth: 0 }}>
                <Link to={`/games/${item.catalogGameId}`} style={{ fontWeight: 650 }}>{item.gameName}</Link>
                <div>{item.personalRating ? <Stars value={item.personalRating} size={13} /> : <span className="tiny faint">Sin puntuar</span>}</div>
              </div>
              <div className="rank-actions">
                <button className="icon-btn icon-btn-sm" disabled={idx === 0} onClick={() => move(item, item.position - 1)} aria-label={`Subir ${item.gameName}`}><ChevronUp size={18} /></button>
                <button className="icon-btn icon-btn-sm" disabled={idx === items.length - 1} onClick={() => move(item, item.position + 1)} aria-label={`Bajar ${item.gameName}`}><ChevronDown size={18} /></button>
                <button className="icon-btn icon-btn-sm" onClick={() => remove(item)} aria-label={`Quitar ${item.gameName}`}><Trash2 size={16} /></button>
              </div>
            </li>
          ))}
        </ol>
      )}

      {adding && (
        <AddToRankingModal
          lists={lists || []}
          defaultList={current}
          onClose={() => setAdding(false)}
          onAdded={async listName => { await loadLists(); setCurrent(listName); setItems(await rankingsApi.list(listName)) }}
        />
      )}
    </>
  )
}

function AddToRankingModal({ lists, defaultList, onClose, onAdded }) {
  const toast = useToast()
  const [listName, setListName] = useState(defaultList || 'Mis favoritos')
  const [games, setGames] = useState(null)
  const [gameId, setGameId] = useState('')
  const [position, setPosition] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  useEffect(() => {
    gamesApi.list({ sort: 'name', size: 48 }).then(p => setGames(p.content)).catch(() => setGames([]))
  }, [])

  const submit = async e => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await rankingsApi.add({ listName: listName.trim(), gameId: Number(gameId), position: position ? Number(position) : null })
      toast.success('Añadido al ranking')
      await onAdded(listName.trim())
      onClose()
    } catch (err) {
      setError(getErrorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal open onClose={onClose} title="Añadir a un ranking">
      <form onSubmit={submit} noValidate>
        <div className="field">
          <label htmlFor="r-list">Lista</label>
          <input id="r-list" className="input" list="r-lists" value={listName} onChange={e => setListName(e.target.value)} maxLength={100} required />
          <datalist id="r-lists">{lists.map(l => <option key={l} value={l} />)}</datalist>
          <span className="field-hint">Escribe un nombre nuevo para crear otra lista.</span>
        </div>
        <div className="field">
          <label htmlFor="r-game">Juego de tu biblioteca</label>
          {games === null ? <Spinner /> : (
            <select id="r-game" className="select" value={gameId} onChange={e => setGameId(e.target.value)} required>
              <option value="">Selecciona un juego…</option>
              {games.map(g => <option key={g.id} value={g.id}>{g.name}</option>)}
            </select>
          )}
        </div>
        <div className="field">
          <label htmlFor="r-pos">Posición (opcional)</label>
          <input id="r-pos" className="input" type="number" min="1" max="100" value={position} onChange={e => setPosition(e.target.value)} placeholder="Al final" />
        </div>
        {error && <div className="alert alert-error" role="alert" style={{ marginTop: 14 }}>{error}</div>}
        <div className="form-actions">
          <button type="button" className="btn btn-secondary" onClick={onClose}>Cancelar</button>
          <button className="btn btn-primary" disabled={busy || !gameId || !listName.trim()}>{busy && <Spinner size={16} />} Añadir</button>
        </div>
      </form>
    </Modal>
  )
}
