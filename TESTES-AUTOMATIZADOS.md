# Testes automatizados — Aura Lab

Inventário resumido do código disponível em **01/12/2026**, incluindo alterações locais. Cada linha descreve uma suíte (classe ou arquivo) e os cenários que ela verifica. Testes parametrizados executam o mesmo cenário com diferentes dados.

Este documento descreve os testes existentes; as suítes não foram executadas para produzir este inventário. A existência de um teste não significa que sua execução atual esteja aprovada.

## 1. Backend — clientes

Arquivos em `backend/src/test/java/br/com/auralab/clientes/`.

| Suíte | O que verifica, resumidamente |
| --- | --- |
| `ClienteApiTest` | Cadastro com código, endereço e senha em hash; recusa de senha fraca; filtros combinados; inativação preservando cadastro; respostas de erro e associação de dados. RF0021/RF0023/RF0024, RN0026, RNF0031/RNF0033. |
| `ClienteIntegridadeTest` | Desfaz operações quando a auditoria falha; protege senha e dados sensíveis de cartão; testa cadastros e preferência de cartão concorrentes; valida associação de endereços e impede contagem duplicada no ranking. RF0021/RF0026/RF0027, RN0027, RNF0012/RNF0033. |
| `domain/PoliticaRankingPorComprasTest` | Confere as faixas de ranking para diferentes valores acumulados de compras. RN0027. |

## 2. Backend — produtos, estoque e preços

Arquivos em `backend/src/test/java/br/com/auralab/produtos/`.

| Suíte | O que verifica, resumidamente |
| --- | --- |
| `ProdutoApiTest` | Cadastro com código único, edição, múltiplas categorias e filtros; ativação/inativação com categoria, justificativa e auditoria; rejeição de entradas inválidas e produto inexistente; estoque não inferior à reserva; preservação do preço histórico do pedido; edição sem mudar situação ou republicar inativo. RF0011/RF0012/RF0014–RF0016, RN0012/RN0015/RN0017, RNF0012/RNF0021. |
| `EntradaEstoqueApiTest` | Entrada soma estoque, calcula preço, registra histórico e auditoria; quantidade/custo inválidos ou campos ausentes não alteram dados; produto inexistente retorna erro. RF0051/RF0052, RN0061/RN0062, RNF0012/RNF0064. |
| `GrupoPrecificacaoTest` | Cálculo do preço pela margem do grupo, arredondamento de centavos e valores zero. RF0052. |
| `PrecificacaoDrsApiTest` | Mantém o maior custo após entrada mais barata ou estoque zerado; atualiza com custo maior; exige autorização para preço abaixo da margem, revalida mínimo alterado e audita; verifica limites, troca de grupo e produto sem custo. RN0051/RN0014/RNF0012. |
| `InativacaoAutomaticaApiTest` | Inativa somente produtos elegíveis, registra ator SISTEMA e não repete a operação; preserva produtos com estoque, preço alto ou venda anterior. RF0013/RN0016. |

## 3. Backend — vendas, pagamentos e trocas

Arquivos em `backend/src/test/java/br/com/auralab/vendas/`.

| Suíte | O que verifica, resumidamente |
| --- | --- |
| `VendaApiTest` | Inclusão, alteração e remoção no carrinho com limite de estoque; endereço obrigatório para frete; compra com endereço/cartão existentes ou novos; inclusão opcional de endereço no perfil; validação de cartões e endereços; divisão de pagamento, mínimo por cartão, cupom promocional, cupons de troca, troco e cupons desnecessários; auditoria do carrinho. RF0031–RF0038, RN0023–RN0025/RN0031/RN0033–RN0036, RNF0012. |
| `CicloVendaApiTest` | Aprovação/reprovação automática, despacho e entrega; reserva, aviso, renovação e expiração com relógio controlado; ajuste do carrinho por estoque; trocas parciais/integrais, autorização, reentrada e crédito; concorrência pela última unidade ou mesmo cupom; revalidação de cupons; repetição segura de checkout; rollback de auditoria; histórico/ranking e migração de carrinhos antigos. RF0025/RF0037–RF0045/RF0053/RF0054, RN0027/RN0028/RN0031/RN0032/RN0037–RN0046, RNF0012/RNF0042. |
| `RegrasCicloVendaTest` | Rateio de descontos por unidade preservando centavos históricos e rejeição de transições incompatíveis entre situações de pedido/troca. RF0045, RN0039–RN0041. |
| `MotivoReprovacaoTest` | Seleção do motivo de reprovação: ausência de violação, causa única, prioridade da reserva expirada, causas estruturais, cupom e cartão; falha técnica tem prioridade sobre recusa simples; resultado independe da ordem de detecção. RF0039, RN0037–RN0040. |
| `AnaliseVendasApiTest` | Totais mensais, meses sem vendas, períodos e rateio entre categorias com frete/centavos; inclui estados atuais APROVADA, EM_TRANSPORTE e ENTREGUE e exclui reprovação/trocas; valida intervalo de 1 a 24 meses, datas, categorias e perfil. RF0055, RN0072–RN0074, RNF0043. |

## 4. Backend — inteligência artificial

Arquivo em `backend/src/test/java/br/com/auralab/ia/`.

| Suíte | O que verifica, resumidamente |
| --- | --- |
| `IaApiTest` | Persistência e validação de preferências; conversa, avaliação e isolamento entre clientes; falha externa sem resposta falsa; contexto formado somente pelas compras aprovadas e preferências do cliente. RNF0044. |

O gerador de respostas é simulado nos testes: eles não comprovam uma conexão real com o Google Cloud.

## 5. Backend — arquitetura, migrações e desempenho

Arquivos em `backend/src/test/java/br/com/auralab/`.

| Suíte | O que verifica, resumidamente |
| --- | --- |
| `ArquiteturaTest` | Usa ArchUnit para impedir acesso direto de controllers e mappers aos repositories. |
| `MigrationPersistenceTest` | Migra bancos novos e existentes; confere grupo de precificação e índice de análise; preserva produtos demonstrativos, dados de clientes e situação/motivos de produtos após reinício; mantém pedido/cupom legados sem inventar aprovação. RF0011/RF0038/RF0055, RN0012/RN0074, RNF0011/RNF0013. |
| `MaiorCustoMigrationTest` | Migração reconcilia o maior custo histórico, preserva preços, entradas e pedidos e registra auditoria de correção com ator SISTEMA. RN0051/RNF0012. |
| `ConsultaPerformanceTest` | Mede consultas de clientes com massa de 1.000 clientes e consultas de vendas, incluindo carrinho, cupons, pedidos e notificações; exige respostas em até 1 segundo e gera medições. RNF0011. |
| `AnaliseVendasPerformanceTest` | Mede análise de vendas com 1.000 pedidos e exige resposta HTTP em até 2 segundos, conforme meta local. RF0055/RNF0011. O limite local não altera o limite de 1 segundo descrito no DRS. |

Integrações e migrações utilizam PostgreSQL real via Testcontainers. Os testes unitários de regras puras não precisam de banco.

## 6. Interface — Selenium no navegador

Arquivos em `backend/src/test/java/br/com/auralab/e2e/`. Exercitam as telas com Chrome e conferem resultados no PostgreSQL de testes.

| Suíte | O que verifica, resumidamente |
| --- | --- |
| `ClienteCrudIT` | Cadastro persistente, códigos e obrigatórios; formatos, duplicidades e nascimento futuro; filtros isolados/combinados, situação e responsividade; edição com auditoria e preservação de vínculos; cancelar/confirmar/repetir inativação; endereços e mínimos de cobrança/entrega; cartões, máscara, preferência e bandeira retirada; força/confirmacão e troca isolada de senha; histórico e ranking. RF0021–RF0028 e regras associadas. |
| `ClientePerfilIT` | Oito cenários: seleção de cliente ativo e edição de dados; troca de senha sem exposição de hash; rejeição de dados pessoais inválidos; rejeição de senha fraca/divergente; inclusão/edição de endereço; endereço inválido; cadastro de cartão mascarado; cartão inválido. RF0022/RF0026–RF0028, RN0023–RN0025, RNF0012/RNF0031–RNF0034. |
| `ProdutosCrudIT` | Cadastro com código/grupo; entrada de estoque e filtros; ativação/inativação com motivo e auditoria; cancelar, confirmar e repetir ativação; justificativa obrigatória, incluindo CT026; confirmação de preço abaixo da margem com cancelamento, invalidação e autorização. RF0011/RF0012/RF0015/RF0016/RF0051/RF0052, RN0014/RN0015/RN0017. |
| `VendasLojaIT` | Jornada catálogo → sacola → checkout → pedido; vários itens e quantidades; estoque insuficiente; endereços/cartões novos e existentes; dois cartões, mínimos, promoções e cupons/troco; bloqueios de quantidade zero, carrinho vazio, item esgotado e endereço ausente; recálculo de frete; aprovação/reprovação, despacho/entrega, expiração, trocas parciais/integrais e sincronização da sacola. Inclui CT032/CT035/CT038/CT039/CT041/CT042/CT053 e CT055–CT061. |
| `AnaliseVendasIT` | Jornada de análise com seleção/comparação de categorias, períodos, gráfico mensal e perfil permitido; estados de venda contabilizados; cores consistentes entre linhas/pontos e filtros; limites de meses; exportação CSV real comparada à tabela e disponibilidade do botão. RF0055/RF0058, RN0072/RN0074, RNF0043/RNF0045. |
| `ConsultoraIT` | Cliente conversa com a consultora, avalia a resposta e reabre o voto persistido. RNF0044. |

## 7. Frontend — JavaScript

Arquivos em `frontend/tests/`. Os adapters HTTP usam respostas simuladas.

| Arquivo | O que verifica, resumidamente |
| --- | --- |
| `clientes-api.test.mjs` | Falha de rede, mensagens de erro por campo, filtros preservados na URL e resposta sem conteúdo na alteração de senha. |
| `produtos-api.test.mjs` | Falha de rede e conflitos; filtros; método, rota e corpo de ativação/edição; categorias, grupos de precificação, consulta/registro de entradas e inativação automática. |
| `consultora-api.test.mjs` | Rotas de conversa nova/existente, envio de avaliação negativa com motivo e tratamento da indisponibilidade da IA. RNF0044. |
| `analise-vendas.test.mjs` | Três testes: meses completos/bissextos e limites do período; cores estáveis por categoria; CSV com zeros, centavos, acentos, escape de aspas e proteção contra texto interpretado como fórmula. RN0072/RNF0043/RF0058. |
| `store.test.mjs` | Estado demonstrativo em localStorage; cadastro/edição/inativação de clientes, endereços/cartões e filtros; edição de produto; carrinho; checkout com descontos, créditos e cartão; evolução/cancelamento de pedido, estoque e troca com cupom; conteúdo das telas, catálogo, análise demonstrativa e cabeçalho integrado. Valida o protótipo, não a persistência real da API. |

Além desses arquivos, `npm test` executa `node --check` nos módulos listados em `frontend/package.json`, verificando erros de sintaxe JavaScript.

## 8. Ferramentas de IA — Python

Arquivo `tools/ia/test_pipeline.py`, com banco e serviços Google simulados.

| Teste | O que verifica, resumidamente |
| --- | --- |
| `test_RNF0044_exporta_compras_e_feedback_com_datas_distintas` | Exporta compras e votos com nomes diferentes de campo de data; confere quantidades, período, exemplos de treino e integridade do manifesto. |
| `test_ativa_job_regional_com_endpoint_multirregional` | Ativa job regional usando endpoint de outra região e registra o endpoint correto no banco simulado. |
| `test_ativa_job_gemini_31_com_base_registrada` | Registra corretamente o modelo base Gemini 3.1 retornado pelo job ao ativar a versão. |

## 9. Como executar

Na raiz do projeto, em PowerShell:

```powershell
# Backend completo, incluindo Selenium: Java 21, Docker e Chrome disponíveis.
cd backend
.\testar-crud.ps1
# Para acompanhar o navegador: .\testar-crud.ps1 -Visivel

# Somente uma suíte de backend (exemplo).
.\mvnw.cmd test "-Dtest=ClienteApiTest"

# Somente uma suíte Selenium (exemplo).
.\mvnw.cmd test-compile failsafe:integration-test failsafe:verify "-Dit.test=ClienteCrudIT" "-Dselenium.headless=true"

# Frontend: Node.js disponível.
cd ../frontend
npm test

# Pipeline de IA: Python com as dependências de tools/ia/pipeline.py instaladas.
cd ..
python -m unittest discover -s tools/ia -p "test_*.py"
```

Os testes Java são executados pelo Maven (Surefire e Failsafe). Os testes JavaScript e Python têm comandos próprios; não assumir que rodar somente Maven também os executa.

`PostgresTest`, `TempoVendaTeste` e os arquivos de `e2e/pages/` são infraestrutura de apoio (banco, relógio e interação com telas), não suítes adicionais de cenários. `backend/testar-crud.ps1` é o executor da suíte e da geração de evidências.

Para comandos por requisito e detalhes operacionais, consulte [Casos de teste](docs/crud-admin/CASOS-DE-TESTE.md) e [Operação e testes](docs/ai/OPERACAO-E-TESTES.md). Relatórios e capturas são gerados em `backend/target/`.
