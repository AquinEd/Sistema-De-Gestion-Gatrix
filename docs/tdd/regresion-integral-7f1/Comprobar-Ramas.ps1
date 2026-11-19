# Prueba aislada de la guarda real: no ejecuta Java, Maven ni PostgreSQL.
$ErrorActionPreference = 'Stop'
$tokens7f1 = $null
$errors7f1 = $null
$ast7f1 = [System.Management.Automation.Language.Parser]::ParseFile(
    (Join-Path $PSScriptRoot 'Invoke-Regresion.ps1'), [ref]$tokens7f1, [ref]$errors7f1)
if ($errors7f1) { throw 'Sintaxis inválida en Invoke-Regresion.ps1' }
$guards7f1 = @($ast7f1.FindAll({
    param($node7f1)
    $node7f1 -is [System.Management.Automation.Language.IfStatementAst] -and
        $node7f1.Extent.Text -match 'git branch --show-current'
}, $true))
if ($guards7f1.Count -ne 1) { throw 'Se esperaba exactamente una guarda de rama' }
$guard7f1 = [scriptblock]::Create($guards7f1[0].Extent.Text)
$cases7f1 = @(
    @{ Rama='test/regresion-integral-7f1'; Permitida=$true },
    @{ Rama='main'; Permitida=$true },
    @{ Rama='feature/no-autorizada'; Permitida=$false },
    @{ Rama='main-extra'; Permitida=$false },
    @{ Rama='MAIN'; Permitida=$false },
    @{ Rama=''; Permitida=$false }
)
$failures7f1 = 0
foreach ($case7f1 in $cases7f1) {
    $result7f1 = & {
        param($branch7f1, $guardToTest7f1)
        # Solo sustituye la lectura de la rama; se ejecuta la guarda extraída sin editarla.
        function git {
            if (($args -join ' ') -cne 'branch --show-current') { throw 'Llamada Git no prevista' }
            $branch7f1
        }
        try { & $guardToTest7f1; $true } catch { $false }
    } $case7f1.Rama $guard7f1
    $label7f1 = if ($case7f1.Rama) { $case7f1.Rama } else { '(HEAD separado / rama vacía)' }
    if ($result7f1 -ne $case7f1.Permitida) {
        $failures7f1++
        Write-Output "FALLO: $label7f1; permitida=$result7f1; esperado=$($case7f1.Permitida)"
    } else { Write-Output "OK: $label7f1; permitida=$result7f1" }
}
Write-Output "Casos: $($cases7f1.Count); fallos: $failures7f1; conexiones PostgreSQL: 0"
if ($failures7f1) { throw 'Falló la comprobación de ramas' }
