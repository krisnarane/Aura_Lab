# Preparação da entrega final

Carga explícita de demonstração, executada após as migrações existentes (até V18).
Não é necessária uma nova migração: não houve mudança de esquema. Não editar V1–V18.

## Antes da gravação

Na raiz do projeto, com Docker Desktop e Java 21:

```powershell
docker compose up -d
cd backend
.\mvnw.cmd spring-boot:run
```

Se usar a IA, carregue `tools/ia/carregar-ambiente.ps1` no terminal antes de iniciar o backend.
Em outro terminal na raiz, depois da inicialização/Flyway:

```powershell
.\tools\entrega\preparar.ps1
```

A carga cria cinco produtos da marca **Aura Entrega** e dez pedidos históricos fictícios
para a cliente demonstrativa CLI-000001, entre 10/11/2025 e 15/03/2026. Os pedidos são
marcados como legados, com origem no apelido `CARGA_ENTREGA_FINAL_2026`: não simulam
uma cobrança real nem alteram o estoque atual. Repetir a carga não duplica registros,
não repõe estoque vendido e não muda preços ou situações já editados.

## Cupom do cliente novo

Cadastre o cliente pela interface, anote o ID numérico e execute, por exemplo:

```powershell
.\tools\entrega\preparar.ps1 -ClienteId 7
```

Substitua 7 pelo ID REAL. O ID é o número usado nas requisições `/api/v1/clientes/7`,
não o texto `CLI-000007`. O comando rejeita cliente inexistente/inativo e cria um único
crédito de R$ 50 com origem `ENTREGA_FINAL_2026_CREDITO_INICIAL`, auditado como carga.
Repetir não reativa cupom utilizado/reservado. Para novo ensaio, use outro cliente.
O script não cadastra cartões: cadastre três cartões fictícios distintos pela interface.

O enunciado exige cliente novo no vídeo e cupom prévio, mas permite carga como origem.
A sequência tecnicamente consistente é cadastrar o cliente, vincular o crédito e mostrar
sua origem no vídeo, sem fingir que nasceu de uma troca. Se for obrigatório que o crédito
exista antes de toda gravação, essa sequência precisa ser alinhada com o professor.
Nenhum cliente comum recebe cupons automaticamente.

## Compra e troca sugeridas

| Produto | Quantidade | Preço inicial | Subtotal |
| --- | ---: | ---: | ---: |
| Entrega A - Creme hidratante | 4 | 50 | 200 |
| Entrega B - Serum facial | 2 | 60 | 120 |
| Entrega C - Protetor solar | 1 | 70 | 70 |
| Entrega D - Batom | 1 | 30 | 30 |
| Entrega E - Gel de limpeza | 1 | 40 | 40 |

Total inicial R$ 460; frete grátis pela regra atual. Cupom R$ 50, saldo R$ 410.
Tentativa inválida: cartões R$ 5 + R$ 150 + R$ 255. Corrija para R$ 100 + R$ 150 + R$ 160.
A exceção RN0035 permanece somente para um único cartão quitando o saldo após cupons.
Confirme os preços no resumo antes de pagar: a carga não desfaz alterações posteriores.

Despache, entregue e troque uma unidade de A. Receba a troca e mostre o cupom de R$ 50.
Na segunda compra, uma unidade de B (R$ 60), com frete SP de R$ 17, resulta em R$ 27
no cartão após o crédito. Esses valores pressupõem preços iniciais e endereço em SP.

## Gráfico

Selecione 10/11/2025 a 15/03/2026, categorias FACE e SKINCARE.
Valores exclusivos desta carga (outras vendas existentes podem aumentar o resultado):

| Mês | FACE | SKINCARE |
| --- | ---: | ---: |
| 11/2025 | 100 | 60 |
| 12/2025 | 150 | 120 |
| 01/2026 | 50 | 240 |
| 02/2026 | 200 | 180 |
| 03/2026 | 100 | 300 |

Datas são inclusivas no fuso America/Sao_Paulo; o agrupamento continua mensal.
O CSV preserva as datas exatas. Intervalos que abrangem mais de 24 meses civis são recusados.

## Testes dirigidos

### Gravação dos 64 cenários

Na raiz do projeto, execute `./tools/entrega/gravar-testes.ps1`. O script abre o Chrome
e aguarda Enter antes de cada cenário; digite S para encerrar. Docker Desktop, Java 21
e Chrome devem estar disponíveis. Os testes usam PostgreSQL descartável via Testcontainers.

Para executar somente o cenário 64:

```powershell
.\tools\entrega\gravar-testes.ps1 -Inicio 64 -Fim 64
```

O arquivo `cenarios.json` mantém a ordem dos cenários 1–63 e acrescenta o cenário 64,
`RN0034_RN0035_entregaTresCartoesECupom`: três cartões com cupom, bloqueio de parcela
abaixo de R$ 10 e aprovação após correção. `-Inicio` e `-Fim` permitem retomar um intervalo.
O projeto é localizado a partir do diretório do script; `-Projeto` permite indicar outra cópia.
Logs, XML e resumos HTML/CSV ficam em `backend/target/gravacao-testes-*`, fora do Git.
O script registra falhas como REVISAR; não pressupõe aprovação da suíte.

### Execução direta pelo Maven

```powershell
cd backend
$env:DOCKER_HOST = 'npipe:////./pipe/dockerDesktopLinuxEngine'
.\mvnw.cmd '-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy' '-Dtest=VendaApiTest,AnaliseVendasApiTest,CargaEntregaTest' test
.\mvnw.cmd '-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy' '-Dit.test=VendasLojaIT,AnaliseVendasIT' '-Dselenium.headless=false' test-compile failsafe:integration-test failsafe:verify
```

`CargaEntregaTest` usa PostgreSQL descartável e verifica idempotência, preservação de
estoque e de crédito utilizado. Não aplica carga ao banco de demonstração.


## Preparação aplicada neste computador em 02/12/2026

Carga aplicada e consulta real conferida. Produtos PRD-000016–PRD-000020; cupom de ensaio
CUP-000009, R$ 50, para Marina (ID 1). Esse crédito é para ensaiar. O cliente novo do vídeo
recebe seu próprio cupom pelo comando com `-ClienteId`. Não é necessário repetir a carga
para os produtos/gráfico antes de cada gravação.

Verificação: 35 testes API e um teste de carga aprovados; 108 execuções Selenium aprovadas;
frontend aprovado. Consulte `docs/ai/OPERACAO-E-TESTES.md` para os relatórios e limites.
