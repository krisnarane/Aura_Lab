$ErrorActionPreference = 'Stop'
$raizAura = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path

foreach ($portaAura in @(4200, 5005)) {
  $ocupadaAura = Get-NetTCPConnection -LocalPort $portaAura -State Listen -ErrorAction SilentlyContinue
  if ($ocupadaAura) {
    throw "A porta $portaAura ja esta em uso. Encerre a execucao anterior do backend (Ctrl+C no terminal que o iniciou) antes de iniciar o debug."
  }
}

$ambienteIaAura = Join-Path $raizAura 'tools/ia/carregar-ambiente.ps1'
if (Test-Path -LiteralPath $ambienteIaAura) { . $ambienteIaAura }

Push-Location $raizAura
try {
  docker compose up -d
  if ($LASTEXITCODE -ne 0) { throw 'Falha ao iniciar o PostgreSQL. Confira o Docker Desktop.' }
  Write-Host 'Iniciando Aura Lab em http://localhost:4200, com debug em 127.0.0.1:5005.'
  Write-Host 'Aguarde Started AuraLabApplication. No VS Code, selecione Aura Lab - acompanhar backend e pressione F5.'
  & .\backend\mvnw.cmd -f backend/pom.xml spring-boot:run '-Dspring-boot.run.jvmArguments=-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:5005'
  if ($LASTEXITCODE -ne 0) { throw "O backend encerrou com codigo $LASTEXITCODE." }
} finally {
  Pop-Location
}
