# Etapa 1A · Autorización de servicios
El objetivo es impedir operaciones directas sin privilegios y conservar el acceso legítimo y el comportamiento de Atención V4.5.1. Los resultados históricos de autorización se distinguen de la investigación posterior de la tabla vacía.

| Evidencia | Qué se verificó |
|---|---|
| [RED](RED/autorizacion.md) | Los servicios admitían llamadas denegables. |
| [GREEN](GREEN/autorizacion.md) | La autorización en servicios impide el acceso a repositorios de negocio cuando falla la verificación. |
| [REFACTOR y seguimiento de Atención](REFACTOR/verificacion.md) | Matriz común, prueba JavaFX con servicios reales y diagnóstico de períodos. |

## Ejecución
Desde la raíz, en PowerShell, con Java 21, repositorio Maven local disponible y runtime gráfico para JavaFX. Estos comandos omiten la redirección de salida a logs temporales.

```powershell
$env:JAVA_HOME="$HOME/.jdks/temurin-21.0.12.1"
$agente="-DargLine=-javaagent:$HOME/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar"
./mvnw.cmd -o test $agente '-Dtest=AutorizacionServiciosTest'
./mvnw.cmd -o -f target/1a-suite/pom.xml test $agente '-Dtest=*,!SistemaGatrixApplicationTests'
./mvnw.cmd -o -f target/1a-atencion-suite/pom.xml test $agente '-Dtest=*,!SistemaGatrixApplicationTests'
```

La primera invocación se repitió en RED, GREEN, REFACTOR y al agregar los dos casos de Atención. Las otras dos corresponden a las suites de cada revisión. Requieren una copia temporal del POM y las fuentes y pruebas de esa revisión, sin configuración local de desarrollo. Esto aísla las capturas que generan las pruebas visuales. Los resúmenes conservan comandos, aserciones y conteos, sin salidas Maven crudas.

## PostgreSQL y alcance
La única consulta de diagnóstico autorizada verificó cargo, estados y conteos agregados en una transacción de solo lectura cerrada con ROLLBACK. Los resultados están en REFACTOR. Queda pendiente probar en PostgreSQL aislado el cableado completo de Spring, denegaciones sin escrituras persistidas y concurrencia con revocación. La suite excluyó el arranque de contexto que usa el datasource configurado.
