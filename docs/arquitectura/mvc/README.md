# Paquetes MVC de sistemaGatrix

El [diagrama de paquetes](diagrama-paquetes-mvc.puml) refleja la arquitectura vigente en la rama V4.7 (`refactor/arquitectura-v4.7`). Sigue una acción desde los recursos FXML y sus controladores hasta los servicios, repositorios y PostgreSQL. Los nombres de los paquetes Java se abrevian respecto de `com.gatrix.sistemaGatrix`.

Azul identifica la vista, ocre los controladores y verde el modelo. Una flecha continua indica que código del grupo de origen utiliza un tipo del destino. Una flecha discontinua representa un vínculo en ejecución: declaración de controlador en FXML, carga de un recurso o persistencia mediante JDBC. Se muestran dependencias seleccionadas; por ejemplo, el exportador Word consume tipos de datos definidos en el servicio de comprobantes.

En VS Code, abre el archivo `.puml` con la extensión **PlantUML** de jebbs y ejecuta **PlantUML: Preview Current Diagram** desde la paleta de comandos. Para renderizado local, configura Java y Graphviz según tu instalación.

Actualiza el diagrama cuando se muevan paquetes o vistas, cambie la fábrica de controladores o se modifiquen las dependencias entre UI, servicios, seguridad, exportación y persistencia. Contrasta cada flecha con los imports, el cargador FXML o la configuración de persistencia correspondientes.
