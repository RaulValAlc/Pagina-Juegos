import { Outlet, useLocation } from 'react-router-dom'
import { Moon, Sun, Plus } from 'lucide-react'
import Sidebar from './Sidebar'
import NotificationBell from './NotificationBell'
import { useTheme } from '../../context/ThemeContext'
import { useAddGame } from '../../context/AddGameContext'

export default function Layout() {
  const { theme, toggle } = useTheme()
  const { openAddGame } = useAddGame()
  const { pathname } = useLocation()

  return (
    <div className="app-shell">
      <a href="#main" className="sr-only">Saltar al contenido</a>
      <Sidebar />
      <div className="main">
        <header className="topbar">
          <div className="spacer" />
          <button className="btn btn-primary add-game-btn" aria-label="Añadir juego" onClick={() => openAddGame(pathname.startsWith('/wishlist') ? 'wishlist' : 'library')}>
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
