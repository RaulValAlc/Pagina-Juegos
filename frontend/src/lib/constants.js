export const STATUSES = ['PLAYING', 'PLAYED', 'PENDING', 'PURCHASED', 'ABANDONED', 'WISHED']

export const STATUS_LABELS = {
  PLAYING: 'Jugando',
  PLAYED: 'Jugado',
  PENDING: 'Pendiente',
  PURCHASED: 'Comprado',
  ABANDONED: 'Abandonado',
  WISHED: 'Deseado'
}

export const REVIEWABLE = new Set(['PLAYING', 'PLAYED', 'ABANDONED'])

/** Indicadores de oferta: color + texto (nunca solo color, por accesibilidad). */
export const DEAL_STATUS = {
  NEW_LOW: { label: 'Nuevo mínimo', tone: 'blue', description: 'Precio más bajo registrado hasta ahora (últimas 48 h)' },
  AT_LOW: { label: 'En mínimo', tone: 'green', description: 'Igual al precio más bajo registrado' },
  NEAR_LOW: { label: 'Cerca del mínimo', tone: 'orange', description: 'Hasta un 10 % por encima del mínimo registrado' },
  ABOVE_LOW: { label: 'Por encima', tone: 'red', description: 'Más de un 10 % por encima del mínimo registrado' },
  NO_HISTORY: { label: 'Sin historial', tone: 'neutral', description: 'Aún no hay suficientes datos para comparar' },
  NO_PRICE: { label: 'Sin precio', tone: 'neutral', description: 'No hay ofertas disponibles en las tiendas integradas' },
  UNSUPPORTED_PLATFORM: { label: 'No comparable', tone: 'neutral', description: 'Las tiendas integradas venden juegos de PC' }
}

export const LIBRARY_SORTS = [
  { value: 'recent', label: 'Añadidos recientemente' },
  { value: 'updated', label: 'Actualizados recientemente' },
  { value: 'name', label: 'Nombre (A-Z)' },
  { value: 'rating', label: 'Tu puntuación' },
  { value: 'globalRating', label: 'Valoración global' },
  { value: 'release', label: 'Fecha de lanzamiento' },
  { value: 'hours', label: 'Horas jugadas' }
]

export const WISHLIST_SORTS = [
  { value: 'added', label: 'Añadidos recientemente' },
  { value: 'proximity', label: 'Cercanía al mínimo' },
  { value: 'price', label: 'Precio (menor a mayor)' },
  { value: 'discount', label: 'Mayor descuento' },
  { value: 'name', label: 'Nombre (A-Z)' }
]

export const COMMON_PLATFORMS = ['PC', 'PlayStation 5', 'PlayStation 4', 'Xbox Series S/X', 'Xbox One', 'Nintendo Switch', 'macOS', 'Linux', 'iOS', 'Android']
