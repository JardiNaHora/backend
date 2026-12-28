#!/bin/sh
# Uma linha por tabela, com o número de registros e um resumo do conteúdo. Serve para comparar antes e depois.
# Compare só resultados desta mesma versão do arquivo: o resumo mudou de forma em dezembro de 2026.
# As colunas que uma migração acrescenta não entram no resumo: IGNORAR="version removed_at" (padrão).
set -eu
ignorar="${IGNORAR:-version removed_at}"
menos=$(printf " - '%s'" $ignorar)
# Fora do laço: se o banco não responde, para com erro em vez de não listar nada.
tabelas=$(psql -Atc "select tablename from pg_tables where schemaname = 'public' and tablename <> 'flyway_schema_history' order by 1")
[ -n "$tabelas" ] || { echo "O banco não tem tabelas para contar." >&2; exit 1; }
# Soma o resumo de cada registro, sem juntar a tabela na memória. A ordem não importa, e registro repetido conta.
while read -r tabela; do
  psql -AtF ' ' -v ON_ERROR_STOP=1 -c "select '$tabela', count(*), coalesce(sum(('x' || left(h, 16))::bit(64)::bigint), 0), coalesce(sum(('x' || right(h, 16))::bit(64)::bigint), 0) from (select md5((to_jsonb(t)$menos)::text) as h from \"$tabela\" t) l"
done <<FIM
$tabelas
FIM
