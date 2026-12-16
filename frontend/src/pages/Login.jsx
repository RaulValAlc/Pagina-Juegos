import { useState } from 'react'
import { Link } from 'react-router-dom'
import { AlertTriangle, Clock } from 'lucide-react'
import AuthLayout from '../components/layout/AuthLayout'
import PasswordInput from '../components/ui/PasswordInput'
import Spinner from '../components/ui/Spinner'
import { useAuth } from '../context/AuthContext'
import { getErrorMessage } from '../lib/errors'

export default function Login() {
  const { login, sessionExpired, clearExpired } = useAuth()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const submit = async e => {
    e.preventDefault()
    if (!username.trim() || !password) {
      setError('Introduce tu usuario o email y tu contraseña')
      return
    }
    setBusy(true)
    setError(null)
    try {
      await login(username.trim(), password)
      clearExpired()
      // La redirección la hace PublicOnlyRoute al detectar la sesión.
    } catch (err) {
      setError(getErrorMessage(err, 'No se ha podido iniciar sesión'))
      setBusy(false)
    }
  }

  return (
    <AuthLayout>
      <h1>Iniciar sesión</h1>
      <p className="lead">Bienvenido de nuevo. Accede a tu biblioteca.</p>
      {sessionExpired && !error && (
        <div className="alert alert-warning" style={{ marginBottom: 16 }}><Clock size={18} /> Tu sesión ha caducado. Vuelve a iniciar sesión.</div>
      )}
      {error && <div className="alert alert-error" role="alert" style={{ marginBottom: 16 }}><AlertTriangle size={18} /> {error}</div>}
      <form onSubmit={submit} noValidate>
        <div className="field">
          <label htmlFor="username">Usuario o email</label>
          <input id="username" className="input" value={username} onChange={e => setUsername(e.target.value)}
            autoComplete="username" autoFocus maxLength={254} required />
        </div>
        <div className="field">
          <label htmlFor="password">Contraseña</label>
          <PasswordInput id="password" value={password} onChange={e => setPassword(e.target.value)} autoComplete="current-password" />
        </div>
        <button className="btn btn-primary btn-lg btn-block" disabled={busy}>{busy && <Spinner size={18} />} Entrar</button>
      </form>
      <p className="auth-switch">¿No tienes cuenta? <Link to="/register">Regístrate</Link></p>
    </AuthLayout>
  )
}
