-- Desfaz a V4. Antes: pare a API, faça uma cópia (banco/copiar.sh) e publique a versão anterior da API.
-- Nenhum dado muda: a posição só volta a demorar quando o histórico cresce.
begin;
drop index ix_embedded_system_vehicle_time;
drop index ix_embedded_system_time;
delete from flyway_schema_history where version = '4';
commit;
