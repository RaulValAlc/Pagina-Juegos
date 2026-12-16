import { memo } from 'react'
import { Link } from 'react-router-dom'
import { MoreVertical, Trash2, Clock } from 'lucide-react'
import Cover from '../ui/Cover'
import Stars from '../ui/Stars'
import StatusBadge from '../ui/StatusBadge'
import Dropdown from '../ui/Dropdown'
import { STATUSES, STATUS_LABELS } from '../../lib/constants'
import { yearOf } from '../../lib/format'

function GameCard({ game, onStatusChange, onDelete }) {
  const year = yearOf(game.releaseDate)
  return (
    <article className="game-card">
      <Link to={`/games/${game.catalogGameId}`} className="cover-link" aria-label={`Ver ficha de ${game.name}`}>
        <div className="cover">
          <Cover src={game.coverUrl} alt="" />
          <div className="cover-badges">
            <StatusBadge status={game.status} />
          </div>
        </div>
      </Link>
      {(onStatusChange || onDelete) && (
        <div className="card-menu">
          <Dropdown
            trigger={({ toggle, open }) => (
              <button className="icon-btn icon-btn-sm" onClick={toggle} aria-label={`Opciones de ${game.name}`} aria-expanded={open}>
                <MoreVertical size={16} />
              </button>
            )}
          >
            <div className="dropdown-label">Cambiar estado</div>
            {STATUSES.filter(s => s !== game.status).map(s => (
              <button key={s} className="dropdown-item" data-close onClick={() => onStatusChange(game, s)}>
                <span className={`badge badge-dot status-${s}`} style={{ height: 'auto', padding: 0, background: 'none' }} />
                {STATUS_LABELS[s]}
              </button>
            ))}
            <div className="dropdown-sep" />
            <button className="dropdown-item danger" data-close onClick={() => onDelete(game)}>
              <Trash2 size={15} /> Eliminar de la biblioteca
            </button>
          </Dropdown>
        </div>
      )}
      <div className="game-card-body">
        <Link to={`/games/${game.catalogGameId}`} className="game-card-title" title={game.name}>{game.name}</Link>
        <div className="game-card-meta">
          <span>{[game.platform, year].filter(Boolean).join(' · ') || '—'}</span>
          {game.hoursPlayed ? <span className="nowrap"><Clock size={12} style={{ verticalAlign: -1 }} /> {game.hoursPlayed} h</span> : null}
        </div>
        {game.personalRating ? <Stars value={game.personalRating} size={13} /> : null}
      </div>
    </article>
  )
}

export default memo(GameCard)
