import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../../context/AuthContext'
import Spinner from '../ui/Spinner'

export function FullLoader({ waking = false }) {
  return (
    <div className="full-loader" role="status">
      <Spinner size={28} label="Cargando" />
      {waking && (
        <p className="full-loader-text">
          Arrancando el servidor… En el alojamiento gratuito se duerme si nadie lo usa y tarda hasta un minuto en despertar.
        </p>
      )}
    </div>
  )
}

export function ProtectedRoute() {
  const { user, loading, waking } = useAuth()
  const location = useLocation()
  if (loading) return <FullLoader waking={waking} />
  if (!user) return <Navigate to="/login" replace state={{ from: location }} />
  return <Outlet />
}

export function PublicOnlyRoute() {
  const { user, loading, waking } = useAuth()
  const location = useLocation()
  if (loading) return <FullLoader waking={waking} />
  if (user) {
    const from = location.state?.from
    const target = from ? `${from.pathname}${from.search || ''}` : '/'
    return <Navigate to={target} replace />
  }
  return <Outlet />
}
