package com.gatrix.sistemaGatrix.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import java.nio.file.*;
import java.util.zip.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named="gatrix.testJar",matches=".+")
class Reportes81JarIT {
    @Test void clasesVistasYLicenciasViajanEnElJar()throws Exception {
        try(var zip=new ZipFile(Path.of(System.getProperty("gatrix.testJar")).toFile())) {
            for(var ruta:java.util.List.of(
                    "BOOT-INF/classes/views/dialogos/reporte-ingresos.fxml",
                    "BOOT-INF/classes/com/gatrix/sistemaGatrix/finanzas/export/ReporteIngresosPdfExporter.class",
                    "BOOT-INF/classes/com/gatrix/sistemaGatrix/empleados/export/EmpleadosXlsx.class",
                    "META-INF/gatrix/AVISOS-REPORTES.txt",
                    "BOOT-INF/lib/pdfbox-3.0.8.jar","BOOT-INF/lib/fontbox-3.0.8.jar","BOOT-INF/lib/pdfbox-io-3.0.8.jar"))
                assertNotNull(zip.getEntry(ruta),ruta);
            try(var nested=new ZipInputStream(zip.getInputStream(zip.getEntry("BOOT-INF/lib/pdfbox-3.0.8.jar")))) {
                boolean licencia=false,avisos=false,fuente=false;
                for(ZipEntry e;(e=nested.getNextEntry())!=null;) {
                    if(e.getName().equals("META-INF/LICENSE")){
                        var texto=new String(nested.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
                        licencia=texto.contains("SIL OPEN FONT LICENSE")&&texto.contains("Liberation Fonts");
                    }
                    avisos|=e.getName().equals("META-INF/NOTICE");
                    fuente|=e.getName().equals("org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf");
                }
                assertTrue(licencia&&avisos&&fuente);
            }
            assertNull(zip.getEntry("BOOT-INF/classes/application-dev.properties"));
        }
    }
}
