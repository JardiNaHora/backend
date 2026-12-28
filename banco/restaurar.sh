#!/bin/sh
# Restaura uma cópia em um banco VAZIO. PGDATABASE diz qual. Nunca escreve por cima de dados.
#   createdb jardinahora_volta && PGDATABASE=jardinahora_volta sh banco/restaurar.sh jardinahora.copia
set -eu
copia="${1:?Diga o arquivo da cópia}"
tabelas=$(psql -Atc "select count(*) from pg_tables where schemaname = 'public'")
[ "$tabelas" = 0 ] || { echo "O banco já tem tabelas. Crie um banco vazio e aponte PGDATABASE para ele." >&2; exit 1; }
# As ferramentas mais novas escrevem "transaction_timeout", que um servidor anterior ao 17 recusa. A linha não é do banco.
umask 077; pasta=$(mktemp -d); trap 'rm -rf "$pasta"' EXIT
pg_restore --no-owner --no-privileges --file="$pasta/tudo.sql" "$copia"
sed '1,40{/^SET transaction_timeout = 0;$/d;}' "$pasta/tudo.sql" > "$pasta/pronto.sql"
psql -qX -v ON_ERROR_STOP=1 --single-transaction --dbname="${PGDATABASE:?}" --file="$pasta/pronto.sql" > /dev/null
echo "Cópia restaurada em $PGDATABASE"
