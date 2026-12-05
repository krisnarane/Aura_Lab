# Execução, testes e apresentação

## RNF0044 — preparar e operar a Consultora Aura

Use um banco de **demonstração**, não uma base com clientes reais. O script de preparo é idempotente pelos e-mails e nomes de produto, cria dois clientes fictícios com preferências distintas e garante doze compras aprovadas pelo checkout HTTP (seis por cliente), com doze produtos demonstrativos. Reexecutar o preparo pula produtos que o cliente ja comprou com pagamento aprovado. Na raiz do projeto, com Docker e backend ligados:

```powershell
docker compose up -d
cd backend
.\mvnw.cmd spring-boot:run
# Em outro PowerShell, na raiz:
$env:AURA_IA_DEMO = 'SIM'
python tools/ia/preparar_demo.py
```

Configure faturamento, API Vertex AI, Cloud Storage, permissões para criar tuning jobs e ler/gravar no bucket no projeto Google Cloud. Use credenciais padrão da aplicação no computador (`gcloud auth application-default login`) ou identidade de serviço no ambiente de execução; não coloque chave no Git ou no frontend. Instale `python -m pip install -r tools/ia/requirements.txt`. Em PowerShell, `./tools/ia/carregar-ambiente.ps1` carrega projeto, região de novos jobs, modelo base para novos jobs, bucket e DSN local em uma chamada; `./tools/ia/carregar-ambiente.ps1 -IniciarSite` também inicia PostgreSQL e backend. Confirme o nome do bucket no script. O backend lê o projeto da variável e a região de atendimento do próprio endpoint, além de `AURA_IA_TIMEOUT_MS`, `AURA_IA_MAX_QUESTION_CHARS` e `AURA_IA_MAX_OUTPUT_TOKENS` opcionais. O endpoint ajustado ativo é lido da tabela `ia_modelo`. O job Console da primeira versão usou Gemini 3.1 Flash-Lite, embora o plano inicial previsse 2.5.

```powershell
$env:AURA_IA_DB_DSN = 'postgresql://aura:aura@127.0.0.1:5433/aura_lab'
$env:AURA_IA_DEMO = 'SIM'
python tools/ia/pipeline.py exportar --saida backend/target/evidencias/ia-v1
python tools/ia/pipeline.py treinar --dados backend/target/evidencias/ia-v1 --versao aura-v1
```

O comando de treino cobra recursos do Google Cloud e ativa a versão no banco apenas depois de job concluído e resposta JSON válida em uma pergunta de verificação. Com `aura-v1` ativo, acesse `/perfil/dados`, selecione Ana ou Bia Demo IA, veja `/perfil/preferencias` e abra `/consultora`. Faça perguntas de busca e de dúvidas, registre votos **Útil** e **Não útil**. Para cada resposta negativa, consulte seu ID na tabela `ia_avaliacao` e registre uma correção revisada:

Se o primeiro job foi criado pelo **Console**, não execute `treinar` novamente. Após o status `Succeeded`, ative o job existente sem novo ajuste: `python tools/ia/pipeline.py ativar-job --dados dados/ia/primeiro-treino --versao aura-v1 --job 'projects/NUMERO/locations/us-central1/tuningJobs/ID'`. O comando verifica estado, endpoint, JSON de resposta e hashes antes de trocar a versão ativa.

```powershell
python tools/ia/pipeline.py revisar --resposta-id 123 --texto 'Resposta corrigida com base no catálogo.'
python tools/ia/pipeline.py exportar --saida backend/target/evidencias/ia-v2 --final
python tools/ia/pipeline.py treinar --dados backend/target/evidencias/ia-v2 --versao aura-v2
```

Cada exportação relê todas as compras aprovadas e avaliações atuais, então incorpora dados novos sem perder os exemplos anteriores. Confira `treino.jsonl`, `validacao.jsonl` e `manifesto.json` antes do treino; o manifesto traz origens, contagens, datas e hash. A exportação elimina exemplos iguais e separa por produto/interação para impedir sobreposição entre treino e validação. Os prompts sintéticos de vendas são variados por pergunta, mas devem ser revisados pelo grupo para evitar respostas artificiais; a quantidade de exemplos, sozinha, não demonstra qualidade do modelo.

Na apresentação, mostre `select versao,job_nome,endpoint,ativo from ia_modelo order by id;` e `select resposta_id,util,motivo,atualizada_em from ia_avaliacao order by atualizada_em desc;`, além dos dois históricos e preferências. A versão em uso aparece em cada resposta do chat. É necessário levar o job real concluído e testar o endpoint antes da aula. O teste automatizado usa um gerador simulado e não comprova a conexão com a nuvem. [Documentação oficial de ajuste supervisionado e endpoints](https://docs.cloud.google.com/gemini-enterprise-agent-platform/models/tuning/supervised-tuning/use).

Verificação real em 02/11/2026: o job `projects/871048686403/locations/us-central1/tuningJobs/8502433884703555584` estava em `JOB_STATE_SUCCEEDED`; o modelo base retornado foi `gemini-3.1-flash-lite`. A ativação executou uma pergunta de validação e gravou `aura-v1` ativa com endpoint `projects/871048686403/locations/us/endpoints/9096180531753648128`. Com backend local e ADC, chamadas HTTP ao chat dos clientes Ana Demo IA (ID 5) e Bia Demo IA (ID 6) retornaram respostas distintas, versão `aura-v1` e produtos correspondentes às categorias de cada uma. A consulta das conversas confirmou persistência das duas perguntas e respostas. Os votos ainda devem ser testados na interface durante a apresentação.

```powershell
cd backend
$env:DOCKER_HOST = 'npipe:////./pipe/dockerDesktopLinuxEngine'
.\mvnw.cmd '-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy' '-Dtest=IaApiTest' test
cd ../frontend
npm test
```

Verificação dirigida em 01/11/2026: `IaApiTest` passou com quatro testes PostgreSQL/Testcontainers; `ConsultoraIT` passou com um cenário Chrome headless; `npm test`, compilação Java, compilação Python e `git diff --check` passaram. A massa local inicial continha nove compras aprovadas e nenhum feedback. O ambiente não tinha `gcloud`, projeto, bucket ou ADC configurados; o tuning real e a chamada remota não foram executados. `spotless:check` acusa violações já existentes em dezenas de arquivos não envolvidos neste incremento, portanto não foi aplicado globalmente.

## Pré-requisitos

- Java 21.
- Docker Desktop em execução.
- Chrome instalado para Selenium.
- Maven Wrapper incluído no repositório; não é necessário instalar Maven globalmente.
- Não é necessário instalar PostgreSQL localmente: Docker Compose fornece o banco da aplicação e Testcontainers fornece bancos descartáveis dos testes.

## Executar a aplicação

Na raiz do repositório:

```powershell
docker compose up -d
cd backend
.\mvnw.cmd spring-boot:run
```

Acesse `http://localhost:4200/admin/clientes`. As credenciais locais do banco de demonstração estão em `docker-compose.yml` e podem ser substituídas por `DB_URL`, `DB_USER` e `DB_PASSWORD`.

O PostgreSQL Docker do projeto usa `127.0.0.1:5433` no Windows e mantém a porta 5432 dentro do contêiner. Isso evita conflito com PostgreSQL instalado no Windows na porta 5432. O Spring usa essa porta 5433 por padrão. Se aparecer erro de senha, verifique primeiro o destino da conexão e eventuais variáveis `DB_URL`/`SPRING_DATASOURCE_URL`; não apague o volume nem redefina senhas antes de confirmar qual servidor respondeu.

## Executar os testes

### Depuração do backend no VS Code

O perfil `Aura Lab — acompanhar backend` de `.vscode/launch.json` conecta a um processo
Java já iniciado com JDWP em `127.0.0.1:5005`. Ele não inicia a aplicação. O comando
normal `spring-boot:run` não habilita essa porta.

Encerre a execução anterior do backend e, na raiz do projeto, execute:

```powershell
.\tools\entrega\iniciar-debug.ps1
```

O script inicia o PostgreSQL, carrega o ambiente local da IA quando disponível e mantém
o backend no terminal com a porta de depuração restrita ao computador local. Aguarde
`Started AuraLabApplication`, selecione o perfil no VS Code e pressione F5. Coloque o
breakpoint e faça a operação pelo navegador em `http://localhost:4200`. F10 avança uma
linha; F11 entra no método; F5 continua. Enquanto um breakpoint interrompe a requisição,
o navegador pode ficar aguardando a resposta. Ctrl+C no terminal encerra o backend.

### Comandos de teste

Para a análise de vendas RF0055/RNF0043, execute a API e o roteiro Selenium separadamente
(PostgreSQL/Testcontainers e Chrome). A medição RNF0011 não é critério desta rodada:

```powershell
cd backend
$env:DOCKER_HOST = 'npipe:////./pipe/dockerDesktopLinuxEngine'
.\mvnw.cmd '-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy' '-Dtest=AnaliseVendasApiTest' test
.\mvnw.cmd '-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy' test-compile failsafe:integration-test failsafe:verify '-Dit.test=AnaliseVendasIT' '-Dselenium.headless=true'
```

Os dados persistentes de demonstração ficam na migração `V17__massa_analise_vendas_demonstracao.sql`,
com meses de agosto a novembro, categorias FACE/SKINCARE e pedidos ENTREGUE, APROVADA,
REPROVADA e TROCADO. Os cenários Selenium usam compras geradas pelo fluxo de venda com
relógio controlado. Para apresentar no navegador, use:

```powershell
cd backend
$env:DOCKER_HOST = 'npipe:////./pipe/dockerDesktopLinuxEngine'
.\mvnw.cmd '-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy' test-compile failsafe:integration-test failsafe:verify '-Dit.test=AnaliseVendasIT' '-Dselenium.headless=false'
```

O teste `AnaliseVendasIT.RF0055_RNF0043_roteiroSeteCenariosDoGrafico` demonstra:
uma categoria; comparação de categorias; gráfico de linhas em reais por mês; alteração
do período; exclusão de compra não entregue; inclusão após a transição para ENTREGUE; e
acesso permitido ao administrador/negado ao cliente. A permanência de uma venda após
`TROCADO` é verificada pela API em
`AnaliseVendasApiTest.RN0074_apenasPedidosHistoricamenteEntreguesEntramNoCalculo`.

Para a análise RF0055, o aceite local passou a ser **até 2.000 ms por resposta HTTP**. O DRS ainda descreve RNF0011 como até 1.000 ms; não tratar o limite local como alteração do DRS. Os testes de desempenho das demais consultas continuam com seus limites próprios.

Verificação dirigida em 26/10/2026: `AnaliseVendasApiTest` (3), `MigrationPersistenceTest.RF0055_RNF0011_V12_indiceEmBancoNovoEExistente` (1) e `AnaliseVendasPerformanceTest` (1) aprovados em PostgreSQL/Testcontainers. Após ajustar a meta local para 2 segundos, a medição foi repetida com 1.000 pedidos: as 30 amostras HTTP tiveram máximo de **515,63 ms** e média de **77,32 ms** após 15 aquecimentos, conforme o CSV gerado. `AnaliseVendasIT` passou em Chrome headless (um teste com o roteiro de sete cenários). Esses resultados são dirigidos ao incremento; a suíte completa do projeto não foi reexecutada nesta verificação.

Verificação completa em Chrome headless, com relatórios e matriz:

```powershell
cd backend
.\testar-crud.ps1
```

Apresentação com Chrome visível:

```powershell
cd backend
.\testar-crud.ps1 -Visivel
```

O script executa `clean verify`; portanto, testes unitários/de integração rodam pelo Surefire e os grupos `ClienteCrudIT`, `ClientePerfilIT`, `ProdutosCrudIT` e `VendasLojaIT` rodam pelo Failsafe. Não substitua PostgreSQL por H2 quando um teste falhar por falta de Docker.

Para validar somente a jornada do cliente escolhido no perfil:

```powershell
cd backend
.\mvnw.cmd clean test-compile failsafe:integration-test failsafe:verify "-Dit.test=ClientePerfilIT" "-Dselenium.headless=true"
```

`ClientePerfilIT` cobre a seleção de cliente ativo, edição dos dados pessoais, troca isolada de senha, manutenção de endereço e cadastro de cartão mascarado, além das rejeições de dados pessoais, senha, endereço e cartão inválidos. Os oito cenários conferem a resposta visual e a persistência/auditoria no PostgreSQL de Testcontainers.

Para a demonstração da Gestão de Vendas, os testes funcionais Selenium ficam em `VendasLojaIT` e percorrem a jornada visual principal: catálogo `/`, sacola `/sacola`, checkout `/checkout/endereco` e confirmação `/checkout/confirmacao/:id`. Eles cobrem o roteiro mínimo do enunciado: carrinho com mais de um item e alteração de quantidade (RF0031/RF0032/RN0031), compra com endereço e cartão já cadastrados, compra com novo endereço e cartão incorporados ao perfil (RF0035/RF0036), pagamento com dois cartões respeitando o mínimo (RN0034), cartão abaixo de R$ 10,00 combinado com cupom de troca ou promocional (RN0035), cupons que superam a compra gerando cupom de troco (RN0036) e pedido finalizado com resultado automático APROVADA/REPROVADA após EM PROCESSAMENTO no histórico (RF0038/RN0038). As regras de pagamento também são cobertas em nível de API por `VendaApiTest` e `CicloVendaApiTest` (Surefire).

Na apresentação do RF0034, explique o critério de frete adotado: base de R$ 15,00 para o Sudeste, R$ 20,00 para o Sul e R$ 30,00 para os demais estados, acrescida de R$ 2,00 por unidade; pedidos com subtotal a partir de R$ 300,00 têm frete grátis. Essa fórmula é uma decisão do projeto porque o DRS exige o cálculo, mas não define seus valores.

```powershell
cd backend
.\mvnw.cmd clean test-compile failsafe:integration-test failsafe:verify "-Dit.test=VendasLojaIT" "-Dselenium.headless=true"
```

## Verificações registradas

Em 12/10/2026, na verificação dirigida aos casos CT026, CT032, CT035, CT038, CT039, CT041, CT042 e CT053:

- os oito novos casos Selenium foram aprovados no frontend existente;
- `ProdutosCrudIT`: cinco cenários aprovados, após repetir a classe por uma falha inicial de abertura de sessão do Chrome em um cenário antigo;
- `VendasLojaIT`: 15 cenários aprovados;
- `VendaApiTest`: 26 cenários aprovados, incluindo quatro verificações novas de endereço no resumo de frete;
- 46 cenários distintos aprovados nas três classes, com PostgreSQL 17.11 via Testcontainers e Chrome 154 headless;
- compilação e `git diff --check` concluídos sem erros;
- resultados dos oito CTs em `backend/target/evidencias/casos-plano.html`, com links para as capturas e relatórios XML.

Essa execução foi dirigida a produtos e vendas, não uma nova execução completa de todas as classes. A relação dos CTs com os métodos e o comando para executar somente os oito casos estão em `docs/crud-admin/CASOS-DE-TESTE.md`. CT041 e CT042 passam a ser classificados como sistema / funcional nesta automação Selenium.

Em 05/10/2026, após a integração da Gestão de Vendas:

- 83 cenários Selenium aprovados: 63 de clientes, 8 de perfil, 4 de produtos e 8 de vendas;
- 56 testes de apoio aprovados;
- total de 139 testes, sem falhas, erros ou ignorados;
- PostgreSQL 17.11 e oito migrações Flyway;
- RNF0011 com massa de 1.000 clientes: máximo de 936,63 ms na listagem, 271,39 ms no filtro combinado e 104,16 ms na busca por código;
- RNF0011 nas consultas de vendas, após carregamento em lote das coleções do pedido: máximo de 79,33 ms no carrinho, 34,83 ms nos cupons, 259,85 ms na lista de pedidos e 47,34 ms no detalhe;
- execução Selenium headless em Chrome 154.

Esses números descrevem aquela execução. Após qualquer mudança, use os relatórios novos em vez de repetir os valores como prova atual.

## Evidências geradas

| Artefato | Local |
| --- | --- |
| Matriz requisito → teste → resultado | `backend/target/evidencias/matriz.html` |
| Medições do RNF0011 | `backend/target/evidencias/performance.csv` |
| Relatório de testes de apoio | `backend/target/reports/surefire.html` |
| Relatório Selenium | `backend/target/reports/failsafe.html` |
| Capturas em falhas | `backend/target/screenshots/` |

`backend/target` é gerado e não deve ser versionado. Testes de apresentação devem manter os identificadores RF/RN/RNF nos nomes. Testes puramente arquiteturais ou de infraestrutura podem ser classificados como apoio para não fingir vínculo com uma regra do DRS.

## Verificação proporcional à mudança

- Java de domínio/service: teste unitário ou de integração afetado e, se alterar comportamento visível, Selenium correspondente.
- Controller/DTO/erros: `ClienteApiTest` e Selenium do fluxo.
- Migração/JPA: `MigrationPersistenceTest` e testes PostgreSQL relevantes.
- Frontend administrativo: teste JavaScript aplicável e Selenium.
- Ranking: `PoliticaRankingPorComprasTest`, integridade e cenários de faixa no navegador.
- UML: execute `docs/dvp-uml-2026/renderizar.ps1` e verifique `validacao.json`; isso não requer Docker.

Não execute repetidamente a suíte completa depois que ela passou, a menos que outra alteração relevante tenha sido feita.


## Operação do ciclo completo de vendas

Reservas: `aura.vendas.prazo-reserva=PT20M`, `aura.vendas.intervalo-job-ms=1000`, `aura.vendas.agendamento-ativo=true`. Testes desativam o job e injetam Clock controlado; chamam o processamento diretamente sem esperar minutos reais. Operadora usa APROVADO, REPROVADO ou FALHA; não há cobrança nem login.

Os detalhes de perfil e as páginas `/admin/pedidos`, `/admin/pedidos/:id`, `/admin/trocas` usam PostgreSQL. Para demonstração: comprar (validação automática), conferir o estado no detalhe administrativo, despachar, confirmar entrega, solicitar troca no perfil, autorizar/receber na administração e usar o cupom no checkout seguinte. Não alterar o status diretamente no banco para demonstrar esse fluxo.

Com a V10, a validação ocorre automaticamente no checkout: para demonstração, escolha o cartão final 1111 para aprovação ou o final 2222 para reprovação, sem editar o banco. O painel administrativo começa no despacho de pedidos aprovados; o recebimento de troca exige escolha explícita de retorno ao estoque desde a revisão RF0044 de 01/12/2026. Após mudanças, verifique a suíte e os relatórios atuais antes de declarar os cenários aprovados; resultados históricos acima não validam a V10.

Quando o Docker CLI funcionar mas Testcontainers falhar no pipe padrão, confira `docker context inspect desktop-linux`. Neste ambiente o motor Linux usa `npipe:////./pipe/dockerDesktopLinuxEngine`. A verificação pode ser executada no PowerShell com:

```powershell
$env:DOCKER_HOST = 'npipe:////./pipe/dockerDesktopLinuxEngine'
.\mvnw.cmd '-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy' verify
```

Isso muda somente a conexão do comando, sem reset de fábrica, remoção de volumes ou troca de PostgreSQL por H2. Não execute duas compilações Maven simultaneamente no mesmo `target`: a recompilação pode remover classes enquanto o outro processo testa.

Revisões acadêmicas: `docs/revisao-vendas/UC_Gestao_de_Vendas_Revisado.docx` e `DVP_Incremento_Vendas.docx`, renderizados e conferidos. A reestimativa por IDs da planilha está em `REESTIMATIVA-VENDAS.md`. As fontes originais permanecem como referências históricas; a nova revisão prevalece para este incremento. Confirmação do professor e aceitação manual do grupo são pendências externas.

## Resultado consolidado do incremento — 12/10/2026

Os últimos relatórios por suíte registram 84 testes backend: 82 aprovados e dois testes de desempenho reprovados, sem erros ou ignorados. Os 99 cenários Selenium estão aprovados (63 clientes, oito perfil, cinco produtos e 23 vendas). Os testes do frontend também passaram. São resultados acumulados por suíte, incluindo reexecuções dirigidas, não uma única execução simultânea de todas as classes.

RNF0011 permanece pendente: máximos de 1.646,51 ms em consultas de clientes e 1.027,18 ms em vendas, acima do limite de 1.000 ms. O usuário autorizou manter o desempenho atual e adiar a otimização. O limite dos testes não foi relaxado; não declarar a suíte completa como aprovada.

O registro dos cartões concluídos e pendentes está em `KANBAN-VENDAS.md`. Aceitação manual e comunicação das ambiguidades ao professor continuam pendentes.

## Clique no fluxo de troca — 19/10/2026

A execução de apresentação teve 23 cenários Selenium, com 22 aprovados e um erro `ElementClickIntercepted` no botão Solicitar troca (CT058/CT059). A captura mostra o formulário abaixo da área visível; as ações desse fluxo usavam clique direto. `VendasLojaIT` passou a reutilizar `InteracaoNavegador`, que centraliza o elemento, aguarda que esteja habilitado e desobstruído e executa um clique nativo do WebDriver. As asserções de negócio foram preservadas.

Para repetir somente o cenário de troca, a partir de `backend`, com Docker ativo:

```powershell
$env:DOCKER_HOST = 'npipe:////./pipe/dockerDesktopLinuxEngine'
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=VendasLojaIT#*CT058*" "-Dselenium.headless=false" "-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy"
```

O relatório da execução original com erro foi preservado em `backend/target/evidencias/reteste-clique-troca-2026-10-19/execucao-original-com-erro.xml`. A execução dirigida não substitui uma nova execução completa da suíte.

Reteste dirigido em 19/10/2026, Chrome 155 visível e PostgreSQL/Testcontainers: CT058/CT059 aprovado (um método, zero falhas, zero erros, zero ignorados), BUILD SUCCESS. Tempo total: 3 min 22 s. Incluiu compras, aprovação, despacho, entrega, troca parcial com reentrada, uso do cupom em nova compra e troca integral sem reentrada. Evidência: backend/target/evidencias/reteste-clique-troca-2026-10-19/reteste-aprovado.xml.


### RNF0044 — massa ampliada em 22/11/2026

`preparar_demo.py` inclui oito produtos adicionais: quatro FACE/SKINCARE para Ana e quatro LABIOS/MAQUIAGEM para Bia. As compras sao ficticias e usam o checkout com operadora simulada, sem retroagir datas. O exportador corrige a leitura das datas de feedback (`criada_em`) em conjunto com compras (`criado_em`). `test_RNF0044_exporta_compras_e_feedback_com_datas_distintas` verifica exportacao final com votos positivos e negativos revisados e integridade do manifesto.

## Dashboard e precificação — validação em 01/12/2026

Implementados REV-01/02/03/04/07/09. Testes com Java 21, PostgreSQL 17.11 via Testcontainers
e Chrome 158 headless. Sem alteração de migrações anteriores; V18 testada em banco novo e
na atualização de base existente. Não foi aplicada manualmente ao banco de demonstração.
Flyway aplica V18 na próxima inicialização do backend atualizado.

Resultados consolidados das execuções dirigidas (não representam a suíte inteira do projeto):

- `npm test`: verificações de sintaxe e suítes anteriores aprovadas, mais três testes de análise/CSV.
- 33 testes backend distintos aprovados: MigrationPersistenceTest (5), MaiorCustoMigrationTest (1),
  AnaliseVendasPerformanceTest (1), EntradaEstoqueApiTest (3), PrecificacaoDrsApiTest (3),
  ProdutoApiTest (14) e AnaliseVendasApiTest (6).
- 10 cenários Selenium aprovados por suíte: ProdutosCrudIT (9) e AnaliseVendasIT (1).
  A primeira execução do dashboard teve ElementClickIntercepted no botão CSV perto do limite
  da janela. O teste passou a usar InteracaoNavegador (centralização e clique nativo); reteste
  aprovado, preservando as verificações de negócio. Produtos não precisaram de reteste.
- Análise com 1.000 pedidos, 15 aquecimentos e 30 medições: máximo 58,415 ms e média
  34,600 ms. É evidência dessa carga local; não garantia universal de RNF0011.
- CSV baixado pelo navegador comparado à tabela; cores computadas das linhas conferidas com
  pontos/legenda e filtro de categoria. Captura `backend/target/screenshots/dashboard-drs.png`
  inspecionada visualmente.
- Maior custo e autorização: custo descendente não reduz base; estoque zero mantém histórico;
  mínimo desatualizado exige nova confirmação; cancelamento não grava; confirmação audita;
  edição descritiva e migração preservam preços; nova entrada recalcula pelo maior custo.

Evidências geradas: `backend/target/revisao-backend.log`, `revisao-integrada.log`,
`reteste-dashboard.log`, relatórios Surefire/Failsafe e
`backend/target/evidencias/performance-analise-vendas.csv`.

Comandos dirigidos, a partir de `backend`, com Docker ativo:

```powershell
$env:DOCKER_HOST = 'npipe:////./pipe/dockerDesktopLinuxEngine'
.\mvnw.cmd '-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy' '-Dtest=AnaliseVendasApiTest,EntradaEstoqueApiTest,PrecificacaoDrsApiTest,ProdutoApiTest,MigrationPersistenceTest' test
.\mvnw.cmd '-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy' '-Dtest=MaiorCustoMigrationTest,AnaliseVendasApiTest,AnaliseVendasPerformanceTest' '-Dit.test=AnaliseVendasIT,ProdutosCrudIT' test failsafe:integration-test failsafe:verify
# Reteste após ajuste do clique no cenário de exportação:
.\mvnw.cmd '-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy' '-Dit.test=AnaliseVendasIT' test-compile failsafe:integration-test failsafe:verify
```

## RF0044 — validação em 01/12/2026

Recebimento de troca exige escolha Sim/Não de retorno ao estoque. RN0050 permanece parcial,
sem fornecedor nesta entrega, por decisão do usuário. Não há migração: o campo já existia.

Verificação dirigida aprovada: `npm test`; 27 testes em `CicloVendaApiTest`; cenário Selenium
`VendasLojaIT#*CT058*` (CT058/CT059), com troca parcial retornando ao estoque, uso do cupom e
troca integral sem reentrada. Ambos encerram em TROCADO e geram cupom único. API verifica
campo ausente/nulo, repetição idempotente, conflito 409 para decisão oposta e auditoria.
PostgreSQL/Testcontainers e Chrome headless; BUILD SUCCESS. Evidência: `backend/target/rf0044.log`
e relatórios Surefire/Failsafe. Não equivale a nova execução integral de todas as suítes.

Comando, a partir da raiz:

```powershell
$env:DOCKER_HOST = 'npipe:////./pipe/dockerDesktopLinuxEngine'
./backend/mvnw.cmd -f backend/pom.xml '-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy' '-Dtest=CicloVendaApiTest' '-Dit.test=VendasLojaIT#*CT058*' test failsafe:integration-test failsafe:verify
```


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


### Resultado da preparação — 02/12/2026

- `npm test` e compilação Java/testes aprovados.
- 35 testes de API aprovados: VendaApiTest (28), AnaliseVendasApiTest (7).
- CargaEntregaTest (1) aprovado após corrigir imagem obrigatória na carga; verifica
  idempotência, preservação de estoque/crédito usado e valores do gráfico.
- Suíte Selenium completa: 108 execuções, zero falhas/erros/ignorados:
  ClienteCrudIT (63), ClientePerfilIT (8), ProdutosCrudIT (9), VendasLojaIT (26),
  AnaliseVendasIT (1) e ConsultoraIT (1). Chrome 158 headless, PostgreSQL 17.11/Testcontainers.
- Docker inicialmente indisponível; recuperado sem remoção de volumes. O erro inicial de
  infraestrutura não foi tratado como falha de regra de negócio.
- Backend atualizado iniciado em 4200; Flyway aplicou a V18 anteriormente pendente.
  Carga explícita aplicada duas vezes: cinco produtos PRD-000016 a PRD-000020,
  dez pedidos históricos sem duplicação, cupom de ensaio CUP-000009 (R$ 50) para Marina ID 1.
  Para o cliente novo do vídeo, repetir a carga com o ID desse cadastro; não reutilizar
  o cliente de ensaio como se tivesse sido cadastrado na gravação.
- Consulta HTTP real de 10/11/2025 a 15/03/2026 confirmou as séries FACE/SKINCARE.
  Captura atual do dashboard inspecionada. Integração remota da IA não foi revalidada.

Evidências: `backend/target/entrega-api.log`, `entrega-integrada.log`,
`entrega-compilacao.log`, relatórios Surefire/Failsafe e
`backend/target/evidencias/entrega-final/grafico-banco-demonstracao.json`.
Os 36 testes dirigidos de backend são consolidados de execuções distintas; não representam
execução de todas as classes de teste backend. A suíte Selenium foi executada integralmente.
