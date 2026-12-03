param([ValidateRange(0,2147483647)][int]$ClienteId = 0)
$ErrorActionPreference = 'Stop'
$raiz = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$anterior = $OutputEncoding
try {
  $OutputEncoding = [System.Text.UTF8Encoding]::new($false)
  Push-Location $raiz
  $sql = "SET aura.entrega_cliente = '$ClienteId';`n" + (Get-Content -LiteralPath (Join-Path $PSScriptRoot 'carga.sql') -Raw -Encoding UTF8)
  $sql | docker compose exec -T postgres psql -X -v ON_ERROR_STOP=1 -U aura -d aura_lab
  if ($LASTEXITCODE -ne 0) { throw 'Carga falhou. Confira Docker, migrações e o ID do cliente.' }
  if ($ClienteId -eq 0) { Write-Host 'Produtos e gráfico preparados. Após cadastrar o cliente, repita com -ClienteId ID para vincular o cupom.' }
  else { Write-Host 'Confira o cupom ATIVO na saída. Crédito utilizado/reservado não é reativado por este script.' }
} finally {
  Pop-Location
  $OutputEncoding = $anterior
}
