-- Desfaz a V2. Antes: pare a API, faça uma cópia (banco/copiar.sh) e publique a versão anterior da API.
-- Os veículos apagados voltam a aparecer: a versão anterior não sabe escondê-los.
begin;
alter table tb_travel drop column version;
alter table tb_vehicle drop column version, drop column removed_at;
delete from flyway_schema_history where version = '2';
commit;
