export function Skeleton({ width = '100%', height = 12, style, className = '' }) {
  return <div className={`skeleton ${className}`} style={{ width, height, ...style }} aria-hidden="true" />
}

export function CardGridSkeleton({ count = 12 }) {
  return (
    <div className="grid-games" aria-busy="true" aria-label="Cargando">
      {Array.from({ length: count }, (_, i) => (
        <div key={i} className="game-card">
          <div className="cover skeleton" style={{ borderRadius: 0 }} />
          <div className="game-card-body">
            <Skeleton width="80%" />
            <Skeleton width="50%" />
          </div>
        </div>
      ))}
    </div>
  )
}

export function RowsSkeleton({ count = 4, height = 96 }) {
  return (
    <div className="wish-list" aria-busy="true" aria-label="Cargando">
      {Array.from({ length: count }, (_, i) => (
        <Skeleton key={i} height={height} style={{ borderRadius: 12 }} />
      ))}
    </div>
  )
}
