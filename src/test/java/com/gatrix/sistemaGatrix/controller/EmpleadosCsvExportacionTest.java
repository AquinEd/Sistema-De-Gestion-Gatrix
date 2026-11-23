package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.empleados.export.CsvLectura;
import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista;
import javafx.scene.control.Button;
import javafx.scene.control.TableColumn;
import javafx.stage.FileChooser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** FXML real y fábrica Spring; selector nativo simulado, escritura real en directorio temporal. */
class EmpleadosCsvExportacionTest {
    @TempDir Path temporal;
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }

    private static void exportar(EmpleadosFiltrosTest.Vista v) {
        v.root.lookupAll(".button").stream().filter(n -> n instanceof Button b
                        && (b.getText().equals("Exportar") || b.getText().equals("Exportar a CSV")))
                .map(n -> (Button)n).findFirst().orElseThrow().fire();
    }

    @Test void filtrosTodasLasPaginasYOrdenHistoricoSinConsultas() throws Exception {
        Path salida = temporal.resolve("empleados.csv");
        fx(() -> { try (var v = new EmpleadosFiltrosTest.Vista();
                var selectores = mockConstruction(FileChooser.class, (selector, contexto) ->
                        { when(selector.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList()); when(selector.showSaveDialog(any())).thenReturn(salida.toFile()); })) {
            var datos = new ArrayList<EmpleadoVista>();
            for (int i=20; i>=1; i--) datos.add(new EmpleadoVista(i,"00000001","Persona","Prueba " + i,
                    Cargo.OPERARIO,i%2==0,"usuario"+i,true,null));
            when(v.service.listarEmpleados()).thenReturn(datos); v.controller.actualizar(); FxTestSupport.await(v.controller);
            v.buscar().setText("Persona"); v.estado().setValue("Activos");
            assertEquals(8,v.tabla().getItems().size());
            var columna = v.tabla().getColumns().get(1);
            columna.setSortType(TableColumn.SortType.DESCENDING); v.tabla().getSortOrder().setAll(columna);
            ((Button)v.loader.getNamespace().get("btnSiguiente")).fire();
            assertEquals(2,v.tabla().getItems().size());
            clearInvocations(v.service); exportar(v);
            var filas = CsvLectura.leer(Files.readString(salida));
            assertEquals(11,filas.size());
            assertEquals(datos.stream().filter(EmpleadoVista::activo).map(EmpleadoVista::codigo).toList(),
                    filas.subList(1,filas.size()).stream().map(f -> f.getFirst()).toList());
            verifyNoInteractions(v.service,v.alerts);
            var selector = selectores.constructed().getFirst();
            verify(selector).setInitialFileName("gatrix-empleados.csv");
            // El filtro se configura sobre el FileChooser; no se sustituye su confirmación nativa.
        }});
    }

    @Test void filtroSinResultadosExportaSoloCabecera() throws Exception {
        Path salida = temporal.resolve("vacio.csv");
        fx(() -> { try (var v = new EmpleadosFiltrosTest.Vista();
                var selectores = mockConstruction(FileChooser.class, (s,c) -> { when(s.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList()); when(s.showSaveDialog(any())).thenReturn(salida.toFile()); })) {
            v.buscar().setText("sin coincidencias"); clearInvocations(v.service);
            exportar(v); assertEquals(1,CsvLectura.leer(Files.readString(salida)).size());
            verifyNoInteractions(v.service,v.alerts);
        }});
    }

    @Test void cancelarNoEscribe() throws Exception {
        fx(() -> { try (var v = new EmpleadosFiltrosTest.Vista();
                var selectores = mockConstruction(FileChooser.class, (s,c) -> when(s.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList()));
                var archivos = mockStatic(Files.class)) {
            clearInvocations(v.service); exportar(v);
            archivos.verifyNoInteractions(); verifyNoInteractions(v.service,v.alerts);
        }});
        try (var archivos = Files.list(temporal)) { assertEquals(0,archivos.count()); }
    }

    @Test void errorDeEscrituraMuestraAvisoGenericoSinDatosNiStackTrace() throws Exception {
        fx(() -> { try (var v = new EmpleadosFiltrosTest.Vista();
                var selectores = mockConstruction(FileChooser.class, (s,c) -> { when(s.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList()); when(s.showSaveDialog(any())).thenReturn(temporal.toFile()); })) {
            clearInvocations(v.service); exportar(v);
            verify(v.alerts).error(isNull(),eq("Error al exportar"),eq("No se pudo guardar el archivo CSV."));
            verifyNoMoreInteractions(v.alerts); verifyNoInteractions(v.service);
        }});
    }
}
