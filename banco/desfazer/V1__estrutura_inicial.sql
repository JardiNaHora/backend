-- Desfaz a V1. Ela não mudou dados: basta esquecer que passou. As tabelas ficam.
-- Desfaça a V2 primeiro.
begin;
drop table flyway_schema_history;
commit;
