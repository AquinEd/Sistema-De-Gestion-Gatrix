param([Parameter(Mandatory=$true)][string]$Phase)
$phaseRoot = Join-Path $PSScriptRoot $Phase
New-Item -ItemType Directory -Force $phaseRoot | Out-Null
$phaseFiles = @(
 'src/main/java/com/gatrix/sistemaGatrix/model/entity/Servicio.java',
 'src/main/java/com/gatrix/sistemaGatrix/model/service/AtencionService.java',
 'src/main/java/com/gatrix/sistemaGatrix/controller/AtencionFormController.java',
 'src/main/java/com/gatrix/sistemaGatrix/util/EstimacionAtencionCalculator.java',
 'src/main/java/com/gatrix/sistemaGatrix/util/ModoEstimacion.java',
 'src/main/resources/views/formularios/atencion-form.fxml',
 'src/test/java/com/gatrix/sistemaGatrix/util/EstimacionAtencionCalculatorTest.java',
 'src/test/java/com/gatrix/sistemaGatrix/model/service/EstimacionAtencionServiceTest.java'
)
foreach ($phaseFile in $phaseFiles) {
    Copy-Item -LiteralPath $phaseFile -Destination (Join-Path $phaseRoot ([IO.Path]::GetFileName($phaseFile) + '.txt'))
}
