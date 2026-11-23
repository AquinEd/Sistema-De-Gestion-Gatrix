param(
    [string]$PgBin = 'C:/Program Files/PostgreSQL/18/bin',
    [string]$Jdk = 'C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
)
$ErrorActionPreference = 'Stop'
$repo81 = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
Set-Location -LiteralPath $repo81
if ((git branch --show-current) -cne 'feat/reportes-exportaciones-8-1') { throw 'Rama incorrecta para el arnés 8.1' }
if (-not (Test-Path -LiteralPath "$PgBin/initdb.exe")) { throw 'Falta PostgreSQL local' }
$port81 = 55581
$listener81 = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $port81)
try { $listener81.Start() } finally { $listener81.Stop() }
$id81 = [guid]::NewGuid().ToString('N')
$target81 = (Resolve-Path 'target').Path
$run81 = Join-Path $target81 "reportes81-pg-$id81"
if (Test-Path -LiteralPath $run81) { throw 'El destino debe ser nuevo' }
New-Item -ItemType Directory -Path $run81 | Out-Null
$data81 = Join-Path $run81 'data'
$started81 = $false
$previousJava81 = $env:JAVA_HOME
$previousIt81 = $env:GATRIX_REPORTES81_IT
$previousData81 = $env:GATRIX_REPORTES81_DATA
$previousRun81 = $env:GATRIX_REPORTES81_RUN
function Query81([string]$db81, [string]$sql81) {
    $out81 = & "$PgBin/psql.exe" -X -q -A -t -h 127.0.0.1 -p $port81 -U reportes_81 -d $db81 -v ON_ERROR_STOP=1 -c $sql81 2>&1
    if ($LASTEXITCODE -ne 0) {
        $out81 | Set-Content -LiteralPath (Join-Path $run81 'consulta-error.log')
        throw 'Falló SQL del clúster efímero; revisar logs locales'
    }
    return $out81
}
function Identity81([string]$db81) {
    $actual81 = Query81 $db81 "select host(inet_server_addr()),inet_server_port(),current_database(),current_user,current_setting('data_directory')"
    $expected81 = "127.0.0.1|$port81|$db81|reportes_81|" + $data81.Replace('\','/')
    if ($actual81.Replace('\','/') -cne $expected81) { throw 'Identidad incorrecta; no ejecutar DDL' }
    Add-Content -LiteralPath (Join-Path $run81 'identidad.log') -Value $actual81
}
try {
    & "$PgBin/initdb.exe" -D $data81 -U reportes_81 --auth=trust --encoding=UTF8 --locale=C *> (Join-Path $run81 'initdb.log')
    if ($LASTEXITCODE -ne 0) { throw 'Falló initdb del directorio nuevo' }
    $args81 = @('-D', ('"'+$data81+'"'), '-l', ('"'+(Join-Path $run81 'postgres.log')+'"'),
        '-o', ('"-h 127.0.0.1 -p '+$port81+' -c timezone=America/Lima -c max_connections=24 -c shared_buffers=32MB -c log_statement=none -c log_min_error_statement=panic"'), '-w', 'start')
    $process81 = Start-Process "$PgBin/pg_ctl.exe" -WindowStyle Hidden -PassThru -ArgumentList $args81
    if (-not $process81.WaitForExit(20000)) { throw 'Timeout de arranque PostgreSQL' }
    if ($process81.ExitCode -ne 0) { throw 'Falló el arranque del clúster nuevo' }
    $started81 = $true
    Identity81 postgres
    Query81 postgres 'CREATE DATABASE gatrix_reportes_81' | Out-Null
    Identity81 gatrix_reportes_81
    Query81 gatrix_reportes_81 "COMMENT ON DATABASE gatrix_reportes_81 IS 'Gatrix 8.1 efimero $id81'" | Out-Null
    if ((Query81 gatrix_reportes_81 "select count(*) from pg_tables where schemaname='public'") -ne '0') { throw 'Base no vacía' }
    Identity81 gatrix_reportes_81
    & "$PgBin/psql.exe" -X -q -h 127.0.0.1 -p $port81 -U reportes_81 -d gatrix_reportes_81 -v ON_ERROR_STOP=1 -f 'scripts/01_instalacion_desde_cero.sql' *> (Join-Path $run81 'instalacion.log')
    if ($LASTEXITCODE -ne 0) { throw 'Falló instalación completa en base nueva' }
    Identity81 gatrix_reportes_81
    $env:JAVA_HOME = $Jdk
    $env:GATRIX_REPORTES81_IT = 'efimero'
    $env:GATRIX_REPORTES81_DATA = $data81
    $env:GATRIX_REPORTES81_RUN = $id81
    & ./mvnw.cmd test '-Dtest=ReportesIngresosPostgresIT' '-DargLine=-javaagent:C:/Users/Eduardo/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar' *> (Join-Path $run81 'pruebas.log')
    $result81 = $LASTEXITCODE
    Get-Content -LiteralPath (Join-Path $run81 'pruebas.log') -Tail 16
    Identity81 gatrix_reportes_81
    if ($result81 -ne 0) { throw 'Falló la prueba PostgreSQL 8.1; evidencia en target' }
} finally {
    if ($started81) {
        # Detiene exclusivamente el directorio creado por esta ejecución. No borra archivos.
        $resolved81 = (Resolve-Path -LiteralPath $data81).Path
        if (-not $resolved81.StartsWith($target81 + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase) -or
            (Split-Path $resolved81 -Leaf) -ne 'data' -or (Split-Path (Split-Path $resolved81 -Parent) -Leaf) -ne "reportes81-pg-$id81") {
            throw 'Directorio fuera del clúster creado; no detener servidores'
        }
        & "$PgBin/pg_ctl.exe" -D $resolved81 -m fast -w stop *> (Join-Path $run81 'stop.log')
        if ($LASTEXITCODE -ne 0) { throw 'Comprobar apagado del clúster efímero 8.1' }
    }
    $env:JAVA_HOME = $previousJava81
    $env:GATRIX_REPORTES81_IT = $previousIt81
    $env:GATRIX_REPORTES81_DATA = $previousData81
    $env:GATRIX_REPORTES81_RUN = $previousRun81
}
