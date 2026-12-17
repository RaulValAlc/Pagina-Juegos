import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { authApi } from '../api/endpoints'
import { isServerWaking } from '../api/client'

// En hosting gratuito (Render) el backend se duerme sin visitas y tarda ~1 min en arrancar;
// mientras tanto el proxy responde 502/503/504. Se reintenta durante un máximo de ~3 minutos.
const WAKE_RETRY_MS = 5000
const WAKE_MAX_ATTEMPTS = 36

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [sessionExpired, setSessionExpired] = useState(false)
  const [waking, setWaking] = useState(false)

  // Restaura la sesión al recargar: la cookie HttpOnly la valida el backend.
  useEffect(() => {
    // Limpieza de la versión anterior, que guardaba el token en localStorage.
    localStorage.removeItem('token')
    localStorage.removeItem('user')
    let active = true
    let timer
    const check = attempt => {
      authApi.me()
        .then(u => { if (active) { setUser(u); setWaking(false); setLoading(false) } })
        .catch(err => {
          if (!active) return
          if (isServerWaking(err) && attempt < WAKE_MAX_ATTEMPTS) {
            setWaking(true)
            timer = setTimeout(() => check(attempt + 1), WAKE_RETRY_MS)
            return
          }
          setUser(null)
          setWaking(false)
          setLoading(false)
        })
    }
    check(1)
    return () => { active = false; clearTimeout(timer) }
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
    () => ({ user, loading, waking, login, register, logout, sessionExpired, clearExpired: () => setSessionExpired(false) }),
    [user, loading, waking, login, register, logout, sessionExpired]
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used within an AuthProvider')
  return ctx
}
