import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../../context/AuthContext'
import Spinner from '../ui/Spinner'

export function FullLoader() {
  return (
    <div className="full-loader" role="status">
      <Spinner size={28} label="Cargando" />
    </div>
  )
}

export function ProtectedRoute() {
  const { user, loading } = useAuth()
  const location = useLocation()
  if (loading) return <FullLoader />
  if (!user) return <Navigate to="/login" replace state={{ from: location }} />
  return <Outlet />
}

export function PublicOnlyRoute() {
  const { user, loading } = useAuth()
  const location = useLocation()
  if (loading) return <FullLoader />
  if (user) {
    const from = location.state?.from
    const target = from ? `${from.pathname}${from.search || ''}` : '/'
    return <Navigate to={target} replace />
  }
  return <Outlet />
}
