param(
  [ValidateRange(1,64)][int]$Inicio = 1,
  [ValidateRange(1,64)][int]$Fim = 64,
  [string]$Projeto = (Join-Path $PSScriptRoot '..\..')
)
$ErrorActionPreference = 'Stop'
if ($Inicio -gt $Fim) { throw 'Inicio deve ser menor ou igual a Fim.' }
$backend = Join-Path $Projeto 'backend'
if (!(Test-Path (Join-Path $backend 'mvnw.cmd'))) { throw 'Projeto nao encontrado.' }
$casos = @(Get-Content -LiteralPath (Join-Path $PSScriptRoot 'cenarios.json') -Raw -Encoding UTF8 | ConvertFrom-Json)
$saida = Join-Path (Join-Path $backend 'target') ('gravacao-testes-' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff'))
New-Item -ItemType Directory -Path $saida | Out-Null
$resumo = [System.Collections.Generic.List[object]]::new()
Push-Location $backend
try {
  foreach ($caso in $casos | Where-Object { $_.numero -ge $Inicio -and $_.numero -le $Fim }) {
    Write-Host "`nCENARIO $($caso.numero)/64 - $($caso.titulo)" -ForegroundColor Cyan
    Write-Host "$($caso.classe)#$($caso.metodo)"
    $resposta = Read-Host 'Apresente o objetivo. Enter executa; S encerra'
    if ($resposta -eq 'S') { break }
    $pasta = Join-Path $saida ('{0:D2}-{1}' -f [int]$caso.numero,$caso.classe)
    New-Item -ItemType Directory -Path $pasta | Out-Null
    $sufixo = 'video-{0:D2}-{1}' -f [int]$caso.numero,(Get-Date -Format 'HHmmssfff')
    $argumentos = @('test-compile','failsafe:integration-test','failsafe:verify',
      "-Dit.test=$($caso.classe)#$($caso.metodo)",
      '-Dselenium.headless=false',"-Dsurefire.reportNameSuffix=$sufixo",
      '-Ddocker.client.strategy=org.testcontainers.dockerclient.EnvironmentAndSystemPropertyClientProviderStrategy')
    $inicioExecucao = Get-Date
    $ErrorActionPreference = 'Continue'
    & .\mvnw.cmd @argumentos 2>&1 | Tee-Object -FilePath (Join-Path $pasta 'execucao.log')
    $codigo = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    $arquivos = @(Get-ChildItem 'target/failsafe-reports' -Filter "TEST-*-$sufixo.xml" -ErrorAction SilentlyContinue)
    $detalhes = [System.Collections.Generic.List[object]]::new()
    $total=0; $falhas=0; $erros=0; $ignorados=0
    foreach ($arquivo in $arquivos) {
      Copy-Item -LiteralPath $arquivo.FullName -Destination $pasta
      [xml]$xml = Get-Content -LiteralPath $arquivo.FullName -Raw
      foreach ($teste in $xml.testsuite.testcase) {
        $situacao = if ($null -ne $teste.failure -or $null -ne $teste.error) { 'FALHOU' } elseif ($null -ne $teste.skipped) { 'IGNORADO' } else { 'PASSOU' }
        $detalhes.Add([pscustomobject]@{Teste=$teste.name;Resultado=$situacao;Segundos=$teste.time})
      }
      $total += [int]$xml.testsuite.tests
      $falhas += [int]$xml.testsuite.failures
      $erros += [int]$xml.testsuite.errors
      $ignorados += [int]$xml.testsuite.skipped
    }
    if ($detalhes.Count -gt 0) {
      $detalhes | ConvertTo-Html -Title "Cenario $($caso.numero)" | Set-Content -LiteralPath (Join-Path $pasta 'testes.html') -Encoding UTF8
    }
    if (Test-Path 'target/screenshots') {
      $capturas = @(Get-ChildItem 'target/screenshots' -Filter "$($caso.metodo)*.png")
      foreach ($captura in ($capturas | Where-Object { $_.LastWriteTime -ge $inicioExecucao })) { Copy-Item -LiteralPath $captura.FullName -Destination $pasta }
    }
    $status = if ($codigo -eq 0 -and $total -gt 0 -and $falhas -eq 0 -and $erros -eq 0 -and $ignorados -eq 0) { 'APROVADO' } else { 'REVISAR' }
    $resumo.Add([pscustomobject]@{Cenario=$caso.numero;Titulo=$caso.titulo;Classe=$caso.classe;Metodo=$caso.metodo;Resultado=$status;Execucoes=$total;Falhas=$falhas;Erros=$erros;Ignorados=$ignorados;CodigoMaven=$codigo})
    $resumo | Export-Csv -LiteralPath (Join-Path $saida 'resumo.csv') -NoTypeInformation -Encoding UTF8
    $resumo | ConvertTo-Html -Title 'Resultados da gravacao Aura Lab' -PreContent '<h1>Resultados desta execucao</h1><p>REVISAR: falha, erro, ignorado ou evidencia ausente. Consulte o log e XML de cada cenario.</p>' | Set-Content -LiteralPath (Join-Path $saida 'resumo.html') -Encoding UTF8
    Write-Host "Resultado: $status | Execucoes: $total | Falhas: $falhas | Erros: $erros | Ignorados: $ignorados"
    Write-Host "Evidencias: $pasta"
    if ($codigo -ne 0) { Write-Warning 'A execucao falhou. Mostre e explique o resultado antes de continuar.' }
  }
} finally {
  Pop-Location
  Write-Host "Resultados preservados em: $saida"
}
