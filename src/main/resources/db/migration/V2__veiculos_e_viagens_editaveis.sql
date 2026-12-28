-- removed_at: apagar um veículo só o esconde; o histórico dele fica e dá para desfazer.
-- version: detecta duas pessoas corrigindo o mesmo registro ao mesmo tempo.
alter table tb_vehicle
    add column removed_at timestamp(6) with time zone,
    add column version bigint not null default 0;
alter table tb_travel
    add column version bigint not null default 0;
