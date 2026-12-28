#!/bin/sh
# Testa as migrações, o desfazer, a cópia e a restauração em bancos temporários, com dados inventados.
# Use só em um PostgreSQL de teste. Precisa de PGHOST, PGUSER e PGPASSWORD de quem pode criar bancos.
set -eu
cd "$(dirname "$0")"
export PGOPTIONS="-c client_min_messages=warning"
migracoes=../src/main/resources/db/migration
a="teste_migracao_$$"; b="${a}_volta"; pasta=$(mktemp -d)
trap 'dropdb --if-exists "$a"; dropdb --if-exists "$b"; rm -rf "$pasta"' EXIT
rodar() { psql -qv ON_ERROR_STOP=1 "$@" > /dev/null; }
igual() { cmp "$pasta/$1" "$pasta/$2" || { echo "FALHOU: $3" >&2; diff "$pasta/$1" "$pasta/$2" >&2 || true; exit 1; }; echo "ok: $3"; }

createdb "$a"; export PGDATABASE="$a"
rodar -1 -f $migracoes/V1__estrutura_inicial.sql
rodar -1 <<'SQL'
insert into tb_user_roles (role_name) values ('ADMIN');
insert into tb_user (user_id, username) values (gen_random_uuid(), 'ana@exemplo.test');
insert into user_role select user_id, role_id from tb_user, tb_user_roles;
insert into tb_vehicle (id, name, plate, passengers) values (gen_random_uuid(), 'Jardineira 1', 'AAA0A00', 35);
insert into tb_embedded_system (id, data_collection_time, gps_position, vehicle_id) select gen_random_uuid(), now(), '-3.87,-38.61', id from tb_vehicle;
insert into tb_travel (id, driver, date, number_of_trips) select gen_random_uuid(), 'Rita Exemplo', now() - n * interval '1 day', n from generate_series(1, 20) n;
insert into tb_special_occurrence (id, type, reason) values (gen_random_uuid(), 'REMOVE', 'Feriado');
create table flyway_schema_history (version varchar(50));
insert into flyway_schema_history values ('1'), ('2'), ('3'), ('4');
SQL
sh contar.sh > "$pasta/antes"; pg_dump --schema-only | grep -v restrict > "$pasta/estrutura-antes"
rodar -1 -f $migracoes/V1__estrutura_inicial.sql 2> /dev/null
sh contar.sh > "$pasta/repetida"; igual antes repetida "V1 em banco que já existe não muda dados"
for v in $migracoes/V*.sql; do case $v in */V1__*) ;; *) rodar -1 -f "$v" ;; esac; done
sh contar.sh > "$pasta/depois"; igual antes depois "as migrações não mudam dados"
# Com histórico grande, a posição atual e a última de um veículo parado não podem ler a tabela inteira. Nada disto fica no banco.
psql -qAtX -v ON_ERROR_STOP=1 > "$pasta/planos" <<'SQL'
begin;
insert into tb_vehicle (id, name) values ('00000000-0000-0000-0000-000000000001', 'Parado'), ('00000000-0000-0000-0000-000000000002', 'Na rua');
insert into tb_embedded_system (id, data_collection_time, vehicle_id)
select gen_random_uuid(), now() - n * interval '5 seconds', '00000000-0000-0000-0000-000000000002' from generate_series(1, 50000) n;
insert into tb_embedded_system (id, data_collection_time, vehicle_id) values (gen_random_uuid(), now() - interval '1 year', '00000000-0000-0000-0000-000000000001');
analyze tb_embedded_system;
explain select * from tb_embedded_system e join tb_vehicle v on v.id = e.vehicle_id
where v.removed_at is null and data_collection_time between now() - interval '30 seconds' and now() + interval '30 seconds' order by data_collection_time desc;
explain select * from tb_embedded_system where vehicle_id = '00000000-0000-0000-0000-000000000001' order by data_collection_time desc limit 1;
rollback;
SQL
for indice in ix_embedded_system_time ix_embedded_system_vehicle_time; do grep -q "$indice" "$pasta/planos" || { echo "FALHOU: a busca da posição não usa $indice" >&2; cat "$pasta/planos" >&2; exit 1; }; done
if grep -q "Seq Scan on tb_embedded_system" "$pasta/planos"; then echo "FALHOU: a posição lê o histórico inteiro" >&2; cat "$pasta/planos" >&2; exit 1; fi
echo "ok: a posição não lê o histórico inteiro"
sh copiar.sh "$pasta/copia" > /dev/null
createdb "$b"; PGDATABASE="$b" sh restaurar.sh "$pasta/copia" > /dev/null
PGDATABASE="$b" IGNORAR=nada sh contar.sh > "$pasta/restaurado"; IGNORAR=nada sh contar.sh > "$pasta/original"
igual original restaurado "a cópia restaurada é idêntica"
rodar <<'SQL'
create table teste_contar (id int, nome text);
insert into teste_contar values (1, 'Ana'), (2, 'Rita'), (2, 'Rita');
SQL
resumo() { sh contar.sh | grep '^teste_contar '; }
r1=$(resumo)
rodar -c "delete from teste_contar; insert into teste_contar values (2, 'Rita'), (1, 'Ana'), (2, 'Rita')"; r2=$(resumo)
rodar -c "delete from teste_contar; insert into teste_contar values (2, 'Rita'), (1, 'Ana'), (1, 'Ana')"; r3=$(resumo)
rodar -c "drop table teste_contar"
[ "$r1" = "$r2" ] && [ "$r1" != "$r3" ] || { echo "FALHOU: a contagem não percebe a mudança, ou depende da ordem" >&2; exit 1; }
echo "ok: a contagem percebe um registro mudado e não depende da ordem"
if PGDATABASE="${a}_nao_existe" sh contar.sh > /dev/null 2>&1; then echo "FALHOU: a contagem não avisa que o banco não respondeu" >&2; exit 1; fi
echo "ok: a contagem para com erro se o banco não responde"
if PGDATABASE="$b" sh restaurar.sh "$pasta/copia" > /dev/null 2>&1; then echo "FALHOU: restaurou por cima de dados" >&2; exit 1; fi
echo "ok: não restaura por cima de dados"
for v in 4 3 2; do rodar -f desfazer/V${v}__*.sql; done
sh contar.sh > "$pasta/desfeito"; igual antes desfeito "desfazer a V4, a V3 e a V2 mantém os dados"
pg_dump --schema-only | grep -v restrict > "$pasta/estrutura-depois"; igual estrutura-antes estrutura-depois "desfazer a V4, a V3 e a V2 devolve a estrutura"
