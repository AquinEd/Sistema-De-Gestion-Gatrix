# Produce evidencia compacta sin propiedades JVM, credenciales ni filas de negocio.
$ErrorActionPreference='Stop'
$repo7f1=(Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
Set-Location -LiteralPath $repo7f1
$evidence7f1=Join-Path $repo7f1 'target/7f1-evidencias'
New-Item -ItemType Directory -Force $evidence7f1 | Out-Null
$inventory7f1=@{}
$matrix7f1=foreach ($file7f1 in Get-ChildItem src/test/java -Recurse -Filter '*.java' | Sort-Object FullName) {
    $source7f1=Get-Content -Raw -LiteralPath $file7f1.FullName
    if ($source7f1 -notmatch '@(?:Test|ParameterizedTest|RepeatedTest|TestFactory)\b') { continue }
    $package7f1=[regex]::Match($source7f1,'package ([\w.]+);').Groups[1].Value
    $class7f1=$package7f1+'.'+$file7f1.BaseName
    $pg7f1=$file7f1.BaseName -match 'PostgresIT$|SistemaGatrixApplicationTests'
    $jar7f1=$source7f1 -match 'gatrix\.(?:testJar|resourceJar)'
    $fx7f1=($source7f1 -match 'javafx\.(?:application|scene|stage)|FxTestSupport' -or $file7f1.BaseName -match 'JarIT$') -and $file7f1.BaseName -ne 'DistribucionAcademicaJarIT'
    $category7f1=if ($pg7f1) {'PostgreSQL'} elseif ($file7f1.BaseName -match 'JarIT$') {'JAR'} elseif ($fx7f1) {'JavaFX'} else {'Unitaria/contrato'}
    $entry7f1=[pscustomobject]@{
        Clase=$class7f1; Categoria=$category7f1; PostgreSQL=$pg7f1; JavaFX=$fx7f1; JAR=$jar7f1
        Filesystem=($source7f1 -match 'TempDir|Files\.|Path.of|File\(|JarFile')
        Spring=if ($source7f1 -match '@SpringBootTest') {'Contexto completo'} elseif ($source7f1 -match 'ApplicationContext|ProxyFactory|TransactionTemplate') {'Infraestructura parcial'} else {'No'}
        MetodosDeclarados=([regex]::Matches($source7f1,'@(?:Test|ParameterizedTest|RepeatedTest|TestFactory)\b').Count)
        Activacion=if ($source7f1 -match 'EnabledIfEnvironmentVariable') {'Opt-in entorno / explícita'} elseif ($file7f1.BaseName -match 'JarIT$') {'Explícita + propiedad JAR'} elseif ($jar7f1) {'Suite normal; método JAR condicionado'} elseif ($file7f1.BaseName -eq 'SistemaGatrixApplicationTests') {'Suite normal: exige datasource aislado'} else {'Suite normal'}
    }
    $inventory7f1[$class7f1]=$entry7f1
    $entry7f1
}
$matrix7f1 | Export-Csv (Join-Path $evidence7f1 'inventario-pruebas.tsv') -Delimiter "`t" -NoTypeInformation -Encoding utf8
$allCases7f1=[Collections.Generic.List[object]]::new()
$jarMethods7f1=@('formulariosEmpaquetadosAbrenYCierranSinCambios','fxmlIncluidoYCssCarganDesdeJarConFabricaSpring','recursosEmpaquetadosConFabricaSpring','formularioYCssCarganDesdeJarConSpring','recursosCarganDesdeJar','formulariosYCssAbrenDesdeJarConFabricaSpring','limitesDeEdicionTambienFuncionanConFxmlDelJar','misAtencionesCargaRecursosRelativosDesdeJar','artefactoEmpaquetadoCoincideConCodigoProbadoYBloqueaExceso')
$summaries7f1=foreach ($stage7f1 in @('integral-final','postgres-historicas','postgres-consultas-7e1','postgres-academica','contexto-validate')) {
    foreach ($file7f1 in Get-ChildItem (Join-Path $repo7f1 "target/7f1-reports/$stage7f1") -Filter 'TEST-*.xml') {
        [xml]$report7f1=Get-Content -Raw -LiteralPath $file7f1.FullName
        foreach ($suite7f1 in $report7f1.SelectNodes('//testsuite')) {
            foreach ($case7f1 in $suite7f1.testcase) {
                $status7f1=if ($case7f1.SelectSingleNode('skipped')) {'OMITIDA'} elseif ($case7f1.SelectSingleNode('failure')) {'FALLO'} elseif ($case7f1.SelectSingleNode('error')) {'ERROR'} else {'APROBADA'}
                $method7f1=[regex]::Match($case7f1.name,'^\w+').Value
                $category7f1=if ($case7f1.classname -match 'JarIT$' -or $method7f1 -in $jarMethods7f1) {'JAR'} elseif ($stage7f1 -eq 'contexto-validate') {'Contexto PostgreSQL'} else {$inventory7f1[$case7f1.classname].Categoria}
                $allCases7f1.Add([pscustomobject]@{Etapa=$stage7f1; Clase=$case7f1.classname; Caso=$case7f1.name; Estado=$status7f1; Segundos=$case7f1.time; Categoria=$category7f1; JavaFX=$inventory7f1[$case7f1.classname].JavaFX})
            }
            [pscustomobject]@{Etapa=$stage7f1; Clase=$suite7f1.name; Casos=$suite7f1.tests; Fallos=$suite7f1.failures; Errores=$suite7f1.errors; Omitidas=$suite7f1.skipped; Segundos=$suite7f1.time; Categoria=$inventory7f1[$suite7f1.name].Categoria}
        }
    }
}
$allCases7f1 | Export-Csv (Join-Path $evidence7f1 'casos-finales.tsv') -Delimiter "`t" -NoTypeInformation -Encoding utf8
$summaries7f1 | Export-Csv (Join-Path $evidence7f1 'suites-finales.tsv') -Delimiter "`t" -NoTypeInformation -Encoding utf8
$allCases7f1 | Group-Object Etapa | ForEach-Object { "{0}: {1}" -f $_.Name,$_.Count }
$allCases7f1 | Group-Object Categoria | ForEach-Object { "{0}: {1}" -f $_.Name,$_.Count }
"Casos únicos finales: " + @($allCases7f1 | Sort-Object Clase,Caso -Unique).Count
"Clases inventariadas: " + $matrix7f1.Count
