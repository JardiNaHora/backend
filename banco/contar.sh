#!/bin/sh
# Uma linha por tabela, com o número de registros e um resumo do conteúdo. Serve para comparar antes e depois.
# As colunas que uma migração acrescenta não entram no resumo: IGNORAR="version removed_at" (padrão).
set -eu
ignorar="${IGNORAR:-version removed_at}"
menos=$(printf " - '%s'" $ignorar)
psql -Atc "select tablename from pg_tables where schemaname = 'public' and tablename <> 'flyway_schema_history' order by 1" |
while read -r tabela; do
  psql -AtF ' ' -c "select '$tabela', count(*), md5(coalesce(string_agg(linha, '' order by linha), '')) from (select (to_jsonb(t)$menos)::text as linha from \"$tabela\" t) l"
done
