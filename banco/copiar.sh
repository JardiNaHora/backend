#!/bin/sh
# Copia o banco inteiro para um arquivo. Use as variáveis do PostgreSQL: PGHOST, PGPORT, PGUSER, PGPASSWORD, PGDATABASE.
#   sh banco/copiar.sh jardinahora.copia
# A cópia tem dados pessoais: guarde em lugar protegido e nunca no Git.
set -eu
destino="${1:?Diga o arquivo de destino}"
[ ! -e "$destino" ] || { echo "$destino já existe." >&2; exit 1; }
umask 077
pg_dump --format=custom --no-owner --no-privileges --file="$destino"
pg_restore --list "$destino" > /dev/null
echo "Cópia pronta: $destino"
