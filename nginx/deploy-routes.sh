#!/bin/sh
# Publica nginx/<archivo> en el proxy compartido (prod: pro-1.conf, test: pro-1-test.conf) sin poder tumbar a pro-2 ni pro-3:
# si `nginx -t` falla, se restaura el archivo anterior y NO se recarga.
set -eu

ARCHIVO="${1:-pro-1.conf}"
SRC="$(dirname "$0")/$ARCHIVO"
DEST_DIR=/srv/proxy/conf.d/routes
DEST="$DEST_DIR/$ARCHIVO"
BACKUP="$(mktemp)"

if [ -f "$DEST" ]; then cp "$DEST" "$BACKUP"; HAD_OLD=1; else HAD_OLD=0; fi

cp "$SRC" "$DEST"
if docker exec nginx nginx -t; then
  docker exec nginx nginx -s reload
  echo "Rutas publicadas: $ARCHIVO"
else
  echo "Config de nginx inválida: se restaura la anterior" >&2
  if [ "$HAD_OLD" = 1 ]; then cp "$BACKUP" "$DEST"; else rm -f "$DEST"; fi
  rm -f "$BACKUP"
  exit 1
fi
rm -f "$BACKUP"
