-- Carga explícita da entrega final. Não é migração de esquema.
-- Executar após Flyway V18. Repetição preserva vendas, preços, estoque e crédito usado.
BEGIN;
SELECT pg_advisory_xact_lock(20261202);
DO $$
DECLARE
  cliente_demo bigint;
  cliente_cupom bigint := coalesce(nullif(current_setting('aura.entrega_cliente', true), ''), '0')::bigint;
  produto_id bigint;
  pedido_id bigint;
  cupom_id bigint;
  linha record;
BEGIN
  SELECT id INTO STRICT cliente_demo FROM cliente WHERE codigo='CLI-000001';
  IF cliente_cupom <> 0 AND NOT EXISTS (SELECT 1 FROM cliente WHERE id=cliente_cupom AND ativo) THEN
    RAISE EXCEPTION 'Cliente % inexistente ou inativo; cadastre pela interface primeiro.', cliente_cupom;
  END IF;
  FOR linha IN SELECT * FROM (VALUES
    ('Entrega A - Creme hidratante', 'FACE', 50.00),
    ('Entrega B - Serum facial', 'SKINCARE', 60.00),
    ('Entrega C - Protetor solar', 'FACE', 70.00),
    ('Entrega D - Batom', 'LABIOS', 30.00),
    ('Entrega E - Gel de limpeza', 'LIMPEZA_FACIAL', 40.00)
  ) AS dados(nome, categoria, preco) LOOP
    SELECT id INTO produto_id FROM produto WHERE nome=linha.nome AND marca='Aura Entrega';
    IF produto_id IS NULL THEN
      INSERT INTO produto(nome,marca,descricao,imagem_url,preco,estoque,ativo,visivel,grupo_precificacao_codigo,valor_custo,criado_em,atualizado_em)
      VALUES(linha.nome,'Aura Entrega','Produto fictício preparado para a entrega final.','https://images.unsplash.com/photo-1608248543803-ba4f8c70ae0b',linha.preco,40,true,true,'PADRAO',10,current_timestamp,current_timestamp)
      RETURNING id INTO produto_id;
      INSERT INTO produto_categoria(produto_id,categoria_codigo) VALUES(produto_id,linha.categoria);
      INSERT INTO auditoria_produto(produto_id,ocorrida_em,ator,operacao,alteracoes,entidade_id,dados_novos)
      VALUES(produto_id,current_timestamp,'ADMIN_DEMO','CARGA_ENTREGA','Produto fictício da entrega',produto_id,jsonb_build_object('preco',linha.preco,'estoque',40));
    END IF;
  END LOOP;
  -- Dez pedidos fictícios, duas categorias nos cinco meses do intervalo pedido.
  FOR linha IN SELECT * FROM (VALUES
    ('2025-11-10 10:00:00-03'::timestamptz,'Entrega A - Creme hidratante',2),
    ('2025-11-20 10:00:00-03'::timestamptz,'Entrega B - Serum facial',1),
    ('2025-12-10 10:00:00-03'::timestamptz,'Entrega A - Creme hidratante',3),
    ('2025-12-20 10:00:00-03'::timestamptz,'Entrega B - Serum facial',2),
    ('2026-01-10 10:00:00-03'::timestamptz,'Entrega A - Creme hidratante',1),
    ('2026-01-20 10:00:00-03'::timestamptz,'Entrega B - Serum facial',4),
    ('2026-02-10 10:00:00-03'::timestamptz,'Entrega A - Creme hidratante',4),
    ('2026-02-20 10:00:00-03'::timestamptz,'Entrega B - Serum facial',3),
    ('2026-03-10 10:00:00-03'::timestamptz,'Entrega A - Creme hidratante',2),
    ('2026-03-15 20:00:00-03'::timestamptz,'Entrega B - Serum facial',5)
  ) AS dados(instante,nome,quantidade) LOOP
    IF NOT EXISTS (SELECT 1 FROM pedido WHERE entrega_apelido='CARGA_ENTREGA_FINAL_2026' AND criado_em=linha.instante) THEN
      SELECT id INTO STRICT produto_id FROM produto WHERE nome=linha.nome AND marca='Aura Entrega';
      INSERT INTO pedido(cliente_id,status,subtotal,desconto,frete,total,entrega_apelido,
        entrega_tipo_residencia,entrega_tipo_logradouro,entrega_logradouro,entrega_numero,
        entrega_bairro,entrega_cep,entrega_cidade,entrega_estado,entrega_pais,criado_em,entregue_em,legado,pagamento_status)
      SELECT cliente_demo,'ENTREGUE',preco*linha.quantidade,0,0,preco*linha.quantidade,'CARGA_ENTREGA_FINAL_2026',
        'Casa','Rua','Demonstracao', '100','Centro','01310100','São Paulo','SP','Brasil',linha.instante,linha.instante,true,'APROVADO'
      FROM produto WHERE id=produto_id RETURNING id INTO pedido_id;
      INSERT INTO item_pedido(pedido_id,produto_id,produto_codigo,produto_nome,preco_unitario,quantidade,subtotal)
      SELECT pedido_id,id,codigo,nome,preco,linha.quantidade,preco*linha.quantidade FROM produto WHERE id=produto_id;
      INSERT INTO pagamento_parte(pedido_id,tipo,valor,descricao,resultado_validacao)
      SELECT pedido_id,'CARTAO',total,'Carga fictícia da entrega; sem cobrança real','APROVADO' FROM pedido WHERE id=pedido_id;
      INSERT INTO auditoria_cliente(cliente_id,ocorrida_em,ator,operacao,alteracoes,entidade,entidade_id,dados_novos)
      VALUES(cliente_demo,current_timestamp,'ADMIN_DEMO','CARGA_ENTREGA','Pedido histórico fictício; sem movimentar estoque atual','PEDIDO',pedido_id,jsonb_build_object('origem','CARGA_ENTREGA_FINAL_2026'));
    END IF;
  END LOOP;
  IF cliente_cupom <> 0 THEN
    SELECT id INTO cupom_id FROM cupom WHERE cliente_id=cliente_cupom AND origem='ENTREGA_FINAL_2026_CREDITO_INICIAL';
    IF cupom_id IS NULL THEN
      INSERT INTO cupom(tipo,cliente_id,valor,situacao,origem,criado_em)
      VALUES('TROCA',cliente_cupom,50,'ATIVO','ENTREGA_FINAL_2026_CREDITO_INICIAL',current_timestamp) RETURNING id INTO cupom_id;
      INSERT INTO auditoria_cliente(cliente_id,ocorrida_em,ator,operacao,alteracoes,entidade,entidade_id,dados_novos)
      VALUES(cliente_cupom,current_timestamp,'ADMIN_DEMO','CARGA_ENTREGA','Crédito fictício inicial de R$ 50 para demonstração','CUPOM',cupom_id,jsonb_build_object('valor',50,'origem','ENTREGA_FINAL_2026_CREDITO_INICIAL'));
    END IF;
  END IF;
END $$;
COMMIT;
SELECT codigo,nome,preco,estoque,ativo,visivel FROM produto WHERE marca='Aura Entrega' ORDER BY nome;
SELECT codigo,cliente_id,valor,situacao FROM cupom WHERE origem='ENTREGA_FINAL_2026_CREDITO_INICIAL' ORDER BY id;
SELECT count(*) AS pedidos_historicos FROM pedido WHERE entrega_apelido='CARGA_ENTREGA_FINAL_2026';
