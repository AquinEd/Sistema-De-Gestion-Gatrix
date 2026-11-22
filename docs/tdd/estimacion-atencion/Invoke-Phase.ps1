param(
    [Parameter(Mandatory=$true)][string]$Log,
    [string]$Tests = 'EstimacionAtencionCalculatorTest,EstimacionAtencionServiceTest',
    [switch]$Append
)
$ErrorActionPreference = 'Stop'
if ((git branch --show-current) -ne 'feature/alertas-v4') { throw 'Rama incorrecta' }
$phaseRoot = Join-Path (git rev-parse --show-toplevel) ("target/evidencias/" + (Split-Path $PSScriptRoot -Leaf))
$phasePath = [IO.Path]::GetFullPath((Join-Path $phaseRoot $Log))
if (-not $phasePath.StartsWith([IO.Path]::GetFullPath($phaseRoot) + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) { throw 'Log fuera de target' }
New-Item -ItemType Directory -Force (Split-Path $phasePath -Parent) | Out-Null
$stamp = [TimeZoneInfo]::ConvertTimeBySystemTimeZoneId([DateTimeOffset]::UtcNow, 'SA Pacific Standard Time').ToString('o')
$header = "Fecha America/Lima: $stamp`nComando: ./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=$Tests' test"
if ($Append) { Add-Content -LiteralPath $phasePath -Value $header } else { Set-Content -LiteralPath $phasePath -Value $header }
& ./mvnw.cmd -B '-Dstyle.color=never' "-Dtest=$Tests" test >> $phasePath 2>&1
$phaseExit = $LASTEXITCODE
Add-Content -LiteralPath $phasePath -Value "EXIT_CODE=$phaseExit"
Select-String -LiteralPath $phasePath -Pattern 'Tests run:|BUILD SUCCESS|BUILD FAILURE|cannot find symbol' | Select-Object -Last 8 | ForEach-Object { $_.Line }
exit $phaseExit

