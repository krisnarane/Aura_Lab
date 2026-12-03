# Casos de teste e comandos de execução — Aura Lab

Mapeamento entre requisitos do DRS (`DRS_LES_2_2026.docx`), casos de teste implementados e os comandos para executá-los. Os comandos partem do princípio de que o terminal está dentro de `backend/` e que o **Docker Desktop está em execução** (os testes usam PostgreSQL real via Testcontainers).

Produto: `ProdutoApiTest` cobre RF0011/RF0014/RF0015, RN0012, RNF0012/RNF0021 (cadastro, edição, categorias, filtros, reserva de estoque e auditoria). `EntradaEstoqueApiTest` cobre RF0051/RF0052/RN0061/RN0062/RNF0064; `GrupoPrecificacaoTest` verifica o cálculo puro; `InativacaoAutomaticaApiTest` cobre RF0013/RN0016 e idempotência. `ProdutosCrudIT` cobre cadastro com grupo, entrada e filtro pela tela. `MigrationPersistenceTest` valida o backfill da V13 e o índice RN0074 da V14 em PostgreSQL.

---

## 1. Execução completa (recomendada)

```powershell
docker compose up -d          # sobe o PostgreSQL da aplicação (demonstração)
cd backend
.\testar-crud.ps1             # suíte completa em Chrome headless
.\testar-crud.ps1 -Visivel    # mesma suíte com Chrome visível (para apresentação)
```

Roda `clean verify`: testes unitários/de apoio (Surefire) + cenários de interface (Failsafe/Selenium) e gera automaticamente a matriz de evidências em `target/evidencias/matriz.html`.

Consultas pontuais em JavaScript (store, adapters HTTP e utilitários do frontend):

```powershell
cd frontend
npm test
```

---

## 2. Cenários Selenium por grupo — módulo de clientes

Seletor base (a classe usa nomes de método prefixados pelos requisitos):

```powershell
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=ClienteCrudIT#<PADRAO>" "-Dselenium.headless=true"
```

- Para ver a tela durante a execução, troque `true` por `false`.
- Para combinar cenários específicos, use `+` entre métodos: `#metodoA*+metodoB`.

### Grupo Cadastro (RF0021)

| Requisitos | Caso de teste | O que comprova |
| --- | --- | --- |
| RF0021, RN0021, RN0022, RN0026, RNF0035 | `RF0021_RN0021_RN0026_RNF0035_cadastroPersistenteECodigos` | Cadastro válido gera código único, persiste, atende endereço de cobrança e entrega |
| RF0021, RN0023, RN0026 | `RF0021_RN0023_RN0026_obrigatorios` | Cada campo obrigatório vazio bloqueia o cadastro (parametrizado por campo) |
| RF0021 | `RF0021_validacoesEDuplicidadeInativos` | CPF inválido/duplicado, e-mail inválido/duplicado, formatos de telefone e CEP (parametrizado) |
| RF0021 | `RF0021_nascimentoFuturo` | Data de nascimento futura é recusada sem gravar |

```powershell
# Comando do grupo
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=ClienteCrudIT#RF0021*" "-Dselenium.headless=true"
```

### Grupo Consulta (RF0024)

| Requisitos | Caso de teste | O que comprova |
| --- | --- | --- |
| RF0024 | `RF0024_filtrosIsolados` | Cada campo identificador funciona sozinho como filtro (parcial em nome/e-mail, exato nos demais) |
| RF0024 | `RF0024_filtrosCombinadosVazioESituacao` | Filtros combinam com E, situação ativo/inativo, resultado vazio, `%` literal |
| RF0024 | `RF0024_nascimento` | Filtro por data de nascimento |
| RF0024 | `RF0024_interfaceResponsiva` | Listagem se adapta em largura de celular |

```powershell
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=ClienteCrudIT#RF0024*" "-Dselenium.headless=true"
```

### Grupo Alteração (RF0022)

| Requisitos | Caso de teste | O que comprova |
| --- | --- | --- |
| RF0022, RNF0012 | `RF0022_RNF0012_alteracaoPreservaVinculosEAudita` | Edição muda dados, preserva código/hash de senha/vínculos e grava auditoria antes/depois |
| RF0022 | `RF0022_duplicidadeNaoAltera` | E-mail já usado por outro cliente não altera nem audita como sucesso |
| RF0022 | `RF0022_dadosInvalidosELimites` | Limites de tamanho e formatos inválidos são recusados sem gravar |

```powershell
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=ClienteCrudIT#RF0022*" "-Dselenium.headless=true"
```

### Grupo Inativação (RF0023)

| Requisitos | Caso de teste | O que comprova |
| --- | --- | --- |
| RF0023, RF0025 | `RF0023_RF0025_cancelarConfirmarRepetir` | Cancelar não muda nada; confirmar inativa preservando histórico; repetir informa conflito |

```powershell
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=ClienteCrudIT#RF0023*" "-Dselenium.headless=true"
```

### Grupo Histórico e ranking (RF0025)

| Requisitos | Caso de teste | O que comprova |
| --- | --- | --- |
| RF0025, RN0027 | `RF0025_RN0027_detalhesHistoricoEVazio` | Detalhe de transações persistidas e cliente sem transações |
| RF0025, RN0027 | `RF0025_RN0027_faixasPeloNavegador` | Ranking reflete faixas de faturamento acumulado (parametrizado por valor) |

```powershell
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=ClienteCrudIT#RF0025*" "-Dselenium.headless=true"
```

### Grupo Endereços (RF0026)

| Requisitos | Caso de teste | O que comprova |
| --- | --- | --- |
| RF0026, RNF0034 | `RF0026_RNF0034_variosEnderecosEdicaoEPreferencia` | Vários endereços com apelido, edição isolada e preferência de entrega |
| RN0021, RN0022 | `RN0021_RN0022_protegeMinimos` | Último endereço de cobrança e o último de entrega ficam protegidos |

```powershell
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=ClienteCrudIT#RF0026*+RN0021_RN0022_protegeMinimos" "-Dselenium.headless=true"
```

### Grupo Cartões (RF0027)

| Requisitos | Caso de teste | O que comprova |
| --- | --- | --- |
| RF0027, RN0024, RN0025 | `RF0027_RN0024_RN0025_cartoesPreferenciaEMascara` | Cartão válido, preferencial único automático e exibição mascarada |
| RF0027, RN0024 | `RF0027_RN0024_recusaCartao` | Número inválido, titular vazio e CVV inválido não gravam (parametrizado) |
| RF0027, RN0025 | `RF0027_RN0025_bandeiraRetiradaEnquantoFormularioAberto` | Bandeira retirada do banco durante o uso recusa a gravação |

```powershell
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=ClienteCrudIT#RF0027*" "-Dselenium.headless=true"
```

### Grupo Senha (RF0028)

| Requisitos | Caso de teste | O que comprova |
| --- | --- | --- |
| RF0028, RNF0031, RNF0032 | `RF0028_RNF0031_RNF0032_forcaEConfirmacao` | Todas as condições de senha fraca e confirmação divergente recusadas (parametrizado) |
| RF0028 | `RF0028_alteracaoIsolada` | Troca de senha sem editar os demais dados, com auditoria registrada |

```powershell
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=ClienteCrudIT#RF0028*" "-Dselenium.headless=true"
```

---

## 3. Cenários Selenium — módulo de produtos

| Requisitos | Caso de teste | O que comprova |
| --- | --- | --- |
| RF0012, RN0015, RNF0012 | `RF0012_RN0015_RNF0012_inativacaoRegistraMotivoEAuditoria` | Inativação do produto exige categoria/motivo e grava auditoria |
| RF0016, RN0017, RNF0012 | `RF0016_RN0017_RNF0012_ativacaoCancelarConfirmarRepetir` | Ativação com motivo: cancelar, confirmar e repetir |
| RN0017 | `RN0017_justificativaObrigatoriaNaoAtiva` | Ativação sem justificativa não acontece |
| RF0011, RNF0021 | `RF0011_RNF0021_cadastroGeraCodigoEApareceNaLista` | Cadastro gera código único e aparece na listagem |

```powershell
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=ProdutosCrudIT" "-Dselenium.headless=true"
```

---

## 4. Testes de apoio (unitários e integração, sem navegador)

Seletor base:

```powershell
.\mvnw.cmd test "-Dtest=<CLASSE>"
```

| Classe | Requisitos | Casos |
| --- | --- | --- |
| `ClienteApiTest` | RF0021/RN0026/RNF0033, RNF0031, RF0024, RF0023 | Cadastro com código+hash, senha fraca recusada sem persistir, filtros combinados na API, inativação preservando cadastro |
| `ClienteIntegridadeTest` | RNF0012, RNF0033, RF0027, RF0021, RF0026, RN0027 | Rollback em falha de auditoria, segredos fora do banco, preferência e cadastro concorrentes, endereço inativo associado, ranking sem duplicar pagamentos |
| `ConsultaPerformanceTest` | RNF0011 | 90 consultas sobre 1.000 clientes abaixo de 1 segundo (gera `performance.csv`) |
| `PoliticaRankingPorComprasTest` | RN0027 | Fórmula da Strategy de ranking por faixas |
| `MigrationPersistenceTest` | Flyway V1–V6 | Reinício preserva dados, situação e motivos; massa novas migrações não perde o legado |
| `ArquiteturaTest` | Regra arquitetural (ArchUnit) | Controllers e mappers não acessam repositories diretamente |
| `ProdutoApiTest` | RF0015, RF0016/RN0017, RF0012/RN0015, RNF0021 | Consulta de produtos, ativação/inativação com motivo, código único de produto |

```powershell
# Exemplos
.\mvnw.cmd test "-Dtest=ClienteIntegridadeTest"
.\mvnw.cmd test "-Dtest=ConsultaPerformanceTest"
```

---

## 5. Evidências geradas

### Casos do plano adicionados em 12/10/2026

Todos os casos abaixo usam Selenium nas telas existentes, com PostgreSQL via Testcontainers.
JDBC prepara a massa e consulta as pós-condições; as operações avaliadas são acionadas pelo navegador.

| CT | Requisitos | Classe e método | Verificações |
| --- | --- | --- | --- |
| CT026 | RF0012, RN0015 | `ProdutosCrudIT#RF0012_RN0015_CT026_justificativaVaziaNaoInativa` | Categoria válida e justificativa vazia: erro no campo, produto e auditoria preservados |
| CT032 | RF0031, RN0031 | `VendasLojaIT#RF0031_RN0031_CT032_produtoSemEstoqueNaoEntraNoCarrinho` | Vitrine carregada antes de esgotar o produto: tentativa real recusada; carrinho e auditoria preservados; detalhe mostra esgotado e botão desabilitado |
| CT035 | RF0032 | `VendasLojaIT#RF0032_CT035_quantidadeZeroNaoAlteraCarrinho` | Quantidade zero recusada; item, quantidade anterior e auditoria preservados; remoção continua sendo ação própria |
| CT038 | RF0033 | `VendasLojaIT#RF0033_CT038_carrinhoVazioNaoIniciaCompra` | Sacola vazia não oferece checkout; acesso direto à rota também não abre formulário nem cria pedido |
| CT039 | RF0033, RN0031 | `VendasLojaIT#RF0033_RN0031_RN0032_CT039_itemEsgotadoNaoFinalizaCompra` | Estoque zerado após inclusão: remoção automática, notificação persistida e sacola vazia sem checkout; nenhum pedido inválido é criado. Auditoria registra a sincronização |
| CT041 | RF0034 | `VendasLojaIT#RF0034_CT041_semEnderecoNaoCalculaFrete` | Cliente ativo sem endereço disponível para entrega: novo endereço em branco não permite recalcular frete nem finalizar; resumo, carrinho e endereços preservados |
| CT042 | RF0034 | `VendasLojaIT#RF0034_CT042_recalculaFreteAoMudarEndereco` | Mesmo item, alternando SP → BA → SP e acionando Recalcular resumo: fretes 17/32/17 e totais 106,90/121,90/106,90; carrinho, endereços e auditoria preservados |
| CT053 | RF0038 | `VendasLojaIT#RF0038_CT053_semEnderecoNaoFinalizaCompra` | Carrinho e cartão válidos; novo endereço em branco: erro, sem pedido/pagamentos/auditoria novos e sacola disponível |

CT041 e CT042 são executados como **sistema / funcional** nesta automação Selenium, embora o plano inicial os classificasse como integração. O CT041 também tem apoio em `VendaApiTest#RF0034_CT041_resumoSemEnderecoNaoCalculaFrete`, para ausência de endereço/UF, e em `RF0034_resumoRecusaEnderecoInativoOuSemFinalidadeDeEntrega`.

O resumo aceita endereço ativo de entrega do perfil ou UF de um endereço novo para estimativa. Sem essas informações, retorna `ENDERECO_OBRIGATORIO`; endereço do perfil inativo ou sem finalidade de entrega retorna `ENDERECO_ENTREGA_INVALIDO`. A compra exige o endereço completo. A fórmula de frete permanece uma decisão do projeto, sem atribuir valores novos ao DRS.

```powershell
cd backend
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=ProdutosCrudIT#*CT026*,VendasLojaIT#*CT*" "-Dselenium.headless=true"
```

Para apresentação no Chrome visível, usar `-Dselenium.headless=false`. A situação de execução deve ser obtida dos relatórios atuais; a existência do método não comprova aprovação.

Verificados em 12/10/2026: os oito CTs acima foram aprovados. A regressão dirigida aprovou 20 cenários Selenium de produtos/vendas e 26 cenários de API de vendas. Evidências dos oito casos: `backend/target/evidencias/casos-plano.html`. A primeira tentativa teve uma falha de criação de sessão Chrome em cenário antigo de produtos; o reteste completo dessa classe passou.

| Artefato | Local |
| --- | --- |
| Matriz requisito → teste → resultado | `backend/target/evidencias/matriz.html` |
| Medições RNF0011 | `backend/target/evidencias/performance.csv` |
| Relatório testes de apoio | `backend/target/reports/surefire.html` |
| Relatório Selenium | `backend/target/reports/failsafe.html` |
| Capturas de tela por cenário | `backend/target/screenshots/` |

Observações:

- Execuções isoladas com `failsafe` sobrescrevem os relatórios da mesma classe. Para a evidência consolidada, rode `.\testar-crud.ps1` ao final.
- Cada cenário Selenium reinicia a massa de testes; os dados não aparecem na aplicação da porta 4200, que usa outro banco (Docker Compose).
- Números históricos em `docs/ai/OPERACAO-E-TESTES.md` (63 cenários Selenium, 25 de apoio em 09/09/2026) são referência daquela execução; use sempre os relatórios gerados pela execução atual.


## Casos adicionais do ciclo completo de vendas

| Caso | Requisitos | Jornada Selenium nas telas existentes |
| --- | --- | --- |
| CT055 | RF0039, RF0040, RF0053, RN0028, RN0037–RN0040 | Compra → aprovação automática → despacho → entrega; banco confirma baixa única |
| CT056 | RN0038, RN0028 | Cartão configurado como recusado reprova automaticamente e libera reserva sem baixa física |
| CT057 | RN0044, RN0045, RNF0042 | Relógio controlado: aviso cinco minutos antes, expiração, produto/motivo/prazo visíveis e nova inclusão |
| CT058 e CT059 | RF0041–RF0045, RF0054, RN0041–RN0043, RN0046 | Parcial/integral, autorização, notificação, recebimento com reentrada obrigatória e uso do crédito em outra compra |
| CT060 | RN0032 | Sacola atualiza e remove automaticamente após alteração da disponibilidade |
| CT061 | RN0036 | Compra R$50 e pares 20+35, 20+40 e 40+35; troco somente após aprovação |

`CicloVendaApiTest` complementa os cenários com concorrência pela última unidade e pelo mesmo cupom, revalidação de cupom na aprovação, rollback da auditoria, idempotência e limites de troca. `MigrationPersistenceTest` verifica V8 → V9 mantendo pedido/cupom legados. `ConsultaPerformanceTest` mede também as novas consultas administrativas e notificações.

Resultados só podem ser marcados como aprovados após consultar os relatórios da execução atual. As decisões sujeitas à validação do professor estão em `docs/ai/REQUISITOS-VENDAS.md`.
# Análise de vendas por categoria

| IDs | Cenário | Evidência automatizada |
| --- | --- | --- |
| RF0055 / RN0074 | Uma categoria, período inclusivo, mês vazio e mudança de datas; somente compra historicamente ENTREGUE entra, inclusive após TROCADO | `AnaliseVendasApiTest.RF0055_RNF0043_RN0073_valorMensalMesVazioEMudancaDePeriodo`; `AnaliseVendasApiTest.RN0074_apenasPedidosHistoricamenteEntreguesEntramNoCalculo`; `AnaliseVendasIT.RF0055_RNF0043_roteiroSeteCenariosDoGrafico` |
| RF0055 | Comparação de categorias, rateio do total histórico e reclassificação pela categoria atual | `AnaliseVendasApiTest.RF0055_rateioMultiplasCategoriasIncluiFreteECentavos` |
| RF0055 | Datas, categorias e perfil inválidos | `AnaliseVendasApiTest.RF0055_datasCategoriasEPerfilInvalidos`; `AnaliseVendasIT.RF0055_RNF0043_roteiroSeteCenariosDoGrafico` |
| RNF0043 | Linhas, legenda, mês/ano, reais e descrição acessível dos pontos | `AnaliseVendasIT.RF0055_RNF0043_roteiroSeteCenariosDoGrafico` |
| RN0072 / RNF0045 | Limites de 1 e 24 meses; 25 rejeitado; legenda abaixo do gráfico | `AnaliseVendasApiTest.RN0072_periodoDeveCobrirDeUmAVinteEQuatroMeses`; `AnaliseVendasIT.RF0055_RNF0043_roteiroSeteCenariosDoGrafico` |
| RF0015 | Descrição, grupo, faixas de preço/custo/estoque, situação e visibilidade combinados | `ProdutoApiTest.RF0015_filtrosCompletosEGrupoObrigatorio`; `ProdutosCrudIT.RF0051_RF0052_RF0015_entradaEstoqueEConsultaPelaTela` |
| RF0051/RF0052/RN0061/RN0062/RNF0064 | Entrada válida soma estoque, recalcula preço e audita; inválidas preservam estado | `EntradaEstoqueApiTest`; `GrupoPrecificacaoTest`; `ProdutosCrudIT.RF0051_RF0052_RF0015_entradaEstoqueEConsultaPelaTela` |
| RF0013/RN0016 | Elegibilidade, ator SISTEMA e idempotência | `InativacaoAutomaticaApiTest` |
| RNF0011 / meta local RF0055 | Medição de desempenho documentada, mas não é critério de aceite desta rodada | `AnaliseVendasPerformanceTest.RF0055_RNF0011_consultaMilPedidosAteDoisSegundos` |

## Dashboard e precificação — 01/12/2026

| Requisitos | Cenários e classes |
| --- | --- |
| RN0074/RF0055 | AnaliseVendasApiTest: estados atuais contabilizáveis e trocas excluídas |
| RN0072 | AnaliseVendasApiTest e analise-vendas.test.mjs: meses completos, 1/24/25 meses e bissexto |
| RNF0043/RNF0045 | AnaliseVendasIT: cor computada de linha igual ao ponto, categorias distintas, estabilidade com filtro |
| RF0058 | analise-vendas.test.mjs: CSV com zeros, centavos, acentos, escape e proteção de texto; AnaliseVendasIT: download real comparado à tabela e disponibilidade do botão |
| RN0051 | PrecificacaoDrsApiTest: custos crescentes/decrescentes e estoque zerado |
| RN0051/RNF0012 | MaiorCustoMigrationTest: preservação de preço, entradas e pedidos; auditoria de correção |
| RN0014/RNF0012 | PrecificacaoDrsApiTest: bloqueio, mínimo atualizado, autorização e auditoria; ProdutosCrudIT: cancelar, invalidar e confirmar |

## RF0044 — retorno opcional ao estoque

CicloVendaApiTest cobre retorno positivo, negativo parcial/integral, campo ausente/nulo,
autorização anterior, cupom único, repetição e conflito de escolha; auditoria persiste a decisão.
VendasLojaIT CT058/CT059 cobre troca parcial com reentrada e integral sem reentrada,
incluindo uso do cupom da primeira troca. `trocas-api.test.mjs` verifica transporte de true/false.


## Entrega final — 02/12/2026

- `VendaApiTest.RN0034_RN0035_entregaTresCartoesECupomRecusaCincoEAceitaCorrecao`:
  três cartões + cupom, parcela R$ 5 recusada, correção aprovada sem consumo na tentativa inválida.
- `VendasLojaIT.RN0034_RN0035_entregaTresCartoesECupom`: mesmo fluxo pelo navegador.
- `AnaliseVendasApiTest.RF0056_datasExatasIncluemUltimoDiaEExcluemVizinhos`:
  datas inclusivas de 10/11/2025 a 15/03/2026 em São Paulo; registros vizinhos excluídos.
- `AnaliseVendasIT`: seletores de data preservam dias parciais, gráfico e CSV mantidos.
- `CargaEntregaTest.RF0037_RF0055_cargaRepetidaPreservaCreditoEHistorico`:
  carga idempotente, crédito somente para cliente indicado, estoque/crédito usado preservados,
  séries Face/Skincare verificadas para o período da entrega.

O cenário Selenium novo complementa os 63 métodos listados no PPT anterior; não altera
os seletores do roteiro de gravação já entregue. Inclua-o na lista se for apresentá-lo.
