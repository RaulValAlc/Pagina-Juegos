import { useCallback, useEffect, useState } from 'react'
import { Heart, Plus } from 'lucide-react'
import WishlistRow from '../components/prices/WishlistRow'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import EmptyState from '../components/ui/EmptyState'
import { RowsSkeleton } from '../components/ui/Skeleton'
import DealBadge from '../components/prices/DealBadge'
import { wishlistApi } from '../api/endpoints'
import { useAddGame } from '../context/AddGameContext'
import { useToast } from '../context/ToastContext'
import { getErrorMessage } from '../lib/errors'
import { WISHLIST_SORTS } from '../lib/constants'

export default function Wishlist() {
  const { openAddGame, revision, notifyChanged } = useAddGame()
  const toast = useToast()
  const [sort, setSort] = useState(() => localStorage.getItem('lj-wishlist-sort') || 'added')
  const [items, setItems] = useState(null)
  const [error, setError] = useState(null)
  const [removing, setRemoving] = useState(null)

  const load = useCallback(() => {
    setError(null)
    return wishlistApi.list(sort).then(setItems).catch(err => setError(getErrorMessage(err)))
  }, [sort])

  useEffect(() => { localStorage.setItem('lj-wishlist-sort', sort); load() }, [load, sort, revision])

  // Los precios de los juegos recién añadidos se consultan en segundo plano: se recarga una vez.
  useEffect(() => {
    if (!items?.some(i => i.priceComparable && !i.pricing?.pricesUpdatedAt)) return undefined
    const id = setTimeout(load, 8000)
    return () => clearTimeout(id)
  }, [items, load])

  const purchase = async item => {
    try {
      await wishlistApi.purchase(item.id)
      toast.success(`«${item.name}» movido a tu biblioteca como comprado`)
      notifyChanged()
    } catch (err) {
      toast.error(getErrorMessage(err))
    }
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Lista de deseos</h1>
          <p>Compara precios, sigue su evolución y recibe avisos cuando bajen.</p>
        </div>
        <div className="page-actions">
          <select className="select" value={sort} onChange={e => setSort(e.target.value)} aria-label="Ordenar por" style={{ width: 'auto' }}>
            {WISHLIST_SORTS.map(s => <option key={s.value} value={s.value}>{s.label}</option>)}
          </select>
          <button className="btn btn-primary" onClick={() => openAddGame('wishlist')}><Plus size={18} /> Añadir juego</button>
        </div>
      </div>

      {items?.length > 0 && (
        <div className="legend-bar" aria-label="Leyenda de indicadores">
          {['NEW_LOW', 'AT_LOW', 'NEAR_LOW', 'ABOVE_LOW'].map(s => <DealBadge key={s} status={s} />)}
          <span className="tiny faint" style={{ alignSelf: 'center' }}>respecto al mínimo registrado por la aplicación</span>
        </div>
      )}

      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {!items && !error && <RowsSkeleton />}
      {items?.length === 0 && (
        <EmptyState icon={Heart} title="Tu lista de deseos está vacía"
          action={<button className="btn btn-primary" onClick={() => openAddGame('wishlist')}><Plus size={18} /> Añadir un juego</button>}>
          Añade juegos para comparar precios entre tiendas, ver su historial y recibir un aviso cuando lleguen a tu precio objetivo.
        </EmptyState>
      )}
      {items?.length > 0 && (
        <div className="wish-list">
          {items.map(item => <WishlistRow key={item.id} item={item} onPurchase={purchase} onRemove={setRemoving} />)}
        </div>
      )}

      <ConfirmDialog
        open={!!removing}
        title="Quitar de la lista"
        message={`¿Quitar «${removing?.name}» de tu lista de deseos?`}
        confirmLabel="Quitar"
        danger
        onConfirm={async () => {
          try {
            await wishlistApi.remove(removing.id)
            toast.success('Quitado de tu lista de deseos')
            setItems(list => list.filter(i => i.id !== removing.id))
          } catch (err) {
            toast.error(getErrorMessage(err))
            throw err
          }
        }}
        onClose={() => setRemoving(null)}
      />
    </>
  )
}
