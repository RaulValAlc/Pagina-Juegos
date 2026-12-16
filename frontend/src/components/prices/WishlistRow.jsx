import { memo } from 'react'
import { Link } from 'react-router-dom'
import { ExternalLink, Target, ShoppingCart, Trash2, History } from 'lucide-react'
import Cover from '../ui/Cover'
import DealBadge, { dealTone } from './DealBadge'
import { formatPrice, formatSignedPrice, formatRelative } from '../../lib/format'

function WishlistRow({ item, onPurchase, onRemove }) {
  const p = item.pricing || {}
  const best = p.bestOffer
  const tone = dealTone(p.dealStatus)
  const currency = p.currency || 'EUR'
  return (
    <article className={`wish-item ${tone !== 'neutral' ? `deal-${tone}` : ''}`}>
      <Link to={`/games/${item.catalogGameId}`} className="wish-cover" aria-label={`Ver ficha de ${item.name}`}>
        <Cover src={item.coverUrl} alt="" />
      </Link>
      <div style={{ minWidth: 0 }}>
        <Link to={`/games/${item.catalogGameId}`} className="wish-title">{item.name}</Link>
        <div className="wish-meta">
          <DealBadge status={item.priceComparable ? p.dealStatus : 'UNSUPPORTED_PLATFORM'} />
          <span>{item.platform}</span>
          {best && <span>Más barato en <strong>{best.storeName}</strong>{best.storeType === 'KEYSHOP' ? ' (marketplace)' : ''}</span>}
          {item.targetPrice != null && (
            <span className={item.targetReached ? 'text-green' : ''}>
              <Target size={13} style={{ verticalAlign: -2 }} /> Objetivo {formatPrice(item.targetPrice, currency)}{item.targetReached ? ' · ¡alcanzado!' : ''}
            </span>
          )}
        </div>
        <div className="wish-meta tiny faint" style={{ marginTop: 4 }}>
          {p.recordedLow != null && <span>Mínimo registrado {formatPrice(p.recordedLow, currency)}</span>}
          {p.diffFromRecordedLow != null && p.diffFromRecordedLow > 0 && <span>{formatSignedPrice(p.diffFromRecordedLow, currency)} sobre el mínimo</span>}
          {p.globalLow != null && <span>Mínimo global {formatPrice(p.globalLow, currency)}</span>}
          {p.pricesUpdatedAt && <span>Actualizado {formatRelative(p.pricesUpdatedAt)}</span>}
        </div>
      </div>
      <div className="wish-price">
        <div className="now">
          {best?.discountPercent > 0 && <span className="discount-tag">-{best.discountPercent}%</span>}
          {best ? formatPrice(best.price, best.currency) : <span className="muted small">{item.priceComparable ? (p.pricesUpdatedAt ? 'Sin ofertas' : 'Buscando precios…') : 'No comparable'}</span>}
        </div>
        <div className="wish-actions">
          {best?.url && (
            <a className="btn btn-primary btn-sm" href={best.url} target="_blank" rel="noopener noreferrer nofollow">
              Comprar <ExternalLink size={13} />
            </a>
          )}
          <Link className="icon-btn icon-btn-sm" to={`/games/${item.catalogGameId}`} title="Historial y comparador" aria-label={`Historial de precios de ${item.name}`}>
            <History size={16} />
          </Link>
          <button className="icon-btn icon-btn-sm" onClick={() => onPurchase(item)} title="Ya lo he comprado" aria-label={`Marcar ${item.name} como comprado`}>
            <ShoppingCart size={16} />
          </button>
          <button className="icon-btn icon-btn-sm" onClick={() => onRemove(item)} title="Quitar de la lista" aria-label={`Quitar ${item.name} de la lista`}>
            <Trash2 size={16} />
          </button>
        </div>
      </div>
    </article>
  )
}

export default memo(WishlistRow)
