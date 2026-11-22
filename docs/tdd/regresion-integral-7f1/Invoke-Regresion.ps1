param(
    [ValidateSet('academica','historicas','consultas','jar')][string]$Grupo = 'academica',
    [string]$PgBin = 'C:/Program Files/PostgreSQL/18/bin',
    [string]$Jdk = 'C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
)
$ErrorActionPreference = 'Stop'
$repo7f1 = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
Set-Location -LiteralPath $repo7f1
if ((git branch --show-current) -cnotin @('test/regresion-integral-7f1', 'main')) {
    throw 'Rama incorrecta: ejecutar desde test/regresion-integral-7f1 o main'
}
$env:JAVA_HOME = $Jdk
$env:MAVEN_USER_HOME = Join-Path $env:USERPROFILE '.m2'
$javaVersion7f1 = & "$Jdk/bin/java.exe" -version 2>&1
if (($javaVersion7f1 -join "`n") -notmatch 'version "21\.') { throw 'El arnés exige JDK 21' }
$evidence7f1 = Join-Path $repo7f1 'target/7f1-evidencias'
New-Item -ItemType Directory -Force $evidence7f1 | Out-Null
$run7f1 = Join-Path $repo7f1 ('target/7f1-pg-' + [guid]::NewGuid().ToString('N'))
if (Test-Path -LiteralPath $run7f1) { throw 'El destino debe ser nuevo' }
New-Item -ItemType Directory $run7f1 | Out-Null
$started7f1 = [Collections.Generic.List[object]]::new()

function Query7f1($cluster, $db, $sql) {
    $answer7f1 = & "$PgBin/psql.exe" -X -q -A -t -h 127.0.0.1 -p $cluster.Port -U $cluster.User -d $db -v ON_ERROR_STOP=1 -c $sql 2>&1
    if ($LASTEXITCODE -ne 0) { throw 'Falló SQL del arnés (salida suprimida para no divulgar datos)' }
    return ($answer7f1 -join "`n").Trim()
}
function Identity7f1($cluster, $db) {
    $identity7f1 = Query7f1 $cluster $db "select inet_server_addr(),inet_server_port(),current_database(),current_user,current_setting('data_directory')"
    $expected7f1 = "127.0.0.1|$($cluster.Port)|$db|$($cluster.User)|" + $cluster.Data.Replace('\','/')
    if ($identity7f1.Replace('\','/') -ne $expected7f1) { throw 'Identidad del servidor no coincide; no ejecutar DDL' }
    Add-Content -LiteralPath (Join-Path $evidence7f1 "$Grupo-identidad.log") -Value $identity7f1
}
function Start7f1($port, $db, $user, $marker, $demo = $false) {
    $listener7f1 = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $port)
    try { $listener7f1.Start() } finally { $listener7f1.Stop() }
    $cluster7f1 = [pscustomobject]@{ Port=$port; Db=$db; User=$user; Data=(Join-Path $run7f1 "pg-$port"); Marker=$marker }
    & "$PgBin/initdb.exe" -D $cluster7f1.Data -U $user --auth=trust --encoding=UTF8 --locale=C *> (Join-Path $run7f1 "init-$port.log")
    if ($LASTEXITCODE -ne 0) { throw 'Falló initdb del clúster nuevo' }
    # Trust exclusivamente en loopback, sin sockets remotos ni datos reales.
    $pgArgs7f1 = @('-D', ('"'+$cluster7f1.Data+'"'), '-l', ('"'+(Join-Path $run7f1 "postgres-$port.log")+'"'),
        '-o', ('"-h 127.0.0.1 -p '+$port+' -c max_connections=24 -c shared_buffers=32MB -c timezone=America/Lima -c log_statement=none -c log_min_error_statement=panic"'), '-w', 'start')
    $process7f1 = Start-Process "$PgBin/pg_ctl.exe" -WindowStyle Hidden -PassThru -ArgumentList $pgArgs7f1
    if (-not $process7f1.WaitForExit(20000)) { throw 'Timeout pg_ctl' }
    if ($process7f1.ExitCode -ne 0) { throw 'Falló inicio del servidor efímero' }
    $started7f1.Add($cluster7f1)
    Identity7f1 $cluster7f1 postgres
    Query7f1 $cluster7f1 postgres "CREATE DATABASE $db" | Out-Null
    Identity7f1 $cluster7f1 $db
    Query7f1 $cluster7f1 $db "COMMENT ON DATABASE $db IS '$marker'" | Out-Null
    if ($Grupo -ne 'consultas') {
        if ((Query7f1 $cluster7f1 $db "select count(*) from pg_tables where schemaname='public'") -ne '0') { throw 'Base no vacía' }
        foreach ($file7f1 in @('01_instalacion_desde_cero.sql') + $(if ($demo) { @('02_datos_prueba.sql') } else { @() })) {
            Identity7f1 $cluster7f1 $db
            $sqlOutput7f1 = & "$PgBin/psql.exe" -X -q -h 127.0.0.1 -p $port -U $user -d $db -v ON_ERROR_STOP=1 -f (Join-Path $repo7f1 "scripts/$file7f1") 2>&1
            if ($LASTEXITCODE -ne 0) { throw "Falló $file7f1; salida sensible suprimida" }
            Add-Content -LiteralPath (Join-Path $evidence7f1 "$Grupo-identidad.log") -Value "$file7f1 completo: OK"
        }
    }
    return $cluster7f1
}
function Maven7f1($name, $selection, $extra = @()) {
    $log7f1 = Join-Path $evidence7f1 "$name.log"
    & ./mvnw.cmd -o test "-Dtest=$selection" '-Dsurefire.forkedProcessTimeoutInSeconds=240' '-Dspring.jpa.show-sql=false' '-Dlogging.level.com.gatrix=INFO' @extra *> $log7f1
    $exit7f1 = $LASTEXITCODE
    $reports7f1 = Join-Path $repo7f1 "target/7f1-reports/$name"
    New-Item -ItemType Directory -Force $reports7f1 | Out-Null
    # Solo copiar los reportes de la selección actual, nunca los residuales de otras suites.
    Get-ChildItem target/surefire-reports/TEST-*.xml | Where-Object { $_.LastWriteTime -ge $script:testStart7f1 } | Copy-Item -Destination $reports7f1
    Get-Content -LiteralPath $log7f1 -Tail 12
    if ($exit7f1 -ne 0) { throw "Falló Maven: $name (ver evidencia)" }
}
try {
    & "$PgBin/postgres.exe" --version | Set-Content (Join-Path $evidence7f1 "$Grupo-version.log")
    if ($Grupo -eq 'jar') {
        $c7f1 = Start7f1 55491 gatrix_regresion_7f1 regresion_7f1 'sistemaGatrix 7F.1 efimero'
        Identity7f1 $c7f1 $c7f1.Db
        $app7f1 = $null
        try {
            $appArgs7f1 = @('-jar', 'target/sistemaGatrix-0.0.1-SNAPSHOT.jar',
                '--spring.profiles.active=regresion-7f1', '--spring.datasource.url=jdbc:postgresql://127.0.0.1:55491/gatrix_regresion_7f1',
                '--spring.datasource.username=regresion_7f1', '--spring.datasource.password=',
                '--spring.jpa.hibernate.ddl-auto=validate', '--spring.jpa.show-sql=false', '--spring.sql.init.mode=never', '--logging.level.com.gatrix=INFO')
            $app7f1 = Start-Process "$Jdk/bin/java.exe" -WindowStyle Hidden -PassThru -ArgumentList $appArgs7f1 -RedirectStandardOutput (Join-Path $evidence7f1 'jar-arranque.log') -RedirectStandardError (Join-Path $evidence7f1 'jar-stderr.log')
            $deadline7f1 = (Get-Date).AddSeconds(30)
            do {
                Start-Sleep -Milliseconds 250
                $app7f1.Refresh()
                if ($app7f1.HasExited) { throw 'El JAR terminó antes de mostrar ventana' }
            } until ($app7f1.MainWindowTitle -eq 'Gatrix Desktop — Sistema de Gestión Interna' -or (Get-Date) -ge $deadline7f1)
            if ($app7f1.MainWindowTitle -ne 'Gatrix Desktop — Sistema de Gestión Interna') { throw 'No apareció ventana JavaFX del JAR' }
            Set-Content (Join-Path $evidence7f1 'jar-smoke.log') 'java -jar: proceso vivo, ventana Gatrix visible, Hibernate validate superado'
            Write-Output 'Ventana del JAR lista. Cerrar y confirmar desde su interfaz (límite: tres minutos).'
            $closed7f1=$false
            for ($attempt7f1=0; $attempt7f1 -lt 6 -and -not $closed7f1; $attempt7f1++) { $closed7f1=$app7f1.WaitForExit(30000) }
            if (-not $closed7f1) { throw 'La aplicación no terminó después del cierre por UI' }
            Add-Content (Join-Path $evidence7f1 'jar-smoke.log') "Cierre de ventana y proceso: exit=$($app7f1.ExitCode)"
            if ($app7f1.ExitCode -ne 0) { throw 'El JAR terminó con error' }
        } finally {
            if ($app7f1 -and -not $app7f1.HasExited) { Stop-Process -Id $app7f1.Id -Force }
        }
    } elseif ($Grupo -eq 'academica') {
        $c7f1 = Start7f1 55491 gatrix_regresion_7f1 regresion_7f1 'sistemaGatrix 7F.1 efimero'
        $env:GATRIX_REGRESION_IT='efimero'
        $env:GATRIX_7F1_DATA=$c7f1.Data
        $script:testStart7f1=Get-Date
        Maven7f1 'postgres-academica' 'RegresionIntegralPostgresIT'
        Identity7f1 $c7f1 $c7f1.Db
        $script:testStart7f1=Get-Date
        Maven7f1 'contexto-validate' 'SistemaGatrixApplicationTests' @('-Dspring.profiles.active=regresion-7f1', '-Dspring.datasource.url=jdbc:postgresql://127.0.0.1:55491/gatrix_regresion_7f1', '-Dspring.datasource.username=regresion_7f1', '-Dspring.datasource.password=', '-Dspring.jpa.hibernate.ddl-auto=validate', '-Dspring.sql.init.mode=never')
    } elseif ($Grupo -eq 'consultas') {
        $c7f1 = Start7f1 55481 gatrix_consultas_7e1 consultas_7e1 'sistemaGatrix 7E.1 efimero'
        $env:GATRIX_CONSULTAS_IT='efimero'
        $script:testStart7f1=Get-Date
        Maven7f1 'postgres-consultas-7e1' 'ConsultasRendimientoPostgresIT' @('-Dgatrix.medicion.directorio=target/7f1-mediciones')
    } else {
        $stock7f1 = Start7f1 55471 stock_1b_it inventario_it 'sistemaGatrix 7F.1 stock efimero'
        $atencion7f1 = Start7f1 55472 atencion_7a2_it atencion_it 'sistemaGatrix 7F.1 atencion efimero'
        # Fixture dedicado a la IT histórica: IDs exigidos 1 admin, 2 recepción, 3/4 operarios.
        Identity7f1 $atencion7f1 $atencion7f1.Db
        Query7f1 $atencion7f1 $atencion7f1.Db @'
INSERT INTO empleado(dni,nombres,apellidos,cargo,activo) VALUES
('99000002','QA','Recepcion','RECEPCIONISTA',true),('99000003','QA','Operario','OPERARIO',true),('99000004','QA','OperarioDos','OPERARIO',true);
INSERT INTO usuario(id_empleado,nombre_usuario,clave_hash,activo) SELECT id_empleado,'qauser'||id_empleado,(SELECT clave_hash FROM usuario WHERE id_usuario=1),true FROM empleado WHERE id_empleado IN (2,3,4);
INSERT INTO cliente(nombre_razon,tipo_documento,nro_documento,telefono) VALUES ('QA Cliente','DNI','12345678','999123456');
INSERT INTO vehiculo(id_cliente,placa,marca) VALUES (1,'TST-001','Prueba');
'@ | Out-Null
        $registro7f1 = Start7f1 55473 registro_7a3_it registro_it 'sistemaGatrix 7F.1 registro efimero' $true
        $env:GATRIX_STOCK_IT='aislado'; $env:GATRIX_STOCK_IT_PASSWORD=''
        $env:GATRIX_ATENCION_IT='aislado'; $env:GATRIX_ATENCION_IT_PASSWORD=''
        $env:GATRIX_REGISTRO_IT='aislado'; $env:GATRIX_REGISTRO_IT_PASSWORD=''
        $script:testStart7f1=Get-Date
        Maven7f1 'postgres-historicas' 'ProductoStockPostgresIT,FinalizacionPostgresIT,RegistroAtencionPostgresIT'
    }
} finally {
    foreach ($cluster7f1 in $started7f1) {
        # Nunca enumerar ni detener servicios de otros clústeres; solo los creados en esta invocación.
        & "$PgBin/pg_ctl.exe" -D $cluster7f1.Data -m fast -w stop *> (Join-Path $run7f1 "stop-$($cluster7f1.Port).log")
        Add-Content (Join-Path $evidence7f1 "$Grupo-identidad.log") "Puerto $($cluster7f1.Port): stop exit=$LASTEXITCODE"
    }
    foreach ($env7f1 in @('GATRIX_REGRESION_IT','GATRIX_7F1_DATA','GATRIX_CONSULTAS_IT','GATRIX_STOCK_IT','GATRIX_ATENCION_IT','GATRIX_REGISTRO_IT','GATRIX_STOCK_IT_PASSWORD','GATRIX_ATENCION_IT_PASSWORD','GATRIX_REGISTRO_IT_PASSWORD')) {
        Remove-Item "Env:$env7f1" -ErrorAction SilentlyContinue
    }
}
