-- Desfaz a V3. Antes: pare a API, faça uma cópia (banco/copiar.sh) e publique a versão anterior da API.
-- As viagens apagadas voltam a aparecer e a contar no relatório: a versão anterior não sabe escondê-las. Para vê-las antes:
--   select * from tb_travel where removed_at is not null;
begin;
alter table tb_travel drop column removed_at;
delete from flyway_schema_history where version = '3';
commit;
