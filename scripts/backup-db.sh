#!/usr/bin/env sh
# Copia de seguridad de PostgreSQL (formato custom comprimido) con rotación.
# Uso: ./scripts/backup-db.sh [directorio] [días_a_conservar]
# Programarlo con cron, p. ej.:
#   0 3 * * * cd /opt/listajuegos && ./scripts/backup-db.sh >> backups/backup.log 2>&1
set -eu
DIR="${1:-./backups}"
KEEP_DAYS="${2:-14}"
mkdir -p "$DIR"
STAMP="$(date +%Y%m%d-%H%M%S)"
FILE="$DIR/lista_juegos-$STAMP.dump"
docker compose exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "$FILE"
echo "Copia creada: $FILE ($(du -h "$FILE" | cut -f1))"
# Rotación: elimina únicamente copias de este script más antiguas que KEEP_DAYS.
find "$DIR" -maxdepth 1 -name 'lista_juegos-*.dump' -type f -mtime +"$KEEP_DAYS" -print -exec rm -f {} \;
