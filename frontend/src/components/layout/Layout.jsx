import { useState } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import { Menu, Moon, Sun, Plus } from 'lucide-react'
import Sidebar from './Sidebar'
import NotificationBell from './NotificationBell'
import { useTheme } from '../../context/ThemeContext'
import { useAddGame } from '../../context/AddGameContext'

export default function Layout() {
  const [menuOpen, setMenuOpen] = useState(false)
  const { theme, toggle } = useTheme()
  const { openAddGame } = useAddGame()
  const { pathname } = useLocation()

  return (
    <div className="app-shell">
      <a href="#main" className="sr-only">Saltar al contenido</a>
      <Sidebar open={menuOpen} onNavigate={() => setMenuOpen(false)} />
      <div className="main">
        <header className="topbar">
          <button className="icon-btn menu-toggle" onClick={() => setMenuOpen(true)} aria-label="Abrir menú">
            <Menu size={20} />
          </button>
          <div className="spacer" />
          <button className="btn btn-primary" onClick={() => openAddGame(pathname.startsWith('/wishlist') ? 'wishlist' : 'library')}>
            <Plus size={18} /> <span>Añadir juego</span>
          </button>
          <NotificationBell />
          <button
            className="icon-btn"
            onClick={toggle}
            aria-label={theme === 'dark' ? 'Cambiar a tema claro' : 'Cambiar a tema oscuro'}
            title={theme === 'dark' ? 'Tema claro' : 'Tema oscuro'}
          >
            {theme === 'dark' ? <Sun size={19} /> : <Moon size={19} />}
          </button>
        </header>
        <main id="main" className="content" key={pathname}>
          <Outlet />
        </main>
      </div>
    </div>
  )
}
