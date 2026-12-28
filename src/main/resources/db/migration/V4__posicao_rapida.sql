-- Sem índice, achar a posição lê o histórico inteiro, e demora mais a cada dia de uso.
-- O primeiro serve à posição atual (GET /position); o segundo, à última posição de cada veículo, mesmo parado há meses.
create index ix_embedded_system_time on tb_embedded_system (data_collection_time);
create index ix_embedded_system_vehicle_time on tb_embedded_system (vehicle_id, data_collection_time);
