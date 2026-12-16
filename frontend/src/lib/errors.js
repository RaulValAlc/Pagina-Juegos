/** Mensaje comprensible para el usuario a partir de un error de axios. */
export function getErrorMessage(error, fallback = 'Se ha producido un error. Inténtalo de nuevo.') {
  if (!error) return fallback
  if (error.code === 'ERR_CANCELED') return null
  if (!error.response) {
    if (error.code === 'ECONNABORTED') return 'El servidor tarda demasiado en responder. Inténtalo de nuevo.'
    return 'No se puede conectar con el servidor. Comprueba tu conexión.'
  }
  const { status, data } = error.response
  if (data?.message) return data.message
  if (status === 429) return 'Demasiadas peticiones. Espera un momento.'
  if (status >= 500) return 'El servidor ha tenido un problema. Inténtalo más tarde.'
  return fallback
}

/** Errores de validación por campo devueltos por la API ({ campo: mensaje }). */
export function getFieldErrors(error) {
  return error?.response?.data?.errors || {}
}
