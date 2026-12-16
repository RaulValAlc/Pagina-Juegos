import { useState } from 'react'
import { Link } from 'react-router-dom'
import { AlertTriangle } from 'lucide-react'
import AuthLayout from '../components/layout/AuthLayout'
import PasswordInput from '../components/ui/PasswordInput'
import Spinner from '../components/ui/Spinner'
import { useAuth } from '../context/AuthContext'
import { getErrorMessage, getFieldErrors } from '../lib/errors'

const USERNAME_RE = /^[A-Za-z0-9_.-]{3,30}$/
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

export function validateRegistration({ username, email, password, confirm }) {
  const errors = {}
  if (!USERNAME_RE.test(username.trim())) errors.username = 'Entre 3 y 30 caracteres: letras, números, punto, guion o guion bajo'
  if (!EMAIL_RE.test(email.trim())) errors.email = 'Introduce un email válido'
  if (password.length < 8 || password.length > 72) errors.password = 'La contraseña debe tener entre 8 y 72 caracteres'
  else if (!/[A-Za-z]/.test(password) || !/\d/.test(password)) errors.password = 'Debe incluir al menos una letra y un número'
  if (confirm !== password) errors.confirm = 'Las contraseñas no coinciden'
  return errors
}

export function passwordStrength(pw) {
  let score = 0
  if (pw.length >= 8) score++
  if (pw.length >= 12) score++
  if (/[a-z]/.test(pw) && /[A-Z]/.test(pw)) score++
  if (/\d/.test(pw) && /[^A-Za-z0-9]/.test(pw)) score++
  return score
}

const STRENGTH = ['Muy débil', 'Débil', 'Aceptable', 'Buena', 'Fuerte']
const STRENGTH_COLORS = ['var(--red)', 'var(--red)', 'var(--orange)', 'var(--blue)', 'var(--green)']

export default function Register() {
  const { register } = useAuth()
  const [form, setForm] = useState({ username: '', email: '', password: '', confirm: '' })
  const [errors, setErrors] = useState({})
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const set = k => e => setForm(f => ({ ...f, [k]: e.target.value }))
  const strength = passwordStrength(form.password)

  const submit = async e => {
    e.preventDefault()
    const v = validateRegistration(form)
    setErrors(v)
    setError(null)
    if (Object.keys(v).length) return
    setBusy(true)
    try {
      await register({ username: form.username.trim(), email: form.email.trim(), password: form.password })
    } catch (err) {
      setErrors(getFieldErrors(err))
      setError(getErrorMessage(err, 'No se ha podido crear la cuenta'))
      setBusy(false)
    }
  }

  const fieldError = name => errors[name] && <span className="field-error" id={`${name}-error`}>{errors[name]}</span>

  return (
    <AuthLayout>
      <h1>Crear cuenta</h1>
      <p className="lead">Empieza a organizar tus juegos en menos de un minuto.</p>
      {error && <div className="alert alert-error" role="alert" style={{ marginBottom: 16 }}><AlertTriangle size={18} /> {error}</div>}
      <form onSubmit={submit} noValidate>
        <div className="field">
          <label htmlFor="username">Nombre de usuario</label>
          <input id="username" className="input" value={form.username} onChange={set('username')} autoComplete="username"
            autoFocus maxLength={30} aria-invalid={!!errors.username} aria-describedby="username-error" required />
          {fieldError('username')}
        </div>
        <div className="field">
          <label htmlFor="email">Email</label>
          <input id="email" className="input" type="email" value={form.email} onChange={set('email')} autoComplete="email"
            maxLength={254} aria-invalid={!!errors.email} aria-describedby="email-error" required />
          {fieldError('email')}
        </div>
        <div className="field">
          <label htmlFor="password">Contraseña</label>
          <PasswordInput id="password" value={form.password} onChange={set('password')} autoComplete="new-password"
            invalid={!!errors.password} describedBy="password-error password-strength" />
          {form.password && (
            <>
              <div className="password-meter" aria-hidden="true">
                {[0, 1, 2, 3].map(i => <span key={i} style={{ background: i < strength ? STRENGTH_COLORS[strength] : undefined }} />)}
              </div>
              <span className="field-hint" id="password-strength">Seguridad: {STRENGTH[strength]}</span>
            </>
          )}
          {fieldError('password') || (!form.password && <span className="field-hint">Mínimo 8 caracteres, con al menos una letra y un número.</span>)}
        </div>
        <div className="field">
          <label htmlFor="confirm">Repite la contraseña</label>
          <PasswordInput id="confirm" value={form.confirm} onChange={set('confirm')} autoComplete="new-password"
            invalid={!!errors.confirm} describedBy="confirm-error" />
          {fieldError('confirm')}
        </div>
        <button className="btn btn-primary btn-lg btn-block" disabled={busy}>{busy && <Spinner size={18} />} Crear cuenta</button>
      </form>
      <p className="auth-switch">¿Ya tienes cuenta? <Link to="/login">Inicia sesión</Link></p>
    </AuthLayout>
  )
}
