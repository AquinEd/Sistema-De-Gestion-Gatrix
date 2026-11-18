> EVIDENCIA HISTÓRICA V4.6. Rutas SQL retiradas; recuperables en Git a3e1b60. No seguir como instalación actual.

# Resultado de análisis estático — 26/10/2026

Resultado: **24 archivos SQL, 434 sentencias y 73 bloques PL/pgSQL aceptados por el parser**. Comparación independiente de anotaciones: **12 entidades, 78 columnas**, con tipos, longitudes, precisión/escala y obligatoriedad concordantes. Los cinco estados y ambos tipos de comprobante/pago se cubren en la simulación local de cada perfil.

Herramienta: `pglast 8.7`, parser PostgreSQL `(18, 6)`. Se descargó con autorización en `target/sql-audit-tools` (artefacto local fuera del paquete). No se instaló PostgreSQL ni se abrió conexión. El primer intento de descarga falló por DNS del sandbox; el reintento autorizado descargó la herramienta. No se modificaron dependencias Maven.

Comando real:

```powershell
& 'C:\Users\Eduardo\.cache\codex-runtimes\codex-primary-runtime\dependencies\python\python.exe' scripts/db/v4.6/validacion/revisar.py
```

Salida conservada en resultado-estatico.txt (antecedente: `git show a3e1b60:scripts/db/v4.6/validacion/resultado-estatico.txt`). También se inspeccionaron ausencia de contraseñas/hashes fijos en SQL, ausencia de desactivación de triggers/TRUNCATE/DROP TABLE/CREATE DATABASE, transacciones y guardas de base, unicidad de placas sintéticas, rutas de solo lectura y ausencia de espacios sobrantes. `comun/` contiene fragmentos y no se ejecuta directamente.

La primera prueba exploratoria de análisis de cuerpos extrajo incorrectamente offsets Unicode y produjo errores de extracción. Se corrigió la herramienta para reconstruir cada nodo con `RawStream` antes de `parse_plpgsql`; esos errores de herramienta no se presentaron como fallos funcionales del SQL.

No se ejecutaron SQL, pruebas JDBC, Hibernate, Maven ni consultas de base de datos en esta tarea. Tampoco se realizaron pruebas RED/GREEN contra PostgreSQL: la restricción del usuario impide ejecutarlas. El parser **no** demuestra resolución real de objetos, permisos, constraints sobre datos, tiempos de ejecución, triggers, rollback o concurrencia. El plan de aceptación documenta esas verificaciones pendientes.

Estado de entrega: únicamente archivos nuevos bajo `scripts/db/v4.6/`; sin cambios en archivos previamente versionados, sin preparar el índice, sin commit y sin push. La base desplegada sigue sin auditarse directamente.
