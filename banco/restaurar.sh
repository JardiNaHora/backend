#!/bin/sh
# Restaura uma cópia em um banco VAZIO. PGDATABASE diz qual. Nunca escreve por cima de dados.
#   createdb jardinahora_volta && PGDATABASE=jardinahora_volta sh banco/restaurar.sh jardinahora.copia
set -eu
copia="${1:?Diga o arquivo da cópia}"
tabelas=$(psql -Atc "select count(*) from pg_tables where schemaname = 'public'")
[ "$tabelas" = 0 ] || { echo "O banco já tem tabelas. Crie um banco vazio e aponte PGDATABASE para ele." >&2; exit 1; }
pg_restore --no-owner --no-privileges --exit-on-error --single-transaction --dbname="${PGDATABASE:?}" "$copia"
echo "Cópia restaurada em $PGDATABASE"
