-- removed_at: apagar uma viagem só a esconde, como já acontece com os veículos. Assim o "Desfazer" devolve o registro inteiro.
alter table tb_travel
    add column removed_at timestamp(6) with time zone;
