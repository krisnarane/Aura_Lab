# Kanban do projeto

## Concluído

- Dashboard: cores fixas, estados do DRS, meses completos e exportação CSV (REV-01/02/03/04)
- Maior custo histórico e autorização demonstrativa de margem (REV-07/09)

- Integrar o dashboard administrativo às vendas reais
- Comparar vendas mensais por categoria no gráfico
- Completar o cadastro e os filtros de produtos
- Registrar entradas de estoque
- Calcular preços por grupo de precificação
- Inativar automaticamente produtos sem estoque e sem vendas
- Integrar a consultora Aura ao PostgreSQL e ao Gemini
- Salvar preferências e avaliações da consultora
- Preparar dados e versões para o ajuste da IA

## A fazer

- Documentar a equivalência dos campos de produtos de beleza com o DRS, sem cadastrar campos editoriais exclusivos de livros
- RN0050 parcial por decisão do usuário: fornecedor na entrada adiado
- Atender ao limite de um segundo nas consultas
- Validar o fluxo completo da consultora pela tela
- Consolidar a evidência do ajuste aura-v2 já registrado e avaliar a qualidade das recomendações pela tela
- Revisar a decisão sobre status final da troca e contabilização no dashboard, sem alterar o fluxo antes da escolha do usuário (REV-08 e REV-02)
- Confirmar as regras ambíguas do DRS com o professor
- Executar a aceitação final dos fluxos com o grupo

## Revisão do DRS em 22/11/2026

Fonte: `docs/DRS_LES_2_2026.docx`, versão 0.7. Revisão estática do DRS, código Java/JavaScript, migrações, testes e documentação. Nenhuma implementação ou migração foi alterada e nenhuma suíte foi executada nesta revisão. Os itens abaixo são candidatos para decisão individual; inclusão nesta lista não significa autorização para implementar. As alterações preexistentes no código e nos documentos de IA foram preservadas.

### Escopo confirmado

- Produtos de beleza substituem livros. ISBN, autor, editora e número de páginas não são funcionalidades pendentes. Documentar equivalências como título/nome e sinopse/descrição, e decidir separadamente campos genéricos como dimensões e código de barras, sem presumir que devam ser adicionados.
- Não haverá autenticação neste projeto. Atores demonstrativos e auditoria permanecem; não criar login, sessão autenticada ou UsuarioAcesso. Cadastro/alteração de senha continuam sendo requisitos independentes já implementados.
- Não adicionar reativação de cliente, exclusão física, cancelamento, recusa de troca ou reembolso por inferência.

### Dashboard e análise

| ID | Constatação e requisito | Proposta para decisão | Critério de aceite sugerido |
| --- | --- | --- | --- |
| REV-01 | RNF0043/RNF0045: já existem oito cores e legenda, mas `admin-analise-vendas.js`, função `desenhar`, escolhe a cor pela posição da série. Ao remover uma categoria, outra pode mudar de cor. | Melhoria solicitada: mapear código da categoria para cor fixa e revisar contraste/legibilidade. | A mesma categoria conserva a cor ao consultar sozinha ou junto das demais; legenda e linha coincidem. Conferir visualmente com todas as categorias e valores altos. |
| REV-02 | RN0071/RN0074 incluem APROVADA, EM_TRANSPORTE e ENTREGUE. `AnaliseVendasService.consultar` filtra `entregue_em is not null`: exclui aprovados/em transporte ainda não entregues e mantém trocas integrais. Os testes reproduzem essa decisão divergente. | Escolher entre aderir aos estados do DRS ou manter explicitamente a regra histórica atual como exceção. Prioridade alta de decisão, sem mudança automática. | Matriz de estados com valores esperados; API, Selenium, documentação e teste RN0074 concordam com a escolha. |
| REV-03 | RF0058: a tela e a API de análise não oferecem exportação em planilha. | Implementar exportação do resultado filtrado, com período, categoria e valor. | Arquivo abre em planilha e os valores coincidem com gráfico/tabela, inclusive meses zerados. Definir CSV ou XLSX antes da implementação. |
| REV-04 | RN0072 exige intervalo de 1 a 24 meses. Backend e frontend contam meses tocados: início=fim é aceito como um mês. | Confirmar se o mínimo significa duração de um mês ou qualquer fração de mês. É interpretação, não falha inequívoca. | Mesma regra nos dois lados, com exemplos de um dia, virada de mês e limites de 24 meses. |
| REV-05 | O gráfico consulta categorias atuais em `produto_categoria`; recategorizar um produto redistribui vendas antigas. Rateia `pedido.total`, incluindo frete e desconto, entre itens e categorias. O DRS não define esses detalhes. | Decidir categoria histórica versus atual, inclusão de frete e divisão de produtos multicategoria. | Exemplo numérico aprovado; se escolhido histórico, guardar categoria na venda e definir tratamento de dados antigos sem inventá-los. |

Evidências: `frontend/js/admin-analise-vendas.js:6,39–57`; `backend/src/main/java/br/com/auralab/vendas/service/AnaliseVendasService.java:43–55,87–94` e método `acumular`; `backend/src/test/java/br/com/auralab/vendas/AnaliseVendasApiTest.java`, testes RN0074/RN0072. A existência de teste para uma interpretação não prova aderência ao texto original.

### Produtos e estoque

| ID | Constatação e requisito | Proposta para decisão | Critério de aceite sugerido |
| --- | --- | --- | --- |
| REV-06 | RN0050 exige fornecedor. `EntradaEstoqueInput` e o registro de entrada têm quantidade, custo e data, sem fornecedor. | Acrescentar fornecedor obrigatório às novas entradas, com domínio e migração nova. | Entrada sem fornecedor é recusada; fornecedor aparece no histórico; dados anteriores recebem tratamento explícito. |
| REV-07 | RN0051 exige maior custo para itens com custos diferentes. `Produto.registrarEntrada` substitui `valorCusto` pelo custo recém-recebido e recalcula o preço com ele. | Aplicar maior custo conforme regra acordada para histórico/lotes. Prioridade alta. | Entradas de R$ 100 e depois R$ 80, com margem de 20%, mantêm preço de R$ 120; testar também custo crescente. |
| REV-09 | RN0013/RN0014: a entrada calcula pelo grupo, mas cadastro/edição aceitam preço informado sem validar margem nem autorização de gerente. | Validar preço mínimo e definir uma autorização demonstrativa, sem autenticação, se a exceção abaixo da margem for mantida. | Preço inferior ao limite é bloqueado ou exige autorização explícita auditada. Definir comportamento de produto ainda sem custo e de mudança de grupo. |
| REV-10 | Estoque pode ser alterado diretamente em `ProdutoService.editar`, sem uma entrada com custo, data e fornecedor. Há auditoria, mas não histórico de entrada correspondente. | Decidir se o campo será somente leitura ou se haverá ajuste de inventário próprio com motivo. É melhoria de consistência, não requisito novo atribuído ao DRS. | Reposição comum passa pela entrada; eventual ajuste fica identificável e respeita reservas. |

Evidências: `backend/src/main/java/br/com/auralab/produtos/api/dto/EntradaEstoqueInput.java`; `produtos/domain/Produto.java`, métodos `editar` e `registrarEntrada`; `produtos/service/EntradaEstoqueService.java`, método `registrar`; `produtos/service/ProdutoService.java`, métodos `cadastrar` e `editar` (caminhos relativos ao pacote `backend/src/main/java/br/com/auralab/`).

### Trocas e checkout

| ID | Constatação e requisito | Proposta para decisão | Critério de aceite sugerido |
| --- | --- | --- | --- |
| REV-08 | RN0042 manda encerrar o pedido de troca ou compra em TROCADO. Hoje troca parcial deixa a compra ENTREGUE; integral muda a compra para EM_TROCA → TROCA_AUTORIZADA → TROCADO. | Recomendo manter esse comportamento. Registrar a dúvida do usuário para decisão, sem tratar ENTREGUE ao final da troca integral como correção exigida pelo DRS. | Distinguir situação da compra e da solicitação de troca na apresentação; se houver exceção aprovada, atualizar regras e testes de quantidades já trocadas. |
| REV-11 | RF0044 pede que o administrador informe se os itens voltam ao estoque. `TrocaService.receber` sempre executa `reentrar` e grava `receber(..., true, ...)`; o endpoint não recebe essa escolha. RF0054 exige a funcionalidade de reentrada. | Recuperar a decisão explícita de retornar ou não ao estoque. Prioridade alta. | Ambos os caminhos encerram a troca e geram um único cupom; só o caminho positivo aumenta estoque, uma única vez. |
| REV-12 | RF0042 leva a TROCA_AUTORIZADA, mas RF0044/RN0042 mencionam recebimento em EM_TROCA. O código exige autorização anterior. | Manter sequência autorização → recebimento e registrar a interpretação com o professor. Não liberar recebimento sem autorização por simples leitura isolada. | Documento e testes concordam sobre o estado aceito. |
| REV-13 | RF0038 determina EM_PROCESSAMENTO após finalizar; RN0037/RN0038 preveem validação e APROVADA/REPROVADA. O projeto registra processamento e valida imediatamente na mesma finalização. | Confirmar se basta o histórico ou se o professor espera uma etapa visível. Não criar processamento assíncrono sem necessidade. | Demonstrar histórico e retorno; se exigida etapa separada, testar também vencimento, recursos reservados e repetição. |
| REV-14 | RF0045 não define cálculo do cupom. O código usa mercadoria líquida de desconto, sem frete, com limite por unidade. | Manter como decisão explícita ou alterar após validação do critério. | Exemplos com desconto, troca parcial e múltiplas unidades fecham os centavos e não duplicam crédito. |

A verificação “já esteve entregue” citada na conversa pertence ao dashboard (`entregue_em`), não à elegibilidade da solicitação de troca: `TrocaService.solicitar` exige o status **atual** ENTREGUE e limita quantidades comprometidas. Remover essa elegibilidade contrariaria RN0043. Trocar TROCADO por ENTREGUE não resolveria a exclusão de APROVADA/EM_TRANSPORTE no gráfico. Uma nova compra paga com cupom tem seu próprio ciclo de entrega.

Evidências: `backend/src/main/java/br/com/auralab/vendas/service/TrocaService.java:72,120,192–223`; `vendas/api/CicloVendaController.java`, método `receber`; `vendas/service/VendaService.java` e fluxo de finalização; `backend/src/test/java/br/com/auralab/vendas/CicloVendaApiTest.java`, cenários de troca parcial/integral, limites e cupom.

### Qualidade e documentação

| ID | Constatação | Próximo passo proposto |
| --- | --- | --- |
| REV-15 | RNF0011 exige 1.000 ms; `AnaliseVendasPerformanceTest` aceita 2.000 ms por decisão anterior. Documentação registra falhas históricas em outras consultas. | Medir novamente quando for trabalhar desempenho; otimizar ou registrar exceção. Não apresentar 2 s como aderência literal a 1 s. |
| REV-16 | O relatório disponível de `AnaliseVendasIT` registra 1 teste e 1 erro ao encerrar ChromeDriver (`quit`, timeout). Isso não demonstra erro funcional do gráfico nem execução aprovada. | Corrigir/estabilizar encerramento e repetir teste dirigido; depois organizar evidência de aceitação dos módulos alterados. Não extrapolar o relatório para toda a aplicação. |
| REV-17 | IA já possui código, dataset cumulativo e registro documental do ajuste aura-v2 em 22/11; manifesto local tem 24 vendas e 5 feedbacks. O backlog antigo ainda pedia comprovar novo ajuste. | Consolidar evidência existente e avaliar os cenários pela tela; não refazer tuning sem necessidade. Não foi consultada a nuvem nesta revisão. |
| REV-18 | `ESTADO-ATUAL.md` menciona reentrada sempre obrigatória e também escolha do administrador; lista autenticação/campos editoriais/IA como pendências. `REQUISITOS-CLIENTES.md` ainda resume transações como demonstrativas. Skill diz que figuras 20/21 são propostas, mas README dos diagramas diz que são estados integrados. | Conciliar documentação de estado atual e rastreabilidade após as decisões; separar figuras gerais planejadas de modelos atuais. Atualizar referência de transações reais e IA implementada. |
| REV-19 | `IaService.avaliar` altera voto e motivo, mas snapshot de auditoria guarda apenas `util`. RNF0012 pede manter os dados alterados. | Incluir motivo anterior/posterior na auditoria apropriada, respeitando o tratamento de conteúdo do usuário. Testar mudança só do motivo. |
| REV-20 | DRS reutiliza RNF0044 para eixo monetário e IA. | Distinguir pelo grupo nos documentos/testes, sem renumerar silenciosamente a fonte normativa. |

### Cobertura observada e limites

Foram localizadas implementações e testes para CRUD de clientes, endereços/cartões, senha, situação de produtos, categorias, entradas, carrinho/reserva, checkout com cartões/cupons, entrega, trocas e análise mensal. Endereços protegem a última finalidade de cobrança/entrega; cartões preservam preferencial e descartam PAN/CVV; senha usa BCrypt. Frete por UF/quantidade e fórmula de ranking são decisões de projeto para requisitos que não fixam fórmula. Inativação automática implementa a interpretação de estoque zero, nunca vendido e preço abaixo do parâmetro; a redação de RF0013 merece confirmação se questionada na avaliação.

Não classificar toda a loja como protótipo local: `frontend/js/app.js` encaminha produtos, perfil, vendas, pedidos, dashboard e consultora para módulos integrados. A presença de código antigo em `store.js` não prova que ele atende uma rota atual. Esta revisão não equivale a validação de todas as telas em execução nem a auditoria exaustiva de cada escrita.

Ordem sugerida, sujeita à seleção do usuário: REV-01; decisões REV-02/08/11; estoque e preço REV-06/07/09; exportação REV-03; documentação REV-18/20; demais itens conforme necessidade. REV-10 e REV-05 são decisões de consistência que podem ser adiadas. Nenhum item exige introduzir autenticação ou transformar cosméticos em livros.

## Implementação aprovada — 01/12/2026

REV-01, REV-02, REV-03, REV-04, REV-07 e REV-09 implementados nesta revisão; os registros
anteriores descrevem a análise original, não o comportamento vigente. Meses completos e CSV
foram escolhidos pelo usuário. Maior custo histórico com preservação de preços existentes;
confirmação simples de margem sem autenticação. Conferir resultados em OPERACAO-E-TESTES.md.
Fornecedores, categorias históricas, troca e auditoria da IA ficam fora deste incremento.

## RF0044 — 01/12/2026

REV-11 implementado: recebimento com escolha Sim/Não de retorno ao estoque, cupom em ambos
os casos e decisão auditada. Repetição idempotente e conflito para escolha oposta após receber.
RN0050 continua parcial, sem implementação de fornecedor, conforme instrução do usuário.
