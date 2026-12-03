-- RN0074: somente os estados atuais definidos pelo DRS.
drop index if exists pedido_analise_entrega_criado;
create index pedido_analise_status_drs_criado on pedido(criado_em, id)
  where status in ('APROVADA', 'EM_TRANSPORTE', 'ENTREGUE');

-- RN0051/RNF0012: reconcilia custo sem alterar preços nem históricos de entrada/venda.
with custos as (
  select p.id, p.valor_custo anterior,
         greatest(p.valor_custo, max(e.valor_custo)) novo
    from produto p left join entrada_estoque e on e.produto_id = p.id
   group by p.id
), corrigidos as (
  update produto p set valor_custo = c.novo, atualizado_em = current_timestamp
    from custos c where p.id = c.id and c.novo is distinct from c.anterior
  returning p.id, p.preco, c.anterior, c.novo
)
insert into auditoria_produto
  (produto_id, ocorrida_em, ator, operacao, alteracoes, entidade, entidade_id, dados_anteriores, dados_novos)
select id, current_timestamp, 'SISTEMA', 'RECONCILIAR_MAIOR_CUSTO',
       'RN0051: maior custo histórico; preço preservado', 'PRODUTO', id,
       jsonb_build_object('valorCusto', anterior, 'preco', preco),
       jsonb_build_object('valorCusto', novo, 'preco', preco)
from corrigidos;
