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

/** El servidor no responde todavía (arrancando tras dormir, o caído): conviene reintentar. */
export function isServerWaking(error) {
  if (error?.code === 'ERR_CANCELED') return false
  const status = error?.response?.status
  return !error?.response || status === 502 || status === 503 || status === 504
}

const MAX_GET_RETRIES = 3
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

api.interceptors.response.use(
  response => response,
  async error => {
    // Las lecturas (GET) se reintentan solas si el servidor se está despertando.
    const config = error.config
    if (config && (config.method || 'get') === 'get' && isServerWaking(error) && !config.signal?.aborted) {
      config.__retries = (config.__retries || 0) + 1
      if (config.__retries <= MAX_GET_RETRIES) {
        await sleep(4000)
        return api(config)
      }
    }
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
