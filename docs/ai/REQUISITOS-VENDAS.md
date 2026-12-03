# Gestão de vendas conforme o DRS

Fonte normativa: `docs/DRS_LES_2_2026.docx`. Atualização: 01/11/2026. Os textos do DRS são requisitos; as interpretações abaixo são decisões de implementação aprovadas pelo usuário. Comunicação e validação pelo professor permanecem pendentes.

## Estados e responsabilidades

Finalizar registra EM_PROCESSAMENTO e valida todas as formas na mesma operação, retornando APROVADA ou REPROVADA. Administrador despacha APROVADA para EM_TRANSPORTE e confirma ENTREGUE. Cliente solicita troca de item/quantidade ou integral; solicitação nasce EM_TROCA, autorização gera TROCA_AUTORIZADA e recebimento gera TROCADO com cupom. Compra parcial permanece ENTREGUE; integral acompanha a troca.

## Decisões de projeto e ambiguidades

1. Operadora simulada determinística, sem cobrança real, login ou autenticação. ADMIN_DEMO e CLIENTE_DEMO são atores técnicos definidos pelo servidor.
2. RN0044 é interpretada como bloqueio das unidades escolhidas, preservando disponibilidade das restantes. Prazo padrão parametrizado PT20M contado da última inclusão bem-sucedida; alterar/remover não renova. Aviso cinco minutos antes. Job periódico e operações críticas conferem vencimento com Clock injetável.
3. Reserva transferida ao pedido mantém prazo original e é revalidada no checkout. Se expirar durante a validação, o pedido fica REPROVADA por RESERVA_EXPIRADA e libera estoque/créditos. O DRS não explicita esse estado na expiração do pedido.
4. Recebimento exige TROCA_AUTORIZADA. A redação de RF0044/RN0042 menciona EM TROCA no recebimento; a sequência autorização → recebimento é interpretação adotada e necessita confirmação.
5. RF0045 não define valor do crédito: adota-se valor líquido histórico da mercadoria, rateando desconto promocional e resíduos por item/unidade, sem frete. Cupons de troca são pagamento, não novo desconto. Recebimentos acumulados não excedem esse valor.
6. Frete permanece na PoliticaFrete atual. Valores regionais e fórmula de ranking não são regras monetárias definidas pelo DRS.
7. RNF0044 aparece duplicado no DRS; inconsistente e fora do escopo deste incremento. Fonte UC/DVP anterior inclui cancelamento, recusa e despacho de troca pelo cliente e processamento separado; a revisão remove essas operações do UC05 integrado.

Nenhuma comunicação ao professor foi enviada por esta implementação. O grupo deve apresentar os itens 2–6 e registrar a resposta antes de declarar aderência sem ressalvas.

## Análise de vendas por categoria (RF0055/RNF0043)

`GET /api/v1/admin/analise-vendas` recebe `inicio`, `fim` e uma ou mais categorias.
O gráfico mensal considera o total do pedido rateado entre itens e categorias atuais, pela
 data de criação da compra no fuso de São Paulo. RN0074 conta exclusivamente o status atual
 APROVADA, EM_TRANSPORTE ou ENTREGUE; EM_TROCA, TROCA_AUTORIZADA, TROCADO,
 EM_PROCESSAMENTO e REPROVADA ficam fora. O marcador entregue_em permanece como histórico,
 mas não participa da seleção do gráfico. A V18 cria o índice correspondente.

RN0072/RF0056: a tela seleciona datas inicial e final exatas, abrangendo de 1 a 24 meses civis.
A API mantém inicio/fim em ISO date, inclusivos no fuso de São Paulo. O padrão começa
no primeiro dia de 11 meses atrás e termina hoje. Meses sem vendas continuam zerados (RN0073).

RF0058: Exportar CSV usa o snapshot exibido, sem nova consulta. UTF-8 com BOM, separador
ponto e vírgula, decimal brasileiro, uma linha por mês/categoria, incluindo zeros. Colunas:
início, fim, mês/ano, código da categoria, categoria e valor de venda. Exportação fica
indisponível durante carregamento, erro e filtros alterados ainda não consultados.

RNF0043/RNF0045: cada categoria tem cor fixa compartilhada por linha, pontos e legenda.
O estilo específico impede que a regra global de polyline sobrescreva a cor. Acesso continua
no perfil demonstrativo ADMIN_DEMO; não implementa autenticação.

## Persistência e legado

V1–V8 permanecem intactas. V9 identifica pedidos preexistentes como LEGADO e somente leitura. Não infere pagamento, recompõe cupom utilizado nem fabrica baixa de estoque. Cupom preexistente conserva situação/valor. Transações demonstrativas ficam identificadas com origem LEGADO; eventos reais possuem referência única à entidade de origem. Ranking soma apenas PEDIDO aprovado real e pedidos pagos do legado identificado, sem duplicar PAGAMENTO ou CUPOM. A serialização global usa lock transacional PostgreSQL; é uma decisão acadêmica que deve ser reavaliada se o volume de escrita crescer.

## Matriz de rastreabilidade do incremento

A evidência é o relatório da execução atual, em `backend/target/surefire-reports`, `failsafe-reports`, `screenshots` e `evidencias`. Presença de método não prova sucesso: confira a execução correspondente. Métodos preservados do incremento anterior complementam os CTs novos.

| Requisito | Fluxo e tela | Operação e verificações automatizadas |
| --- | --- | --- |
| RF0031 | Catálogo e sacola | CarrinhoService; VendaApiTest.RF0031_RF0032_RN0031_adicionaAlteraRemoveEValidaEstoque; VendasLojaIT carrinho |
| RF0032 | Quantidade e sacola | PUT item; testes acima e CT035 |
| RF0033 | Checkout | Finalização do carrinho; VendaApiTest compra existente; CT038/CT039 |
| RF0034 | Checkout e frete | VendaService.resumo; CT041/CT042; PoliticaFreteTest |
| RF0035 | Endereço no checkout | Existente/novo, incorporar ou não; VendaApiTest.RF0035_RN0023_novoEnderecoSemIncorporarPreservaComposicaoNoPedido e novo endereço/cartão |
| RF0036 | Pagamento no checkout | Cartão existente/novo e cupons; VendaApiTest RF0035_RF0036; Selenium compra |
| RF0037 | Cupons no checkout | RN0033–RN0036 em VendaApiTest; Selenium CT061; reserva e consumo na aprovação |
| RF0038 | Confirmação | POST registra EM_PROCESSAMENTO no histórico e retorna APROVADA/REPROVADA; CT053 e compras API/Selenium |
| RF0039 | Pedidos administrativos | Despacho somente APROVADA; CicloVendaApiTest ciclo completo; Selenium CT055 |
| RF0040 | Detalhe administrativo | Entrega somente EM_TRANSPORTE pelo administrador; CT055 |
| RF0041 | Detalhe do perfil | Troca parcial e limite acumulado; CicloVendaApiTest troca parcial/quantidade/antes entrega; CT058 |
| RF0042 | Administração de trocas | Autorizar e refletir integral; CicloVendaApiTest troca integral; CT059 |
| RF0043 | Administração de trocas | Listagem de solicitações; CT058/CT059; ConsultaPerformanceTest |
| RF0044 | Recebimento administrativo | Receber após autorização, TROCADO; CicloVendaApiTest recebimento/antes autorização; CT058/CT059 |
| RF0045 | Trocas e cupons | Cupom único no recebimento; RegrasCicloVendaTest rateio; CT058/CT059 com uso em nova compra |
| RF0053 | Aprovação administrativa | Baixa física atômica e única; CicloVendaApiTest ciclo/recusa/expiração; CT055/CT056 |
| RF0054 | Recebimento administrativo | Reentrada somente quando escolhida pelo administrador; CicloVendaApiTest parcial/integral; CT058/CT059 |
| RF0025 | Transações do cliente | TransacaoService projeta eventos reais/legado; CicloVendaApiTest histórico |
| RN0023 | Endereço no checkout | Campos completos inclusive sem incorporação; VendaApiTest RN0023 parametrizado |
| RN0024 | Cartão no checkout | Composição sem persistir PAN/CVV; VendaApiTest RN0024_RN0025 parametrizado |
| RN0025 | Bandeiras no checkout | Bandeira registrada; mesmos testes de cartão |
| RN0027 | Ranking | Compra aprovada conta uma vez; CicloVendaApiTest histórico; PoliticaRankingPorComprasTest |
| RN0028 | Aprovação/recusa | Baixa só aprovada, recursos liberados na recusa; CicloVendaApiTest e CT055/CT056 |
| RN0031 | Catálogo e sacola | Limite de estoque/reservas; VendaApiTest RN0031; CT032; concorrência última unidade |
| RN0032 | Sacola e checkout | Ajuste, alerta e remoção automáticos; CicloVendaApiTest RN0032; CT039/CT060 |
| RN0033 | Checkout | Um promocional; VendaApiTest RN0033; Selenium promocional |
| RN0034 | Checkout | Diversos cartões, mínimo R$10 por parcela; VendaApiTest RN0034; Selenium dois cartões |
| RN0035 | Checkout | Cupom de troca ou promocional e um cartão abaixo do mínimo; VendaApiTest RN0035; Selenium cupom + R$5 e promocional + R$3 |
| RN0036 | Checkout e aprovação | Recusa redundância; exemplos R$50 e trocos R$5/10/25; VendaApiTest RN0036; CT061 |
| RN0037 | Validação automática | Revalida crédito e resultado configurado por cartão; CicloVendaApiTest todas parcelas; CT055/CT056 |
| RN0038 | Validação automática | APROVADA/REPROVADA no checkout; ciclo API e CT055/CT056 |
| RN0039 | Despacho | APROVADA → EM_TRANSPORTE; CT055; RegrasCicloVendaTest |
| RN0040 | Entrega | Administrador → ENTREGUE; CT055 |
| RN0041 | Perfil | Solicitação EM_TROCA e integral acompanha; CT058/CT059 |
| RN0042 | Recebimento | TROCADO; CT058/CT059; decisão de sequência sujeita à confirmação |
| RN0043 | Solicitação de troca no perfil | Somente itens ENTREGUE; CicloVendaApiTest.RF0041_RN0041_RN0043_recusaTrocaAntesDaEntrega e Selenium RF0041_RN0043 |
| RN0044 | Sacola e reservas | Bloqueio por unidades, última inclusão, aviso; CicloVendaApiTest concorrência/prazo; CT057 |
| RN0045 | Sacola expirada | Retirada e desbloqueio; CT057; API expiração e aprovação tardia |
| RN0046 | Perfil após autorização | Notificação persistida; CT058/CT059; API trocas |
| RNF0011 | Consultas de vendas e análise | O DRS exige 1.000 ms; para a análise RF0055, o usuário aceitou meta local de 2.000 ms em `AnaliseVendasPerformanceTest` (aquecimento e 30 amostras HTTP). `ConsultaPerformanceTest` conserva o limite original para as demais consultas. CSV performance-vendas e performance-analise-vendas |
| RF0055/RN0072/RN0074/RNF0045 | Dashboard administrativo | AnaliseVendasApiTest (limites do período, categorias, rateio e status atual do DRS) e AnaliseVendasIT (linhas, legenda abaixo e contabilização desde aprovação) |
| RNF0043 | Dashboard administrativo | AnaliseVendasIT verifica linhas, legenda, pontos acessíveis e valores mensais em reais |
| RNF0012 | Todas as escritas | Auditoria transacional; CicloVendaApiTest rollback; auditoria do carrinho e efeitos únicos |
| RNF0042 | Sacola expirada | Produto, motivo e prazo removidos visíveis; CT057 |
| RNF0034 | Endereço no checkout e perfil | Adicionar/alterar endereço isoladamente sem editar demais dados do cliente; VendaApiTest novo endereço com/sem incorporação e ClientePerfilIT endereços |

## Revisão da entrega

Os resultados devem ser lidos nos relatórios atuais. Erros, testes não executados e decisões pendentes impedem declarar conclusão integral. Entradas de estoque e cálculo por grupo estão no módulo de produtos; RN0051 e RN0014 foram implementados na revisão de 01/12/2026; IA tem documentação própria e autenticação permanece fora de escopo. A análise por categoria de RF0055 está descrita abaixo. Não há cancelamento pelo cliente, recusa de troca, reembolso de sete dias ou etapa adicional para gerar cupom.

Carrinhos anteriores sem reserva são conciliados pela última inclusão auditada, preservando seu vencimento. Sem prazo auditável ou com prazo vencido, a massa é preservada como item retirado e exige reinclusão, sem fabricar bloqueio ou baixa anteriores.

## Correções da demonstração — 12/10/2026

A sacola apresenta avisos associados à reserva vigente; notificações antigas de expiração continuam preservadas no histórico do cliente, sem aparecer como alertas da reserva atual. Avisos de vencimento deixam de aparecer após renovação, expiração ou transferência ao pedido. Itens efetivamente retirados continuam visíveis até a reinclusão.

A listagem `/perfil/pedidos` permite abrir o detalhe pelo código do pedido e solicitar troca quando o estado permite. A confirmação de checkout centraliza código e situação. O histórico do detalhe projeta eventos de `auditoria_cliente` da entidade PEDIDO, com situação, data e ator; não expõe todos os snapshots da auditoria. RF0040/RN0040 atribuem explicitamente a confirmação de entrega ao administrador.

Verificação dirigida das correções: 23 testes de `CicloVendaApiTest` e três cenários Selenium (CT055, CT057 e CT058/CT059) aprovados; testes do frontend aprovados. Relatórios preservados em `backend/target/evidencias/revisao-sacola-pedidos`. A verificação foi executada em cópia temporária para evitar conflito de compilação com o ambiente aberto; não equivale a nova execução integral de todas as suítes.


## Checkout — resumo automático (19/10/2026)

RF0034/RF0037: o frontend recalcula frete, desconto e total pela API ao selecionar endereço, alterar o estado de um novo endereço ou editar/remover cupom promocional, com intervalo de 350 ms após a alteração. Os botões Aplicar e Recalcular resumo foram removidos. Respostas antigas são descartadas e a finalização aguarda o cálculo pendente. Erros aparecem junto ao resumo; a validação final continua no servidor. Cupons de troca e valores de cartão são composição de pagamento e não alteram o preço da compra. O Page Object Selenium passa a aguardar o cálculo automático.

## Validação automática e recebimento da troca

V10 cria `resultado_operadora_cartao`, associada ao ID do cartão salvo. O cartão demonstrativo final 1111 tem resultado APROVADO; o final 2222, REPROVADO. Cartões sem linha de configuração, inclusive novos não incorporados, são aprovados por padrão. A tabela não armazena PAN ou CVV. O checkout registra EM_PROCESSAMENTO na auditoria e valida o pagamento na mesma transação, retornando APROVADA ou REPROVADA; não há ação administrativa para escolher o resultado. Todas as parcelas precisam ser aprovadas. Apenas pedidos aprovados baixam estoque, consomem cupons e geram troco; reprovação libera reservas e cupons. O administrador atua a partir do despacho.

Uma validação pode encontrar mais de uma violação ao mesmo tempo. O motivo gravado em `pedido.motivo_resultado` segue a precedência declarada em `MotivoReprovacao`: RESERVA_EXPIRADA, RESERVA_INVALIDA, CUPOM_INVALIDO, OPERADORA_INDISPONIVEL e OPERADORA_RECUSOU, da causa mais estrutural para a mais específica do meio de pagamento. A escolha não depende da ordem em que as checagens aparecem no código e é coberta por `MotivoReprovacaoTest`. RESERVA_EXPIRADA continua sendo o motivo que encerra as reservas como EXPIRADA; os demais as liberam.

Após a autorização, confirmar o recebimento exige retornarEstoque=true ou false. Ambos geram crédito e encerram em TROCADO; somente true reentra no estoque. Repetição com a mesma escolha não duplica efeitos; escolha diferente após recebimento retorna 409 RECEBIMENTO_TROCA_CONFLITO.

O enunciado recebido usa a expressão contraditória "retirar" e "voltam ao carrinho" para itens cujo bloqueio expirou. A decisão adotada é retirada com histórico visível e **reinclusão manual** para criar novo bloqueio; compra fica indisponível quando não houver itens válidos. Esta interpretação precisa de aceite do professor antes de afirmar aderência literal. O enunciado também cita RF/RNF para algumas operações com numeração diferente de `DRS_LES_2_2026.docx`; a matriz acima usa os identificadores desse DRS. Não extrapolar equivalência entre versões sem confirmação.

## Análise mensal por categoria — RF0055/RNF0043/RNF0011

A meta de aceite desta entrega para a consulta gráfica é **2 segundos**, conforme orientação posterior do usuário. O RNF0011 no DRS permanece em **1 segundo**; passar no teste de 2 segundos não comprova, por si só, conformidade com esse limite do DRS. As demais consultas e seus testes mantêm os limites anteriores.

`GET /api/v1/admin/analise-vendas` recebe `inicio`, `fim` (datas inclusivas) e parâmetros repetidos `categorias`. RN0072 admite de 1 a 24 meses civis abrangidos, contando os meses extremos inclusive e aceitando dias parciais. Retorna `meses` em `AAAA-MM` e `series` com código, descrição e valores em reais, inclusive meses sem vendas. RN0074 contabiliza apenas pedidos cujo estado **atual** é `APROVADA`, `EM_TRANSPORTE` ou `ENTREGUE`; exclui `EM_PROCESSAMENTO`, `REPROVADA`, `EM_TROCA`, `TROCA_AUTORIZADA` e `TROCADO`. O mês é o da criação do pedido em `America/Sao_Paulo`. RNF0045 põe a legenda com nome e cor abaixo do gráfico.

O total histórico do pedido, incluindo desconto e frete, é distribuído proporcionalmente aos subtotais históricos dos itens; se todos forem zero, divide-se igualmente. Cada parcela de item é repartida entre as categorias **atuais** do produto. Centavos restantes são atribuídos em ordem de ID do item e código da categoria. Assim, editar categorias pode reclassificar vendas antigas, sem alterar o total do pedido. A consulta lê o PostgreSQL a cada requisição, sem cache ou `localStorage`; a V18 filtra os estados atuais do DRS e preserva `entregue_em` apenas como histórico.

O dashboard oferece seleção de `ADMIN_DEMO`/`CLIENTE_DEMO`. A tela bloqueia o perfil cliente e a API retorna 403 para qualquer valor diferente de `ADMIN_DEMO` no cabeçalho `X-Demo-Perfil`. Esse cabeçalho é forjável: demonstra a regra funcional, **não autentica nem protege o acesso real**. A análise antiga foi retirada da rota integrada; RF0058 agora exporta o resultado da consulta integrada em CSV. A massa de teste funcional cria compras pelo caso de uso de venda com relógio controlado e confirma entrega pelo fluxo administrativo.

## RF0044 — escolha de retorno ao estoque em 01/12/2026

A tela administrativa exige selecionar Sim ou Não, sem opção pré-selecionada, ao receber
uma troca autorizada. A decisão vale para os itens da solicitação e aparece após o recebimento.
API exige `retornarEstoque` booleano não nulo. Ambos os caminhos geram um único cupom e
encerram a troca em TROCADO; compra parcial permanece ENTREGUE e integral fica TROCADO.
Repetições iguais são idempotentes; decisão oposta após recebimento retorna 409 e não altera
efeitos anteriores. Usa o campo existente, sem migração nem alteração retroativa.
RN0050 permanece parcial por decisão explícita do usuário: fornecedor não será incluído nesta entrega.


## Preparação da entrega final — 02/12/2026

Por solicitação do usuário, a interpretação de RN0034/RN0035 foi alinhada ao roteiro:
com múltiplos cartões, todos exigem R$ 10, mesmo com cupom; a exceção vale apenas para
um único cartão quitando o saldo após cupons. RF0056 aceita datas exatas inclusivas;
RN0072 limita os meses civis abrangidos a 24, sem exigir meses completos.
`tools/entrega/preparar.ps1` executa carga explícita idempotente: cinco produtos, dez
pedidos históricos fictícios para 10/11/2025–15/03/2026 e, com `-ClienteId`, um cupom
inicial de R$ 50 para cliente ativo já cadastrado. Sem mudanças de esquema ou migrações
anteriores; sem criação automática de cupons para novos clientes. Crédito utilizado
não é reativado. Consulte `tools/entrega/README.md` para comandos e valores do ensaio.
Testes rastreáveis: VendaApiTest RN0034/RN0035 (três cartões, rejeição e correção),
AnaliseVendasApiTest RF0056 (limites inclusivos no fuso), CargaEntregaTest RF0037/RF0055
(idempotência), VendasLojaIT RN0034/RN0035 e AnaliseVendasIT RF0056 na interface.
