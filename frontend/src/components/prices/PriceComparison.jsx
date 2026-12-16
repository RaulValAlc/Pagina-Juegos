import { useCallback, useEffect, useState } from 'react'
import { RefreshCw, ExternalLink, Store, KeyRound, AlertTriangle, CheckCircle2, XCircle, MinusCircle, Info, Ticket } from 'lucide-react'
import Spinner from '../ui/Spinner'
import { Skeleton } from '../ui/Skeleton'
import DealBadge from './DealBadge'
import { catalogApi } from '../../api/endpoints'
import { getErrorMessage } from '../../lib/errors'
import { formatPrice, formatRelative, formatSignedPrice, formatDate } from '../../lib/format'
import { useToast } from '../../context/ToastContext'

/** Comparador de precios: ofertas actuales ordenadas de menor a mayor, separando tiendas oficiales y marketplaces de claves. */
export default function PriceComparison({ catalogGameId, comparable = true, onUpdated }) {
  const toast = useToast()
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [refreshing, setRefreshing] = useState(false)

  const load = useCallback(() => {
    setError(null)
    return catalogApi.prices(catalogGameId)
      .then(setData)
      .catch(err => setError(getErrorMessage(err, 'No se han podido cargar los precios')))
  }, [catalogGameId])

  useEffect(() => { if (comparable) load() }, [load, comparable])

  const refresh = async () => {
    setRefreshing(true)
    try {
      const res = await catalogApi.refreshPrices(catalogGameId)
      setData(res)
      onUpdated?.()
      if (res.message) toast.info(res.message)
    } catch (err) {
      toast.error(getErrorMessage(err))
    } finally {
      setRefreshing(false)
    }
  }

  if (!comparable) {
    return (
      <section className="card">
        <h2 className="card-title"><Store size={18} /> Precios</h2>
        <div className="alert alert-info"><Info size={18} />
          <div>Las tiendas integradas venden juegos de PC. Cambia la plataforma a PC en tu lista de deseos para comparar precios.</div>
        </div>
      </section>
    )
  }

  const offers = data?.offers || []
  const official = offers.filter(o => o.storeType === 'OFFICIAL')
  const keyshops = offers.filter(o => o.storeType === 'KEYSHOP')
  const best = data?.summary?.bestOffer
  const s = data?.summary
  const currency = data?.currency || 'EUR'

  return (
    <section className="card" aria-labelledby="prices-title">
      <div className="section-head" style={{ marginBottom: 16 }}>
        <h2 id="prices-title" className="card-title" style={{ margin: 0 }}><Store size={18} /> Comparador de precios</h2>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          {data?.updatedAt && <span className="tiny faint">Actualizado {formatRelative(data.updatedAt)}</span>}
          <button className="btn btn-secondary btn-sm" onClick={refresh} disabled={refreshing} aria-label="Actualizar precios">
            {refreshing ? <Spinner size={14} /> : <RefreshCw size={14} />} Actualizar
          </button>
        </div>
      </div>

      {error && <div className="alert alert-error" role="alert"><AlertTriangle size={18} /> {error}</div>}
      {!data && !error && (
        <div aria-busy="true">
          <div className="price-summary">{[0, 1, 2, 3].map(i => <Skeleton key={i} height={74} style={{ borderRadius: 8 }} />)}</div>
          {[0, 1, 2].map(i => <Skeleton key={i} height={62} style={{ borderRadius: 8, marginTop: 8 }} />)}
        </div>
      )}

      {data && (
        <>
          <div className="price-summary">
            <div className="price-stat">
              <div className="label">Mejor precio actual</div>
              <div className="value">{formatPrice(best?.price, currency)}</div>
              <div className="sub">{best ? best.storeName : 'Sin ofertas'}</div>
            </div>
            <div className="price-stat">
              <div className="label">Mínimo registrado</div>
              <div className="value">{formatPrice(s?.recordedLow, currency)}</div>
              <div className="sub">{s?.recordedLowAt ? formatDate(s.recordedLowAt) : 'Aún sin datos'}</div>
            </div>
            <div className="price-stat">
              <div className="label">Diferencia con el mínimo</div>
              <div className={`value ${s?.diffFromRecordedLow > 0 ? 'text-red' : s?.diffFromRecordedLow === 0 ? 'text-green' : ''}`}>
                {s?.diffFromRecordedLow != null ? formatSignedPrice(s.diffFromRecordedLow, currency) : '—'}
              </div>
              <div className="sub"><DealBadge status={s?.dealStatus} /></div>
            </div>
            {s?.globalLow != null && (
              <div className="price-stat">
                <div className="label">Mínimo histórico global</div>
                <div className="value">{formatPrice(s.globalLow, currency)}</div>
                <div className="sub" title="Dato del proveedor externo, no registrado por esta aplicación">{s.globalLowSource}</div>
              </div>
            )}
          </div>

          {data.message && (
            <div className="alert alert-info" style={{ marginBottom: 12 }}><Info size={18} /><div>{data.message}</div></div>
          )}

          {offers.length === 0 ? (
            <p className="muted small" style={{ padding: '10px 0' }}>
              No hay ofertas disponibles ahora mismo en las tiendas integradas para este juego.
            </p>
          ) : (
            <div className="offers">
              {official.length > 0 && (
                <>
                  <div className="offer-group-title"><Store size={14} /> Tiendas oficiales</div>
                  {official.map(o => <OfferRow key={o.storeKey} offer={o} best={best?.storeKey === o.storeKey} />)}
                </>
              )}
              {keyshops.length > 0 && (
                <>
                  <div className="offer-group-title"><KeyRound size={14} /> Marketplaces de claves</div>
                  {keyshops.map(o => <OfferRow key={o.storeKey} offer={o} best={best?.storeKey === o.storeKey} />)}
                  <p className="tiny faint">
                    Los marketplaces de claves son tiendas de terceros: el precio final puede incluir comisiones de pago y la región o
                    procedencia de la clave puede variar. Revisa las condiciones antes de comprar.
                  </p>
                </>
              )}
            </div>
          )}

          <div className="provider-status" aria-label="Estado de los proveedores">
            {data.providers?.map(p => (
              <span key={p.key} title={p.message || ''}>
                {!p.enabled ? <MinusCircle size={13} /> : p.ok ? <CheckCircle2 size={13} className="text-green" /> : <XCircle size={13} className="text-red" />}
                {p.name}{!p.enabled ? ' (no configurado)' : !p.ok ? ' (sin respuesta)' : ''}
              </span>
            ))}
          </div>
          <p className="attribution">
            Precios de <a href="https://store.steampowered.com" target="_blank" rel="noreferrer">Steam</a>
            {data.providers?.some(p => p.key === 'itad' && p.enabled) && <>, <a href="https://isthereanydeal.com" target="_blank" rel="noreferrer">IsThereAnyDeal</a></>}
            {data.providers?.some(p => p.key === 'ggdeals' && p.enabled) && <>, <a href="https://gg.deals" target="_blank" rel="noreferrer">GG.deals</a></>}
            . Región {data.country}, precios en {currency}. Pueden cambiar en cualquier momento; confirma el precio en la tienda.
          </p>
        </>
      )}
    </section>
  )
}

function OfferRow({ offer, best }) {
  const meta = [
    offer.activation && `Activación: ${offer.activation}`,
    offer.edition,
    offer.region && `Región: ${offer.region}`,
    offer.feesNote,
    offer.storeLowPrice != null && `Mínimo en la tienda: ${formatPrice(offer.storeLowPrice, offer.currency)}`,
    offer.fetchedAt && `Comprobado ${formatRelative(offer.fetchedAt)}`
  ].filter(Boolean)
  return (
    <div className={`offer ${best ? 'best' : ''}`}>
      <div style={{ minWidth: 0 }}>
        <div className="offer-store">
          {offer.storeName}
          {best && <span className="badge badge-green">Más barato</span>}
          {offer.voucher && <span className="badge badge-orange"><Ticket size={12} /> Cupón {offer.voucher}</span>}
        </div>
        <div className="offer-meta">{meta.map(m => <span key={m}>{m}</span>)}</div>
        {offer.provider && <div className="tiny faint">vía {offer.provider}</div>}
      </div>
      <div className="offer-price">
        <div style={{ display: 'flex', alignItems: 'center', gap: 8, justifyContent: 'flex-end' }}>
          {offer.discountPercent > 0 && <span className="discount-tag">-{offer.discountPercent}%</span>}
          <span className="now">{formatPrice(offer.price, offer.currency)}</span>
        </div>
        {offer.regularPrice != null && Number(offer.regularPrice) > Number(offer.price) && (
          <div className="was">{formatPrice(offer.regularPrice, offer.currency)}</div>
        )}
      </div>
      {offer.url ? (
        <a className="btn btn-primary btn-sm" href={offer.url} target="_blank" rel="noopener noreferrer nofollow">
          Ver oferta <ExternalLink size={14} />
        </a>
      ) : <span />}
    </div>
  )
}
