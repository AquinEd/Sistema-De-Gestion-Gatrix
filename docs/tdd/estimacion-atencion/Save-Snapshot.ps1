param([Parameter(Mandatory=$true)][string]$Phase)
if ($Phase -notmatch '^[a-zA-Z0-9_-]+$') { throw 'Nombre de fase invalido' }
$phaseRoot = Join-Path (git rev-parse --show-toplevel) ("target/evidencias/estimacion-atencion/" + $Phase)
New-Item -ItemType Directory -Force $phaseRoot | Out-Null
$phaseFiles = @(
 'src/main/java/com/gatrix/sistemaGatrix/model/entity/Servicio.java',
 'src/main/java/com/gatrix/sistemaGatrix/model/service/AtencionService.java',
 'src/main/java/com/gatrix/sistemaGatrix/controller/formularios/AtencionFormController.java',
 'src/main/java/com/gatrix/sistemaGatrix/atencion/calculation/EstimacionAtencionCalculator.java',
 'src/main/java/com/gatrix/sistemaGatrix/atencion/calculation/ModoEstimacion.java',
 'src/main/resources/views/formularios/atencion-form.fxml',
 'src/test/java/com/gatrix/sistemaGatrix/util/EstimacionAtencionCalculatorTest.java',
 'src/test/java/com/gatrix/sistemaGatrix/model/service/EstimacionAtencionServiceTest.java'
)
foreach ($phaseFile in $phaseFiles) {
    Copy-Item -LiteralPath $phaseFile -Destination (Join-Path $phaseRoot ([IO.Path]::GetFileName($phaseFile) + '.txt'))
}
