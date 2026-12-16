import axios from 'axios'

/**
 * Cliente HTTP de la API. La sesión viaja en una cookie HttpOnly (no accesible desde JS),
 * y la cabecera X-Requested-With es obligatoria para las peticiones que modifican datos
 * (protección CSRF en el backend).
 */
const api = axios.create({
  baseURL: '/api',
  withCredentials: true,
  timeout: 45000,
  headers: { 'X-Requested-With': 'XMLHttpRequest' }
})

const AUTH_ENDPOINTS = ['/auth/login', '/auth/register', '/auth/me', '/auth/logout']

api.interceptors.response.use(
  response => response,
  error => {
    const status = error.response?.status
    const url = error.config?.url || ''
    if (status === 401 && !AUTH_ENDPOINTS.some(e => url.startsWith(e))) {
      // La sesión caducó: se avisa a AuthContext sin recargar la página.
      window.dispatchEvent(new CustomEvent('auth:expired'))
    }
    return Promise.reject(error)
  }
)

export default api
