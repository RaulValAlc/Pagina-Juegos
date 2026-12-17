import { NavLink } from 'react-router-dom'
import { LayoutDashboard, Library, Heart, Trophy, Gamepad2, LogOut } from 'lucide-react'
import { useAuth } from '../../context/AuthContext'

const LINKS = [
  { to: '/', label: 'Inicio', icon: LayoutDashboard, end: true },
  { to: '/library', label: 'Biblioteca', icon: Library },
  { to: '/wishlist', label: 'Lista de deseos', icon: Heart },
  { to: '/rankings', label: 'Rankings', icon: Trophy }
]

export default function Sidebar() {
  const { user, logout } = useAuth()
  return (
    <aside className="sidebar" aria-label="Navegación principal">
      <div className="sidebar-brand">
        <span className="brand-mark"><Gamepad2 size={18} /></span>
        <span className="sidebar-label">ListaJuegos</span>
      </div>
      <nav className="sidebar-nav">
        <div className="nav-section">Menú</div>
        {LINKS.map(({ to, label, icon: Icon, end }) => (
          <NavLink key={to} to={to} end={end} className="nav-link" title={label} aria-label={label}>
            <Icon size={19} aria-hidden="true" />
            <span className="sidebar-label">{label}</span>
          </NavLink>
        ))}
      </nav>
      <div className="sidebar-footer">
        <div className="user-chip">
          <div className="avatar" aria-hidden="true">{user?.username?.[0]?.toUpperCase()}</div>
          <div className="info">
            <div className="name">{user?.username}</div>
            <div className="tiny faint" style={{ overflow: 'hidden', textOverflow: 'ellipsis' }}>{user?.email}</div>
          </div>
          <button className="icon-btn icon-btn-sm" onClick={logout} aria-label="Cerrar sesión" title="Cerrar sesión">
            <LogOut size={17} />
          </button>
        </div>
      </div>
    </aside>
  )
}
