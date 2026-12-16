import { Gamepad2, Library, LineChart, BellRing, Trophy } from 'lucide-react'

export default function AuthLayout({ children }) {
  return (
    <div className="auth-page">
      <aside className="auth-visual" aria-hidden="true">
        <div className="sidebar-brand" style={{ padding: 0, color: '#fff' }}>
          <span className="brand-mark"><Gamepad2 size={18} /></span> ListaJuegos
        </div>
        <div>
          <h2>Tu colección de juegos, ordenada y al mejor precio.</h2>
          <ul>
            <li><Library size={20} /> Biblioteca con estados, puntuaciones y reseñas</li>
            <li><LineChart size={20} /> Comparador e historial de precios</li>
            <li><BellRing size={20} /> Avisos cuando un juego llega a tu precio objetivo</li>
            <li><Trophy size={20} /> Rankings personalizados</li>
          </ul>
        </div>
        <p style={{ color: 'rgba(255,255,255,.55)', fontSize: 13 }}>Datos de juegos por RAWG · Precios de Steam y proveedores autorizados</p>
      </aside>
      <div className="auth-form-wrap">
        <div className="auth-card">{children}</div>
      </div>
    </div>
  )
}
