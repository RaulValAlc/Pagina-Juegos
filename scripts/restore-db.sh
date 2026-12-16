#!/usr/bin/env sh
# Restaura una copia creada con backup-db.sh. ¡Sobrescribe los datos actuales de la base de datos!
# Uso: ./scripts/restore-db.sh backups/lista_juegos-YYYYMMDD-HHMMSS.dump
set -eu
FILE="${1:?Indica el archivo .dump a restaurar}"
printf "Esto reemplazará los datos actuales con %s. ¿Continuar? [s/N] " "$FILE"
read -r answer
[ "$answer" = "s" ] || { echo "Cancelado"; exit 1; }
docker compose stop backend
docker compose exec -T db sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists --no-owner' < "$FILE"
docker compose start backend
echo "Restauración completada"
