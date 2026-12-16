import { useCallback, useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Bell, BellRing, TrendingDown, CheckCheck } from 'lucide-react'
import Dropdown from '../ui/Dropdown'
import Spinner from '../ui/Spinner'
import { notificationsApi } from '../../api/endpoints'
import { formatRelative } from '../../lib/format'

const POLL_MS = 60000

export default function NotificationBell() {
  const [count, setCount] = useState(0)
  const [items, setItems] = useState(null)
  const navigate = useNavigate()

  const refreshCount = useCallback(() => {
    notificationsApi.unreadCount().then(r => setCount(r.count)).catch(() => {})
  }, [])

  useEffect(() => {
    refreshCount()
    const id = setInterval(() => { if (document.visibilityState === 'visible') refreshCount() }, POLL_MS)
    return () => clearInterval(id)
  }, [refreshCount])

  const load = () => {
    setItems(null)
    notificationsApi.list().then(p => setItems(p.content)).catch(() => setItems([]))
  }

  const open = async (n, close) => {
    close()
    if (!n.read) {
      notificationsApi.markRead(n.id).then(refreshCount).catch(() => {})
    }
    if (n.catalogGameId) navigate(`/games/${n.catalogGameId}`)
  }

  const readAll = async () => {
    await notificationsApi.markAllRead().catch(() => {})
    setItems(list => list?.map(n => ({ ...n, read: true })))
    setCount(0)
  }

  return (
    <Dropdown
      menuClassName="notif-panel"
      trigger={({ toggle, open: isOpen }) => (
        <button
          className="icon-btn"
          aria-label={count ? `Notificaciones (${count} sin leer)` : 'Notificaciones'}
          aria-expanded={isOpen}
          onClick={() => { if (!isOpen) load(); toggle() }}
        >
          <Bell size={20} />
          {count > 0 && <span className="dot">{count > 9 ? '9+' : count}</span>}
        </button>
      )}
    >
      {({ close }) => (
        <>
          <div className="notif-head">
            <strong>Notificaciones</strong>
            {count > 0 && (
              <button className="btn btn-ghost btn-sm" onClick={readAll}>
                <CheckCheck size={15} /> Marcar todo leído
              </button>
            )}
          </div>
          <div className="notif-list">
            {items === null && <div style={{ padding: 20, textAlign: 'center' }}><Spinner label="Cargando" /></div>}
            {items?.length === 0 && (
              <p className="muted small" style={{ padding: 20, textAlign: 'center' }}>
                No tienes notificaciones. Te avisaremos cuando un juego de tu lista alcance tu precio objetivo o un nuevo mínimo.
              </p>
            )}
            {items?.map(n => (
              <button key={n.id} className={`notif-item ${n.read ? '' : 'unread'}`} onClick={() => open(n, close)}>
                <span className={`stat-icon ${n.type === 'NEW_LOW' ? 'tone-blue' : 'tone-green'}`} style={{ width: 34, height: 34 }}>
                  {n.type === 'NEW_LOW' ? <TrendingDown size={17} /> : <BellRing size={17} />}
                </span>
                <span>
                  <span className="title">{n.title}</span>
                  <span className="msg" style={{ display: 'block' }}>{n.message}</span>
                  <span className="tiny faint">{formatRelative(n.createdAt)}</span>
                </span>
              </button>
            ))}
          </div>
        </>
      )}
    </Dropdown>
  )
}
