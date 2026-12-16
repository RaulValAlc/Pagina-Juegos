import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { authApi } from '../api/endpoints'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [sessionExpired, setSessionExpired] = useState(false)

  // Restaura la sesión al recargar: la cookie HttpOnly la valida el backend.
  useEffect(() => {
    // Limpieza de la versión anterior, que guardaba el token en localStorage.
    localStorage.removeItem('token')
    localStorage.removeItem('user')
    let active = true
    authApi.me()
      .then(u => { if (active) setUser(u) })
      .catch(() => { if (active) setUser(null) })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [])

  useEffect(() => {
    const onExpired = () => {
      setUser(current => {
        if (current) setSessionExpired(true)
        return null
      })
    }
    window.addEventListener('auth:expired', onExpired)
    return () => window.removeEventListener('auth:expired', onExpired)
  }, [])

  const login = useCallback(async (username, password) => {
    const res = await authApi.login(username, password)
    setSessionExpired(false)
    setUser(res.user)
    return res.user
  }, [])

  const register = useCallback(async payload => {
    const res = await authApi.register(payload)
    setSessionExpired(false)
    setUser(res.user)
    return res.user
  }, [])

  const logout = useCallback(async () => {
    try {
      await authApi.logout()
    } finally {
      setUser(null)
    }
  }, [])

  const value = useMemo(
    () => ({ user, loading, login, register, logout, sessionExpired, clearExpired: () => setSessionExpired(false) }),
    [user, loading, login, register, logout, sessionExpired]
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used within an AuthProvider')
  return ctx
}
