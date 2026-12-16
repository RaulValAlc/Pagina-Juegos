import { Link } from 'react-router-dom'

export default function NotFound() {
  return (
    <div className="not-found">
      <div>
        <div className="code">404</div>
        <h1 style={{ fontSize: 22, marginTop: 8 }}>Página no encontrada</h1>
        <p className="muted" style={{ margin: '8px 0 20px' }}>La página que buscas no existe o se ha movido.</p>
        <Link to="/" className="btn btn-primary">Volver al inicio</Link>
      </div>
    </div>
  )
}
