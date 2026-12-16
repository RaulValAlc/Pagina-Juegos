import { useEffect, useRef, useState } from 'react'
import { catalogApi } from '../api/endpoints'
import { getErrorMessage } from '../lib/errors'
import useDebounce from './useDebounce'

const MIN_LENGTH = 2
// Caché en memoria durante la sesión: repetir una búsqueda no vuelve a llamar a la API.
const cache = new Map()

export function normalizeQuery(q) {
  return q.trim().replace(/\s+/g, ' ').toLowerCase()
}

/**
 * Búsqueda con debounce, cancelación de peticiones obsoletas (AbortController) y caché.
 */
export default function useCatalogSearch(query, { delay = 350, enabled = true } = {}) {
  const debounced = useDebounce(query, delay)
  const [state, setState] = useState({ results: [], loading: false, error: null, unavailable: false })
  const controllerRef = useRef(null)

  useEffect(() => {
    const q = normalizeQuery(debounced)
    if (!enabled || q.length < MIN_LENGTH) {
      controllerRef.current?.abort()
      setState(s => ({ ...s, results: [], loading: false, error: null }))
      return
    }
    if (cache.has(q)) {
      setState({ results: cache.get(q), loading: false, error: null, unavailable: false })
      return
    }
    controllerRef.current?.abort()
    const controller = new AbortController()
    controllerRef.current = controller
    setState(s => ({ ...s, loading: true, error: null }))
    catalogApi.search(q, controller.signal)
      .then(results => {
        cache.set(q, results)
        if (cache.size > 100) cache.delete(cache.keys().next().value)
        setState({ results, loading: false, error: null, unavailable: false })
      })
      .catch(err => {
        if (err.code === 'ERR_CANCELED') return
        setState({
          results: [],
          loading: false,
          error: getErrorMessage(err, 'No se ha podido buscar'),
          unavailable: err.response?.status === 503
        })
      })
    return () => controller.abort()
  }, [debounced, enabled])

  const pending = normalizeQuery(query) !== normalizeQuery(debounced) && normalizeQuery(query).length >= MIN_LENGTH
  return { ...state, loading: state.loading || pending, minLength: MIN_LENGTH }
}

/** Marca un resultado en la caché como añadido (evita mostrarlo como disponible tras añadirlo). */
export function markCached(rawgId, field) {
  for (const [key, list] of cache) {
    cache.set(key, list.map(r => (r.rawgId === rawgId ? { ...r, [field]: true } : r)))
  }
}
