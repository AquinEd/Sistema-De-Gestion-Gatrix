package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.modulos.AtencionController;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion;
import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.security.*;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.navigation.AutorizacionUi;
import org.springframework.context.support.GenericApplicationContext;
import javafx.animation.Animation;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Real local FXML and JavaFX; mocked services. No PostgreSQL or business-rule assertions. */
class AtencionVistaTest {
    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="gatrix.resourceJar",matches=".+")
    void recursosEmpaquetadosConFabricaSpring() throws Exception {
        String base="jar:"+Path.of(System.getProperty("gatrix.resourceJar")).toAbsolutePath().toUri()+"!/BOOT-INF/classes/";
        enFx(java.net.URI.create(base+"views/modulos/atencion.fxml").toURL(), f -> {
            assertEquals(2,f.root.getStylesheets().size());
            for (var css : f.root.getStylesheets()) assertTrue(css.startsWith(base),css);
            for (var nodo : f.root.lookupAll("ImageView")) {
                var img=((javafx.scene.image.ImageView)nodo).getImage();
                assertNotNull(img); assertFalse(img.isError()); assertTrue(img.getUrl().startsWith(base));
            }
            assertEquals(36,((Region)f.nodo("periodo")).getHeight(),1);
            assertEquals(36,f.boton("btnRefrescar").getHeight(),1);
            f.seleccionar("periodo","Rango personalizado");
            assertTrue(f.nodo("controlesRango").isManaged());
            f.boton("btnLimpiar").fire();
            assertEquals("Hoy",((ComboBox<?>)f.nodo("periodo")).getValue().toString());
            assertEquals(5,f.tabla.getItems().size());
        });
    }

    @Test void limpiarAgrupaCambiosCancelaDebounceYConservaOrdenacion() throws Exception {
        enFx(f -> {
            f.seleccionar("periodo","Rango personalizado");
            ((DatePicker)f.nodo("fechaInicial")).setValue(LocalDate.of(2026,10,25));
            ((DatePicker)f.nodo("fechaFinal")).setValue(LocalDate.of(2026,10,26));
            f.boton("btnAplicarRango").fire();
            f.seleccionar("estadoFiltro","Pagada");
            f.seleccionar("servicioFiltro","Lavado básico");
            var ingreso = f.tabla.getColumns().get(3);
            ingreso.setSortType(TableColumn.SortType.ASCENDING);
            f.tabla.getSortOrder().setAll(List.of(ingreso));
            ((TextField)f.nodo("buscar")).setText("pendiente");
            clearInvocations(f.atencion,f.catalogo);
            f.boton("btnLimpiar").fire();
            pausaFx(550);
            verify(f.atencion,times(1)).consultar(argThat(x -> x.periodo()==Periodo.HOY
                    && x.texto().isEmpty() && x.estado()==null && x.servicioId()==null
                    && x.idOrden()==null),eq(false),eq(0),eq(5));
            verifyNoInteractions(f.catalogo);
            assertFalse(f.nodo("controlesRango").isManaged());
            assertNull(((DatePicker)f.nodo("fechaInicial")).getValue());
            assertNull(((DatePicker)f.nodo("fechaFinal")).getValue());
            assertEquals(List.of(ingreso),f.tabla.getSortOrder());
            assertEquals("8",f.label("mProgramadas").getText());
            assertEquals(1,f.tabla.getItems().getFirst().getIdOrden());
        });
    }

    /** Caracterización visual 5G.4: FXML/CSS reales y fábrica Spring, sin datasource. */
    @Test void panelConShellMinimaNormalMaximizadaYRestauradaSinConsultasDeDiseno() throws Exception {
        enFx(f -> {
            f.stage.getScene().setRoot(new StackPane());
            var sidebar = new Region(); sidebar.setMinWidth(220); sidebar.setPrefWidth(220);
            var cabecera = new Region(); cabecera.setMinHeight(90);
            var marco = new BorderPane(f.root,cabecera,null,null,sidebar);
            f.stage.getScene().setRoot(marco);
            f.stage.setMinWidth(960); f.stage.setMinHeight(620);
            f.seleccionar("periodo","Rango personalizado");
            clearInvocations(f.atencion,f.catalogo);
            for (int ancho : new int[]{960,1080,1280,0,960}) {
                f.stage.setMaximized(ancho==0);
                if (ancho!=0) { f.stage.setWidth(ancho); f.stage.setHeight(ancho==960 ? 620 : 900); }
                pausaFx(250);
                marco.applyCss(); marco.layout(); f.layout();
                var panel = f.nodo("filtrosPanel");
                var limites = panel.localToScene(panel.getBoundsInLocal());
                var campos = new ArrayList<javafx.geometry.Bounds>();
                for (String id : List.of("buscar","periodo","estadoFiltro","servicioFiltro",
                        "btnLimpiar","btnRefrescar","fechaInicial","fechaFinal","btnAplicarRango")) {
                    var nodo = f.nodo(id);
                    if (id.equals("buscar")) nodo=nodo.getParent();
                    var b = nodo.localToScene(nodo.getBoundsInLocal());
                    assertTrue(b.getMinX()>=limites.getMinX() && b.getMaxX()<=limites.getMaxX(),id+" dentro del panel a "+ancho);
                    assertTrue(b.getMinY()>=limites.getMinY() && b.getMaxY()<=limites.getMaxY(),id);
                    assertEquals(36,b.getHeight(),1,id+" altura común");
                    for (var previo : campos) assertFalse(b.intersects(previo),id+" sin superposición");
                    campos.add(b);
                    if (!(nodo instanceof Button)) {
                        final Node campo = f.nodo(id);
                        assertTrue(f.root.lookupAll(".fin-field-label").stream().filter(Label.class::isInstance)
                                .map(Label.class::cast).anyMatch(l -> l.getLabelFor()==campo),id+" etiqueta permanente");
                    }
                }
                var ini=f.nodo("fechaInicial").localToScene(f.nodo("fechaInicial").getBoundsInLocal());
                var fin=f.nodo("fechaFinal").localToScene(f.nodo("fechaFinal").getBoundsInLocal());
                assertEquals(ini.getMaxY(),fin.getMaxY(),1,"Fechas alineadas");
                var mensaje=f.nodo("mensajeRango").localToScene(f.nodo("mensajeRango").getBoundsInLocal());
                assertTrue(mensaje.getMinY()>fin.getMaxY());
                assertTrue(f.tabla.getHeight()>=352,"Tabla conserva área");
                for (var nodo : f.root.lookupAll("ImageView")) {
                    var img=((javafx.scene.image.ImageView)nodo).getImage();
                    assertNotNull(img); assertFalse(img.isError());
                }
                f.capturar("shell-"+(ancho==0 ? "maximizada" : ancho)+".png");
                if (ancho==0) {
                    assertTrue(f.stage.isMaximized());
                    Files.writeString(Path.of("target/atencion-filtros-5g4/escala.txt"),
                            "Escala nativa de salida: "+f.stage.getOutputScaleX()+" x "+f.stage.getOutputScaleY());
                } else assertEquals(ancho,f.stage.getWidth(),2,"Ventana normal/restaurada");
            }
            var refrescar=f.boton("btnRefrescar");
            var fondo=refrescar.getBackground();
            refrescar.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("hover"),true);
            f.layout();
            assertNotEquals(fondo,refrescar.getBackground(),"Hover compartido");
            refrescar.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("hover"),false);
            refrescar.requestFocus(); f.layout();
            assertTrue(refrescar.isFocused());
            assertEquals(javafx.scene.paint.Color.web("#187cf1"),refrescar.getBorder().getStrokes().getFirst().getTopStroke(),"Foco compartido");
            verifyNoInteractions(f.atencion,f.catalogo);
        });
    }

    @Test @SuppressWarnings({"unchecked","rawtypes"})
    void denegacionConCabeceraActivaNoReconsultaAlVaciarLasFilas() throws Exception {
        enFx(f -> {
            var col = (TableColumn)f.loader.getNamespace().get("colCliente");
            f.tabla.getSortOrder().setAll(col);
            var error = new AccesoDenegadoException("Revocado");
            doThrow(error).when(f.atencion).consultar(any(),anyBoolean(),anyInt(),anyInt());
            clearInvocations(f.atencion);
            try (var nav = mockStatic(Navigator.class)) {
                nav.when(() -> Navigator.tratarAutorizacion(error)).thenReturn(true);
                col.setSortType(TableColumn.SortType.DESCENDING);
                verify(f.atencion,times(1)).consultar(any(),anyBoolean(),eq(0),eq(5));
                nav.verify(() -> Navigator.tratarAutorizacion(error));
                assertTrue(f.tabla.getItems().isEmpty());
                assertEquals("0",f.label("mProgramadas").getText());
            }
        });
    }

    @Test void busquedaAsincronaDelegaLaSesionInvalidaEnFxYLimpiaDatos() throws Exception {
        enFx(f -> {
            var error = new SesionInvalidaException("Cuenta desactivada");
            doThrow(error).when(f.atencion).consultar(any(),anyBoolean(),anyInt(),anyInt());
            try (var nav = mockStatic(Navigator.class)) {
                nav.when(() -> Navigator.tratarAutorizacion(error)).thenAnswer(inv -> {
                    assertTrue(Platform.isFxApplicationThread());
                    return true;
                });
                ((TextField)f.nodo("buscar")).setText("ana");
                pausaFx(550);
                nav.verify(() -> Navigator.tratarAutorizacion(error));
                assertTrue(f.tabla.getItems().isEmpty());
                f.sinSeleccion();
                verify(f.alertas,never()).error(any(),anyString(),anyString());
            }
        });
    }
    @Test @SuppressWarnings({"unchecked","rawtypes"})
    void cuatroCabecerasFuncionanConLosCincoPeriodosYFiltrosCombinados() throws Exception {
        enFx(f -> {
            f.ordenes.getFirst().getCliente().setNombreRazon("Zeta");
            f.ordenes.getLast().getCliente().setNombreRazon("Alfa");
            f.ordenes.getFirst().getVehiculo().setMarca("Zeta");
            f.ordenes.getLast().getVehiculo().setMarca("Alfa");
            for (String periodo : List.of("Hoy","Semana","Mes","Todas","Rango personalizado")) {
                f.seleccionar("periodo",periodo);
                if (periodo.equals("Rango personalizado")) {
                    ((DatePicker)f.nodo("fechaInicial")).setValue(LocalDate.of(2026,10,25));
                    ((DatePicker)f.nodo("fechaFinal")).setValue(LocalDate.of(2026,10,25));
                    f.boton("btnAplicarRango").fire();
                }
                f.seleccionar("estadoFiltro","En proceso");
                f.buscarTexto("12345678");
                for (String campo : List.of("colCliente","colVehiculo","colHora","colEstado")) {
                    var col = (TableColumn)f.loader.getNamespace().get(campo);
                    assertTrue(col.isSortable());
                    col.setSortType(TableColumn.SortType.ASCENDING);
                    f.tabla.getSortOrder().setAll(col);
                    assertEquals(campo.equals("colCliente") || campo.equals("colVehiculo") ? 8 : 1,
                            f.tabla.getItems().getFirst().getIdOrden(),campo);
                    col.setSortType(TableColumn.SortType.DESCENDING);
                    assertEquals(campo.equals("colCliente") || campo.equals("colVehiculo") ? 1 : 8,
                            f.tabla.getItems().getFirst().getIdOrden(),campo);
                    assertEquals("5",f.label("mProgramadas").getText());
                    assertEquals("5",f.label("mProceso").getText());
                    f.tabla.getSelectionModel().selectFirst();
                    Integer seleccionado = f.tabla.getSelectionModel().getSelectedItem().getIdOrden();
                    f.boton("btnRefrescar").fire();
                    assertEquals(seleccionado,f.tabla.getSelectionModel().getSelectedItem().getIdOrden());
                    assertEquals(periodo,((ComboBox<?>)f.nodo("periodo")).getValue().toString());
                    assertEquals(col,f.tabla.getSortOrder().getFirst());
                }
            }
        });
    }

    @Test void limpiarRefrescarYCombinarFiltrosCancelanLaBusquedaPendiente() throws Exception {
        enFx(f -> {
            var buscar = (TextField)f.nodo("buscar");
            clearInvocations(f.atencion);
            buscar.setText("sin coincidencias");
            buscar.clear();
            assertEquals(5,f.tabla.getItems().size());
            verify(f.atencion,times(1)).consultar(argThat(x -> x.texto().isEmpty()),anyBoolean(),eq(0),eq(5));
            pausaFx(550);
            verify(f.atencion,times(1)).consultar(any(),anyBoolean(),anyInt(),anyInt());
            clearInvocations(f.atencion);
            buscar.setText("12345678");
            f.boton("btnRefrescar").fire();
            verify(f.atencion,times(1)).consultar(argThat(x -> "12345678".equals(x.texto())),anyBoolean(),eq(0),eq(5));
            pausaFx(550);
            verify(f.atencion,times(1)).consultar(any(),anyBoolean(),anyInt(),anyInt());
            clearInvocations(f.atencion);
            buscar.setText("ana");
            f.seleccionar("estadoFiltro","Pagada");
            pausaFx(550);
            verify(f.atencion,times(1)).consultar(argThat(x -> "ana".equals(x.texto()) && x.estado()==EstadoOrden.PAGADA),anyBoolean(),eq(0),eq(5));
        });
    }

    @Test void respuestaLentaNoBloqueaFxNiSobrescribeUnRefrescoPosterior() throws Exception {
        enFx(f -> {
            var iniciada = new CountDownLatch(1);
            var liberar = new CountDownLatch(1);
            var terminada = new CountDownLatch(1);
            doAnswer(inv -> {
                assertFalse(Platform.isFxApplicationThread(),"La búsqueda dinámica debe consultar fuera de FX");
                iniciada.countDown();
                try {
                    // Simula un driver que no interrumpe una consulta ya enviada.
                    boolean lista = false;
                    while (!lista) {
                        try { lista = liberar.await(2,TimeUnit.SECONDS); }
                        catch (InterruptedException ignorada) { /* El resultado igual debe descartarse. */ }
                    }
                    return new Vista(new Pagina(List.of(),0,1,0,0,0),
                            new Indicadores(new Medida(0,0),new Medida(0,0),new Medida(0,0),new Medida(0,0)));
                } finally { terminada.countDown(); }
            }).when(f.atencion).consultar(argThat(x -> x != null && "lenta".equals(x.texto())),anyBoolean(),anyInt(),anyInt());
            try {
                ((TextField)f.nodo("buscar")).setText("lenta");
                pausaFx(500);
                assertEquals(0,iniciada.getCount());
                ((TextField)f.nodo("buscar")).setText("ana");
                f.boton("btnRefrescar").fire();
                assertEquals("8",f.label("mProgramadas").getText());
                liberar.countDown();
                pausaFx(300);
                assertEquals(0,terminada.getCount());
                assertEquals("8",f.label("mProgramadas").getText());
                assertEquals(5,f.tabla.getItems().size());
            } finally { liberar.countDown(); }
        });
    }

    @Test void salirYOcultarRetiraListenerYCancelaBusquedaPendienteSinAcumularAlVolver() throws Exception {
        enFx(f -> {
            var campo = (TextField)f.nodo("buscar");
            for (int ciclo=0;ciclo<3;ciclo++) {
                clearInvocations(f.atencion);
                campo.setText("pendiente"+ciclo);
                f.stage.getScene().setRoot(new StackPane());
                campo.setText("retirada"+ciclo);
                pausaFx(500);
                verifyNoInteractions(f.atencion);
                f.stage.getScene().setRoot(f.root);
                campo.setText("ana");
                pausaFx(550);
                verify(f.atencion,times(1)).consultar(any(),anyBoolean(),eq(0),eq(5));
            }
            clearInvocations(f.atencion);
            campo.setText("pendiente");
            f.stage.hide();
            pausaFx(500);
            verifyNoInteractions(f.atencion);
        });
    }
    @Test @SuppressWarnings({"unchecked", "rawtypes"})
    void cabecerasOrdenanConjuntoCompletoSinPerderFiltros() throws Exception {
        enFx(f -> {
            f.ordenes.getFirst().getCliente().setNombreRazon("Zeta");
            f.ordenes.getLast().getCliente().setNombreRazon("Alfa");
            f.seleccionar("periodo","Todas");
            var col = (TableColumn)f.loader.getNamespace().get("colCliente");
            assertTrue(col.isSortable(),"Cliente debe permitir ordenar desde su cabecera");
            col.setSortType(TableColumn.SortType.ASCENDING);
            f.tabla.getSortOrder().setAll(col);
            assertEquals(8,f.tabla.getItems().getFirst().getIdOrden());
            assertEquals("8",f.label("mProgramadas").getText());
            f.boton("btnSiguiente").fire();
            assertEquals(List.of(6,7,1),f.tabla.getItems().stream().map(OrdenAtencion::getIdOrden).toList());
            col.setSortType(TableColumn.SortType.DESCENDING);
            assertEquals(1,f.tabla.getItems().getFirst().getIdOrden());
            assertEquals("Todas",((ComboBox<?>)f.nodo("periodo")).getValue().toString());
            assertFalse(((TableColumn)f.loader.getNamespace().get("colServicio")).isSortable());
            assertFalse(((TableColumn)f.loader.getNamespace().get("colEntrega")).isSortable());
        });
    }

    @Test void escrituraRapidaConsultaUnaVezAlTerminar() throws Exception {
        enFx(f -> {
            clearInvocations(f.atencion);
            var buscar = (TextField)f.nodo("buscar");
            buscar.setText("a"); buscar.setText("an"); buscar.setText("ana");
            verifyNoInteractions(f.atencion);
            pausaFx(600);
            verify(f.atencion,times(1)).consultar(argThat(filtro -> "ana".equals(filtro.texto())),anyBoolean(),eq(0),eq(5));
        });
    }

    @Test void mensajeRangoPermaneceDebajoDeFechasAplicadasYEditadas() throws Exception {
        enFx(f -> {
            f.seleccionar("periodo","Rango personalizado");
            ((DatePicker)f.nodo("fechaInicial")).setValue(LocalDate.of(2026,10,25));
            for (boolean maximizada : new boolean[]{false,true}) {
                f.stage.setMaximized(maximizada);
                var limites = javafx.stage.Screen.getPrimary().getVisualBounds();
                f.root.resize(maximizada ? limites.getWidth() : 960,maximizada ? limites.getHeight() : 900);
                ((DatePicker)f.nodo("fechaFinal")).setValue(LocalDate.of(2026,10,25));
                f.boton("btnAplicarRango").fire();
                Double yInicial = null;
                for (String estado : List.of("aplicado","editado","invalido")) {
                    if (estado.equals("editado")) ((DatePicker)f.nodo("fechaFinal")).setValue(LocalDate.of(2026,10,26));
                    if (estado.equals("invalido")) {
                        ((DatePicker)f.nodo("fechaFinal")).setValue(null);
                        f.boton("btnAplicarRango").fire();
                    }
                    f.layout();
                    double mensajeY = f.nodo("mensajeRango").localToScene(f.nodo("mensajeRango").getBoundsInLocal()).getMinY();
                    if (yInicial == null) yInicial = mensajeY;
                    assertEquals(yInicial,mensajeY,1,"El texto no debe saltar entre estados");
                    for (String id : List.of("fechaInicial","fechaFinal"))
                        assertTrue(mensajeY > f.nodo(id).localToScene(f.nodo(id).getBoundsInLocal()).getMaxY(),
                                "El mensaje debe permanecer debajo de " + id);
                    f.capturar("mensaje-"+estado+(maximizada ? "-maximizada.png" : "-normal.png"));
                }
            }
        });
    }

    private static void pausaFx(int millis) {
        Object clave = new Object();
        var pausa = new javafx.animation.PauseTransition(javafx.util.Duration.millis(millis));
        pausa.setOnFinished(e -> Platform.exitNestedEventLoop(clave,null));
        pausa.play();
        Platform.enterNestedEventLoop(clave);
    }
    @Test void consultasDeFiltrosManejanRevocacionYLimpianDatosAnteriores() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            var error = new AccesoDenegadoException("Permiso revocado");
            doThrow(error).when(f.atencion).consultar(any(),anyBoolean(),anyInt(),anyInt());
            try (var nav = mockStatic(Navigator.class)) {
                nav.when(() -> Navigator.tratarAutorizacion(error)).thenReturn(true);
                assertDoesNotThrow(() -> f.seleccionar("periodo","Todas"));
                nav.verify(() -> Navigator.tratarAutorizacion(error));
                assertTrue(f.tabla.getItems().isEmpty());
                f.sinSeleccion();
                assertEquals("0",f.label("mProgramadas").getText());
                verify(f.alertas,never()).error(any(),anyString(),anyString());
            }
        });
    }
    @Test void rangoAplicadoConservaFiltrosSeleccionYFechasEnOrdenYRefresco() throws Exception {
        enFx(f -> {
            f.seleccionar("periodo","Rango personalizado");
            ((DatePicker)f.nodo("fechaInicial")).setValue(LocalDate.of(2026,10,25));
            ((DatePicker)f.nodo("fechaFinal")).setValue(LocalDate.of(2026,10,25));
            clearInvocations(f.atencion);
            f.boton("btnAplicarRango").fire();
            verify(f.atencion,times(1)).consultar(any(),anyBoolean(),eq(0),eq(5));
            f.seleccionar("estadoFiltro","Pagada");
            f.seleccionar("servicioFiltro","Lavado básico");
            f.buscarTexto("ana");
            f.tabla.getSelectionModel().selectFirst();
            // Editar fechas aún no cambia el intervalo efectivo.
            ((DatePicker)f.nodo("fechaFinal")).setValue(LocalDate.of(2026,10,24));
            f.ordenarCabecera("colHora",TableColumn.SortType.ASCENDING);
            f.boton("btnRefrescar").fire();
            assertEquals(7,f.tabla.getSelectionModel().getSelectedItem().getIdOrden());
            assertEquals("1",f.label("mProgramadas").getText());
            assertTrue(f.label("tituloTabla").getText().contains("25/10/2026"));
            f.boton("btnAplicarRango").fire();
            assertEquals(7,f.tabla.getSelectionModel().getSelectedItem().getIdOrden());
        });
    }
    @Test void reaperturasNoAcumulanConsultasYLosControladoresCerradosNoConsultan() throws Exception {
        enFx(ignorado -> {
            for (int i=0;i<3;i++) {
                try (var f = new Fixture()) {
                    clearInvocations(f.atencion);
                    f.seleccionar("periodo","Todas");
                    verify(f.atencion,times(1)).consultar(any(),anyBoolean(),eq(0),eq(5));
                    f.controller.cerrar();
                    clearInvocations(f.atencion);
                    f.buscarTexto("otro");
                    f.tick();
                    verifyNoInteractions(f.atencion);
                    assertEquals(Animation.Status.STOPPED,f.timeline().getStatus());
                }
            }
        });
    }
    @Test void rangoCabeEnVentanaNormalYMaximizada() throws Exception {
        enFx(f -> {
            f.seleccionar("periodo","Rango personalizado");
            ((DatePicker)f.nodo("fechaInicial")).setValue(LocalDate.of(2026,1,1));
            ((DatePicker)f.nodo("fechaFinal")).setValue(LocalDate.of(2026,10,25));
            f.boton("btnAplicarRango").fire();
            for (boolean maximizada : new boolean[]{false,true}) {
                f.stage.setMaximized(maximizada);
                var limites = javafx.stage.Screen.getPrimary().getVisualBounds();
                f.root.resize(maximizada ? limites.getWidth() : 960, maximizada ? limites.getHeight() : 900);
                f.layout();
                var filtros = (Region)f.nodo("filtrosPanel");
                var vista = (ScrollPane)f.nodo("vista");
                assertTrue(filtros.getWidth() <= vista.getViewportBounds().getWidth()-39,
                        "La barra completa debe caber dentro del viewport");
                var controles = f.nodo("controlesRango");
                for (String id : List.of("fechaInicial","fechaFinal","btnAplicarRango","mensajeRango")) {
                    var bounds = controles.sceneToLocal(f.nodo(id).localToScene(f.nodo(id).getBoundsInLocal()));
                    assertTrue(bounds.getMinX() >= -1 && bounds.getMaxX() <= controles.getBoundsInLocal().getWidth()+1,id);
                }
                f.capturar(maximizada ? "rango-maximizada.png" : "rango-normal.png");
            }
        });
    }
    @Test void todasConservaBusquedaEstadoYReiniciaPagina() throws Exception {
        enFx(f -> {
            var antigua = f.orden(9, EstadoOrden.PAGADA);
            antigua.setFechaHoraIngreso(LocalDateTime.of(2020, 12, 31, 23, 59, 59));
            f.ordenes.add(antigua);
            f.controller.actualizar();
            f.boton("btnSiguiente").fire();
            f.seleccionar("periodo", "Todas");
            assertEquals("Página 1 de 2", f.label("pagina").getText());
            f.seleccionar("estadoFiltro", "Pagada");
            f.buscarTexto("12345678");
            assertEquals(List.of(7, 9), f.tabla.getItems().stream().map(OrdenAtencion::getIdOrden).toList());
            assertEquals("2", f.label("mProgramadas").getText());
            f.ordenarCabecera("colHora",TableColumn.SortType.ASCENDING);
            f.boton("btnRefrescar").fire();
            assertEquals(List.of(9, 7), f.tabla.getItems().stream().map(OrdenAtencion::getIdOrden).toList());
        });
    }

    @Test void rangoSoloSeAplicaExplicitamenteYRechazaFechasInvalidas() throws Exception {
        enFx(f -> {
            assertNotNull(f.nodo("fechaInicial"));
            f.seleccionar("periodo", "Rango personalizado");
            clearInvocations(f.atencion);
            var inicio = (DatePicker)f.nodo("fechaInicial");
            var fin = (DatePicker)f.nodo("fechaFinal");
            f.boton("btnAplicarRango").fire();
            verifyNoInteractions(f.atencion);
            assertFalse(f.label("mensajeRango").getText().isBlank());
            inicio.setValue(LocalDate.of(2026,10,26));
            fin.setValue(LocalDate.of(2026,10,25));
            f.boton("btnAplicarRango").fire();
            verifyNoInteractions(f.atencion);
            assertEquals(5, f.tabla.getItems().size());
            inicio.setValue(fin.getValue());
            verifyNoInteractions(f.atencion);
            f.boton("btnAplicarRango").fire();
            assertEquals("8", f.label("mProgramadas").getText());
            f.seleccionar("periodo", "Hoy");
            assertFalse(f.nodo("controlesRango").isVisible());
            assertFalse(f.nodo("controlesRango").isManaged());
            f.seleccionar("periodo", "Rango personalizado");
            assertEquals(LocalDate.of(2026,10,25), inicio.getValue());
        });
    }
    @Test void cancelarFinalizacionNoConsultaNiGuardaYConservaSeleccion() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            var orden = f.tabla.getSelectionModel().getSelectedItem();
            when(f.alertas.confirmar(eq(f.stage), eq("Finalizar servicio"), anyString())).thenReturn(false);
            clearInvocations(f.atencion, f.catalogo, f.acceso);
            f.boton("btnFinalizar").fire();
            verifyNoInteractions(f.atencion, f.catalogo, f.acceso);
            assertSame(orden, f.tabla.getSelectionModel().getSelectedItem());
            assertEquals(EstadoOrden.EN_PROCESO, orden.getEstado());
            assertFalse(f.boton("btnFinalizar").isDisabled());
            verify(f.alertas, never()).informacion(any(), anyString(), anyString());
        });
    }
    @Test void finalizarConfirmaIdentidadGuardaUnaVezYActualizaIndicadoresYDetalle() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            var orden = f.tabla.getSelectionModel().getSelectedItem();
            int completados = Integer.parseInt(f.label("mCompletados").getText());
            clearInvocations(f.atencion, f.catalogo, f.acceso, f.alertas);
            when(f.alertas.confirmar(eq(f.stage), eq("Finalizar servicio"), anyString())).thenAnswer(inv -> {
                verifyNoInteractions(f.atencion, f.catalogo, f.acceso);
                String mensaje = inv.getArgument(2);
                assertTrue(mensaje.contains(String.format("ATN-%05d", orden.getIdOrden())));
                assertTrue(mensaje.contains(orden.getCliente().getNombreRazon()));
                assertTrue(mensaje.contains(orden.getVehiculo().getPlaca()));
                // El bucle modal no debe permitir reentrar al mismo guardado.
                assertTrue(f.boton("btnFinalizar").isDisabled());
                f.invocarFinalizar();
                return true;
            });
            doAnswer(inv -> {
                var actualizada = f.orden(orden.getIdOrden(), EstadoOrden.FINALIZADA);
                f.ordenes.set(f.ordenes.indexOf(orden), actualizada);
                return null;
            }).when(f.atencion).finalizarOrden(orden);
            f.boton("btnFinalizar").fire();
            var secuencia = inOrder(f.alertas, f.acceso, f.atencion, f.catalogo);
            secuencia.verify(f.alertas).confirmar(eq(f.stage), eq("Finalizar servicio"), anyString());
            secuencia.verify(f.acceso).verificarAccesoModulo("/views/modulos/atencion.fxml");
            secuencia.verify(f.atencion).finalizarOrden(orden);
            secuencia.verify(f.catalogo).listarServiciosActivos();
            secuencia.verify(f.atencion).consultar(any(), anyBoolean(), anyInt(), anyInt());
            secuencia.verify(f.alertas).informacion(eq(f.stage), eq("Atención finalizada"), anyString());
            assertEquals(completados + 1, Integer.parseInt(f.label("mCompletados").getText()));
            assertEquals(orden.getIdOrden(), f.tabla.getSelectionModel().getSelectedItem().getIdOrden());
            assertTrue(f.label("detalleFechas").getText().contains("Finalizada"));
            assertTrue(f.boton("btnFinalizar").isDisabled());
            f.invocarFinalizar();
            verify(f.atencion, times(1)).finalizarOrden(any());
        });
    }
    @Test void rechazoDeEstadoNoMuestraExitoNiRefresca() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            clearInvocations(f.atencion, f.catalogo);
            doThrow(new IllegalArgumentException("La orden ya fue finalizada.")).when(f.atencion).finalizarOrden(any());
            assertDoesNotThrow(() -> f.boton("btnFinalizar").fire());
            verify(f.alertas).advertencia(eq(f.stage), eq("No se puede finalizar la atención"), contains("ya fue finalizada"));
            verify(f.atencion, never()).consultar(any(), anyBoolean(), anyInt(), anyInt()); verifyNoInteractions(f.catalogo);
            verify(f.alertas, never()).informacion(any(), anyString(), anyString());
        });
    }
    @Test void falloTecnicoNoEscapaDelEventoNiSeConfundeConPermisos() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            var error = new org.springframework.dao.DataAccessResourceFailureException("Fallo simulado");
            doThrow(error).when(f.atencion).finalizarOrden(any());
            assertDoesNotThrow(() -> f.boton("btnFinalizar").fire());
            verify(f.alertas).error(eq(f.stage), eq("No se pudo finalizar la atención"), contains("Vuelve a cargar"));
            verify(f.alertas, never()).advertencia(any(), anyString(), anyString());
            verify(f.alertas, never()).informacion(any(), anyString(), anyString());
        });
    }
    @Test void falloDeRefrescoReconoceFinalizacionYBloqueaSegundoGuardado() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            doThrow(new RuntimeException("Refresco simulado")).when(f.atencion).consultar(any(), anyBoolean(), anyInt(), anyInt());
            assertDoesNotThrow(() -> f.boton("btnFinalizar").fire());
            verify(f.alertas).advertencia(eq(f.stage), eq("Atención finalizada"), contains("no se pudo actualizar"));
            verify(f.alertas, never()).error(any(), anyString(), anyString());
            verify(f.alertas, never()).informacion(any(), anyString(), anyString());
            assertTrue(f.boton("btnFinalizar").isDisabled());
            f.invocarFinalizar();
            verify(f.atencion, times(1)).finalizarOrden(any());
        });
    }
    @Test void finalizadaPersistidaEnLaVistaNoPuedeVolverAFinalizarse() throws Exception {
        enFx(f -> {
            f.seleccionar("estadoFiltro", "Finalizada");
            f.tabla.getSelectionModel().selectFirst();
            clearInvocations(f.atencion);
            assertTrue(f.boton("btnFinalizar").isDisabled());
            f.invocarFinalizar();
            verifyNoInteractions(f.atencion);
            verify(f.alertas, never()).confirmar(any(), anyString(), anyString());
        });
    }
    @Test void permisoRevocadoEnLaUiNoInvocaCasoDeUso() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            var error = new AccesoDenegadoException("Sin permiso vigente");
            doThrow(error).when(f.acceso).verificarAccesoModulo(anyString());
            try (var navegador = mockStatic(Navigator.class)) {
                navegador.when(() -> Navigator.tratarAutorizacion(error)).thenReturn(true);
                clearInvocations(f.atencion);
                f.boton("btnFinalizar").fire();
                navegador.verify(() -> Navigator.tratarAutorizacion(error));
                verifyNoInteractions(f.atencion);
                verify(f.alertas, never()).informacion(any(), anyString(), anyString());
            }
        });
    }
    @Test void sesionRevocadaEnServicioUsaManejadorRealYLimpiaSesion() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            var sesion = new SesionManager();
            sesion.setUsuarioActual(Usuario.builder().idUsuario(7).build());
            var manejador = new AutorizacionUi(sesion, f.alertas);
            var error = new SesionInvalidaException("Cuenta desactivada");
            doThrow(error).when(f.atencion).finalizarOrden(any());
            try (var navegador = mockStatic(Navigator.class)) {
                navegador.when(() -> Navigator.tratarAutorizacion(error))
                        .thenAnswer(inv -> manejador.manejar(error));
                f.boton("btnFinalizar").fire();
                assertFalse(sesion.haySesionActiva());
                navegador.verify(Navigator::showLogin);
                verify(f.alertas).advertencia(any(), eq("Sesión no válida"), anyString());
                verify(f.alertas, never()).informacion(any(), anyString(), anyString());
                verify(f.alertas, never()).error(any(), anyString(), anyString());
            }
        });
    }
    @Test void permisoRevocadoEnServicioAdvierteSinCerrarSesion() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            var sesion = new SesionManager();
            sesion.setUsuarioActual(Usuario.builder().idUsuario(7).build());
            var manejador = new AutorizacionUi(sesion, f.alertas);
            var error = new AccesoDenegadoException("Sin permiso vigente");
            doThrow(error).when(f.atencion).finalizarOrden(any());
            clearInvocations(f.atencion);
            try (var navegador = mockStatic(Navigator.class)) {
                navegador.when(() -> Navigator.tratarAutorizacion(error))
                        .thenAnswer(inv -> manejador.manejar(error));
                assertDoesNotThrow(() -> f.boton("btnFinalizar").fire());
                assertTrue(sesion.haySesionActiva());
                navegador.verify(Navigator::showLogin, never());
                verify(f.alertas).advertencia(any(), eq("Acceso restringido"), eq("No tienes permisos para realizar esta operación."));
                verify(f.alertas, never()).informacion(any(), anyString(), anyString());
                verify(f.alertas, never()).error(any(), anyString(), anyString());
                verify(f.atencion, never()).consultar(any(), anyBoolean(), anyInt(), anyInt());
            }
        });
    }
    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void ingresoSustituyeElBotonYRefrescoConservaOrdenSeleccionYAcciones() throws Exception {
        enFx(f -> {
            assertNull(f.nodo("btnOrden"));
            var refrescar = f.boton("btnRefrescar");
            var ingreso = (TableColumn)f.loader.getNamespace().get("colHora");
            ingreso.setSortType(TableColumn.SortType.ASCENDING);
            f.tabla.getSortOrder().setAll(ingreso);
            assertEquals(1, f.tabla.getItems().getFirst().getIdOrden());
            f.boton("btnSiguiente").fire();
            assertEquals(List.of(6,7,8),f.tabla.getItems().stream().map(OrdenAtencion::getIdOrden).toList());
            ingreso.setSortType(TableColumn.SortType.DESCENDING);
            assertEquals(8, f.tabla.getItems().getFirst().getIdOrden());
            f.tabla.getSelectionModel().selectFirst();
            var imagenRefresco = (javafx.scene.image.ImageView)refrescar.getGraphic();
            assertFalse(imagenRefresco.getImage().isError());
            assertNotNull(refrescar.getTooltip());
            clearInvocations(f.atencion, f.catalogo);
            refrescar.fire();
            verify(f.atencion).consultar(any(), anyBoolean(), anyInt(), anyInt());
            verify(f.catalogo).listarServiciosActivos();
            assertEquals(List.of(ingreso),f.tabla.getSortOrder());
            assertEquals(8,f.tabla.getSelectionModel().getSelectedItem().getIdOrden());
            assertTrue(f.root.lookupAll(".ikonli-font-icon").isEmpty());
        });
    }
    @Test
    void refrescoConservaValorSeleccionYTextoDelServicioConFiltrosCombinados() throws Exception {
        enFx(f -> {
            f.seleccionar("estadoFiltro", "Pagada");
            f.seleccionar("servicioFiltro", "Lavado básico");
            f.buscarTexto("12345678");
            f.tabla.getSelectionModel().selectFirst();
            var combo = (ComboBox<?>)f.nodo("servicioFiltro");
            for (int i = 0; i < 3; i++) {
                f.controller.actualizar();
                f.layout();
                assertEquals("Lavado básico", combo.getValue().toString());
                assertTrue(combo.getSelectionModel().getSelectedIndex() >= 0,
                        "El value conservado también debe estar seleccionado visualmente");
                assertSame(combo.getItems().get(combo.getSelectionModel().getSelectedIndex()), combo.getValue());
                assertSame(combo.getValue(), combo.getSelectionModel().getSelectedItem());
                assertEquals(1, f.tabla.getItems().size());
                assertEquals(7, f.tabla.getSelectionModel().getSelectedItem().getIdOrden());
                assertTrue(combo.lookupAll(".list-cell").stream().filter(ListCell.class::isInstance)
                        .map(ListCell.class::cast).anyMatch(c -> "Lavado básico".equals(c.getText())),
                        "El botón visible del ComboBox debe mostrar el servicio");
            }
        });
    }

    @Test
    void refrescoAdoptaNombreNuevoDelCatalogoManteniendoElId() throws Exception {
        enFx(f -> {
            f.seleccionar("servicioFiltro", "Lavado básico");
            var renombrado = Servicio.builder().idServicio(7).nombre("Lavado renovado").activo(true).build();
            when(f.catalogo.listarServiciosActivos()).thenReturn(List.of(renombrado, f.encerado));
            f.controller.actualizar();
            var combo = (ComboBox<?>)f.nodo("servicioFiltro");
            assertEquals("Lavado renovado", combo.getValue().toString());
            assertSame(combo.getValue(), combo.getSelectionModel().getSelectedItem());
            assertEquals(4, f.tabla.getItems().size());
        });
    }

    @Test
    void servicioDesaparecidoDelCatalogoYDeOrdenesVuelveATodos() throws Exception {
        enFx(f -> {
            f.seleccionar("servicioFiltro", "Lavado básico");
            f.tabla.getSelectionModel().selectFirst();
            when(f.catalogo.listarServiciosActivos()).thenReturn(List.of(f.encerado));
            f.ordenes.removeIf(o -> o.getDetalles().stream().anyMatch(d -> d.getServicio().getIdServicio() == 7));
            f.controller.actualizar();
            var combo = (ComboBox<?>)f.nodo("servicioFiltro");
            assertEquals("Todos los servicios", combo.getValue().toString());
            assertEquals(0, combo.getSelectionModel().getSelectedIndex());
            assertSame(combo.getValue(), combo.getSelectionModel().getSelectedItem());
            assertEquals(4, f.tabla.getItems().size());
            f.sinSeleccion();
        });
    }
    @BeforeAll
    static void iniciarFx() throws Exception {
        var listo = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); listo.countDown(); };
        try { Platform.startup(inicio); }
        catch (IllegalStateException yaIniciado) { Platform.runLater(inicio); }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
    }

    @Test
    void avisoLocalizaOrdenFueraDePaginaYFiltrosPorId() throws Exception {
        enFx(f -> {
            var orden = f.ordenes.getFirst();
            orden.setEstado(EstadoOrden.REGISTRADA);
            orden.setFechaHoraIngreso(LocalDateTime.now(f.reloj).plusDays(1));
            f.seleccionar("estadoFiltro", "Pagada");
            f.buscarTexto("otro cliente");
            assertTrue(f.controller.seleccionarAviso(orden.getIdOrden()));
            assertSame(orden, f.tabla.getSelectionModel().getSelectedItem());
            assertEquals("Orden #" + orden.getIdOrden(), ((TextField) f.nodo("buscar")).getText());
            orden.setEstado(EstadoOrden.EN_PROCESO);
            assertFalse(f.controller.seleccionarAviso(orden.getIdOrden()));
            f.sinSeleccion();
            assertFalse(f.controller.seleccionarAviso(12345));
            f.sinSeleccion();
        });
    }

    @Test
    void paginaLimpiaSeleccionDetallesYAccionesInvisibles() throws Exception {
        enFx(f -> {
            assertEquals(5, f.tabla.getItems().size());
            f.tabla.getSelectionModel().selectFirst();
            assertTrue(f.nodo("detalleContenido").isVisible());
            assertEquals(2, ((VBox)f.nodo("detalleServicios")).getChildren().size());
            f.boton("btnSiguiente").fire();
            assertEquals(3, f.tabla.getItems().size());
            f.sinSeleccion();
            assertEquals("Mostrando 6 a 8 de 8 atenciones", f.label("rango").getText());
            assertEquals("Página 2 de 2", f.label("pagina").getText());
        });
    }

    @Test
    void filtrosCombinadosConsultanPaginaYPreservanSoloSeleccionVisible() throws Exception {
        enFx(f -> {
            clearInvocations(f.atencion, f.catalogo);
            f.tabla.getSelectionModel().selectFirst();
            f.seleccionar("estadoFiltro", "Pagada");
            f.sinSeleccion();
            f.seleccionar("servicioFiltro", "Lavado básico");
            f.buscarTexto("12345678");
            assertEquals(1, f.tabla.getItems().size());
            assertEquals(7, f.tabla.getItems().getFirst().getIdOrden());
            assertEquals("1", f.label("mCompletados").getText());
            f.ordenarCabecera("colHora",TableColumn.SortType.ASCENDING);
            verify(f.atencion, times(4)).consultar(any(), anyBoolean(), anyInt(), eq(5));
            verifyNoInteractions(f.catalogo);
        });
    }

    @Test
    void catalogoIncluyeServicioHistoricoInactivo() throws Exception {
        enFx(f -> {
            f.seleccionar("servicioFiltro", "Servicio histórico");
            assertEquals(1, f.tabla.getItems().size());
            assertEquals(1, f.tabla.getItems().getFirst().getIdOrden());
        });
    }

    @Test
    void actualizacionVaciaAjustaPaginasYLimpiaDetalle() throws Exception {
        enFx(f -> {
            f.boton("btnSiguiente").fire();
            f.tabla.getSelectionModel().selectFirst();
            f.ordenes.clear();
            f.controller.actualizar();
            assertTrue(f.tabla.getItems().isEmpty());
            assertEquals("Mostrando 0 a 0 de 0 atenciones", f.label("rango").getText());
            assertEquals("Página 1 de 1", f.label("pagina").getText());
            f.sinSeleccion();
        });
    }

    @Test
    void entregaUsaFlujoExistenteYDesapareceDelFiltroPagada() throws Exception {
        enFx(f -> {
            f.seleccionar("estadoFiltro", "Pagada");
            var seleccionada = f.tabla.getItems().getFirst();
            f.tabla.getSelectionModel().selectFirst();
            assertFalse(f.boton("btnEntregar").isDisabled());
            assertTrue(f.boton("btnEntregar").isVisible());
            assertTrue(f.boton("btnEditar").isDisabled());
            assertTrue(f.boton("btnFinalizar").isDisabled());
            doAnswer(inv -> {
                var entregada = f.orden(7, EstadoOrden.ENTREGADA);
                entregada.setFechaHoraEntregaReal(LocalDateTime.now(f.reloj));
                f.ordenes.set(6, entregada);
                return null;
            }).when(f.atencion).entregarOrden(seleccionada);
            f.boton("btnEntregar").fire();
            verify(f.atencion).entregarOrden(seleccionada);
            assertTrue(f.tabla.getItems().isEmpty());
            f.sinSeleccion();
        });
    }

    @Test
    void cancelarEntregaNoInvocaServicio() throws Exception {
        enFx(f -> {
            when(f.alertas.confirmar(any(), anyString(), anyString())).thenReturn(false);
            f.seleccionar("estadoFiltro", "Pagada");
            f.tabla.getSelectionModel().selectFirst();
            clearInvocations(f.atencion);
            f.boton("btnEntregar").fire();
            verifyNoInteractions(f.atencion);
        });
    }

    @Test
    void urgenciaUsaUnTickCentralParaCeldasDetalleFiltrosYPaginas() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            assertEquals("Por vencer", f.label("detalleUrgencia").getText());
            clearInvocations(f.atencion, f.catalogo);
            f.reloj.instante = f.reloj.instante.plusSeconds(16 * 60);
            f.tick();
            f.layout();
            assertEquals("Retrasada", f.label("detalleUrgencia").getText());
            assertTrue(f.tabla.lookupAll(".entrega-etiqueta").stream()
                    .filter(Label.class::isInstance).map(Label.class::cast).anyMatch(l -> l.getText().equals("Retrasada")));
            f.boton("btnSiguiente").fire();
            f.tabla.getSelectionModel().selectFirst();
            assertEquals("Retrasada", f.label("detalleUrgencia").getText());
            f.seleccionar("servicioFiltro", "Lavado básico");
            f.tabla.getSelectionModel().selectFirst();
            assertEquals("Retrasada", f.label("detalleUrgencia").getText());
            verify(f.atencion, times(2)).consultar(any(), anyBoolean(), anyInt(), eq(5));
            verifyNoInteractions(f.catalogo);
        });
    }

    @Test
    void relojSeDetieneAlSalirYOcultarYSeActualizaAlRegresar() throws Exception {
        enFx(f -> {
            assertEquals(Animation.Status.RUNNING, f.timeline().getStatus());
            f.tabla.getSelectionModel().selectFirst();
            f.stage.getScene().setRoot(new StackPane());
            assertEquals(Animation.Status.STOPPED, f.timeline().getStatus());
            f.reloj.instante = f.reloj.instante.plusSeconds(16 * 60);
            f.stage.getScene().setRoot(f.root);
            assertEquals(Animation.Status.RUNNING, f.timeline().getStatus());
            assertEquals("Retrasada", f.label("detalleUrgencia").getText());
            f.stage.hide();
            assertEquals(Animation.Status.STOPPED, f.timeline().getStatus());
            f.stage.show();
            assertEquals(Animation.Status.RUNNING, f.timeline().getStatus());
            f.controller.cerrar();
            assertEquals(Animation.Status.STOPPED, f.timeline().getStatus());
        });
    }

    @Test
    void cambioDeDiaReaplicaPeriodosSinConsultarPostgres() throws Exception {
        enFx(f -> {
            clearInvocations(f.atencion, f.catalogo);
            f.reloj.instante = f.reloj.instante.plusSeconds(24 * 3600);
            f.tick();
            assertTrue(f.tabla.getItems().isEmpty());
            f.sinSeleccion();
            verify(f.atencion, times(1)).consultar(any(), anyBoolean(), anyInt(), eq(5));
            verifyNoInteractions(f.catalogo);
        });
    }

    @Test
    void dosTamanosConservanTablaLegibleYGeneranCapturasSinteticas() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            for (int ancho : new int[]{960,1440}) {
                f.stage.setWidth(ancho);
                f.stage.setHeight(900);
                f.root.resize(ancho, 900); // Lay out the requested viewport without waiting for a native resize pulse.
                f.layout();
                VBox tabla = (VBox)f.nodo("tablaPanel");
                VBox detalle = (VBox)f.nodo("detallePanel");
                assertTrue(tabla.getWidth() >= 600, "Tabla legible en ancho " + ancho);
                if (ancho == 960) assertEquals(tabla.getLayoutX(), detalle.getLayoutX(), 1.0);
                else assertTrue(detalle.getLayoutX() > tabla.getLayoutX());
                var tarjetas = (FlowPane)f.nodo("tarjetas");
                assertTrue(tarjetas.getChildren().stream().allMatch(n -> Math.abs(n.getLayoutY() - tarjetas.getChildren().getFirst().getLayoutY()) < 1),
                        "Las cuatro tarjetas deben caber en la misma fila a " + ancho);
                f.capturar("atencion-" + ancho + ".png");
            }
        });
    }

    private static void enFx(Comprobacion comprobacion) throws Exception {
        enFx(AtencionVistaTest.class.getResource("/views/modulos/atencion.fxml"),comprobacion);
    }
    private static void enFx(java.net.URL recurso, Comprobacion comprobacion) throws Exception {
        var tarea = new FutureTask<Void>(() -> {
            try (var f = new Fixture(recurso)) { comprobacion.ejecutar(f); }
            return null;
        });
        Platform.runLater(tarea);
        try { tarea.get(30, TimeUnit.SECONDS); }
        catch (ExecutionException e) {
            if (e.getCause() instanceof AssertionError assertion) throw assertion;
            throw e;
        }
    }
    @FunctionalInterface interface Comprobacion { void ejecutar(Fixture f) throws Exception; }

    private static class RelojMutable extends Clock {
        Instant instante = Instant.parse("2026-10-25T15:00:00Z");
        @Override public ZoneId getZone() { return ZoneId.of("America/Lima"); }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instante, zone); }
        @Override public Instant instant() { return instante; }
    }

    private static class Fixture implements AutoCloseable {
        final RelojMutable reloj = new RelojMutable();
        final AtencionService atencion = mock(AtencionService.class);
        final ServicioService catalogo = mock(ServicioService.class);
        final AlertManager alertas = mock(AlertManager.class);
        final AccesoService acceso = mock(AccesoService.class);
        final AtencionController controller = new AtencionController(acceso, atencion, alertas, catalogo, reloj);
        final List<OrdenAtencion> ordenes = new ArrayList<>();
        final FXMLLoader loader;
        final GenericApplicationContext contexto =
                new GenericApplicationContext();
        final Stage stage = new Stage();
        final Parent root;
        final TableView<OrdenAtencion> tabla;
        final Servicio lavado = Servicio.builder().idServicio(7).nombre("Lavado básico")
                .descripcion("Limpieza exterior del vehículo").precioBase(new BigDecimal("30.00")).activo(true).build();
        final Servicio encerado = Servicio.builder().idServicio(8).nombre("Encerado")
                .descripcion("Protección y brillo exterior").precioBase(new BigDecimal("40.00")).activo(true).build();

        Fixture() throws Exception { this(AtencionVistaTest.class.getResource("/views/modulos/atencion.fxml")); }
        @SuppressWarnings("unchecked") Fixture(java.net.URL recurso) throws Exception {
            loader = new FXMLLoader(recurso);
            for (int i=1; i<=8; i++) ordenes.add(orden(i, switch (i) {
                case 7 -> EstadoOrden.PAGADA;
                case 6 -> EstadoOrden.FINALIZADA;
                case 5 -> EstadoOrden.ENTREGADA;
                default -> EstadoOrden.EN_PROCESO;
            }));
            var historico = Servicio.builder().idServicio(9).nombre("Servicio histórico").activo(false).build();
            ordenes.getFirst().setDetalles(List.of(detalle(historico)));
            when(atencion.consultar(any(), anyBoolean(), anyInt(), anyInt())).thenAnswer(inv -> {
                var resultado = AtencionPresentacion.evaluar(ordenes, inv.getArgument(0), LocalDate.now(reloj), inv.getArgument(1));
                return new Vista(AtencionPresentacion.paginar(resultado.ordenes(), inv.getArgument(2), inv.getArgument(3)), resultado.indicadores());
            });
            when(atencion.serviciosEnOrdenes()).thenAnswer(inv -> ordenes.stream().flatMap(o -> o.getDetalles().stream())
                    .map(DetalleOrden::getServicio).distinct().toList());
            when(catalogo.listarServiciosActivos()).thenReturn(List.of(lavado, encerado));
            when(alertas.confirmar(any(), anyString(), anyString())).thenReturn(true);
            contexto.registerBean(AtencionController.class, () -> controller);
            contexto.refresh();
            loader.setControllerFactory(contexto::getBean);
            root = loader.load();
            var scene = new Scene(root, 1440,900);
            scene.getStylesheets().add(getClass().getResource("/css/general.css").toExternalForm());
            scene.getStylesheets().add(getClass().getResource("/css/modules.css").toExternalForm());
            stage.setScene(scene);
            stage.setOpacity(0); // Exercise lifecycle without showing a visible test window.
            stage.show();
            tabla = (TableView<OrdenAtencion>)nodo("tabla");
            layout();
        }

        OrdenAtencion orden(int id, EstadoOrden estado) {
            return OrdenAtencion.builder().idOrden(id).estado(estado).fechaHoraIngreso(LocalDateTime.of(2026,10,25,9,id))
                    .fechaHoraEntregaEstimada(LocalDateTime.of(2026,10,25,10,15))
                    .fechaHoraFinalizacion(estado == EstadoOrden.EN_PROCESO ? null : LocalDateTime.of(2026,10,25,9,30))
                    .cliente(Cliente.builder().idCliente(id).nombreRazon("Ana Pérez " + id).tipoDocumento(TipoDocumento.DNI)
                            .nroDocumento("12345678").telefono("999999999").correo("ana@ejemplo.test").build())
                    .vehiculo(Vehiculo.builder().placa("ABC-12" + id).marca("Toyota").modelo("Corolla")
                            .color("Blanco").tipoVehiculo("Sedán").build())
                    .observaciones("Cliente solicita limpieza de asientos y revisión del acabado.")
                    .detalles(id == 8 ? List.of(detalle(lavado),detalle(encerado)) : List.of(detalle(id % 2 == 0 ? encerado : lavado)))
                    .build();
        }
        DetalleOrden detalle(Servicio s) {
            return DetalleOrden.builder().servicio(s).cantidad((short)1).precioAplicado(s.getPrecioBase()).build();
        }
        void buscarTexto(String texto) {
            ((TextField)nodo("buscar")).setText(texto);
            pausaFx(600);
        }
        Node nodo(String id) { return (Node)loader.getNamespace().get(id); }
        Label label(String id) { return (Label)nodo(id); }
        Button boton(String id) { return (Button)nodo(id); }
        void ordenarCabecera(String id, TableColumn.SortType direccion) {
            var columna = (TableColumn<?,?>)loader.getNamespace().get(id);
            layout();
            var cabecera = tabla.lookupAll(".column-header").stream()
                    .filter(javafx.scene.control.skin.TableColumnHeader.class::isInstance)
                    .map(javafx.scene.control.skin.TableColumnHeader.class::cast)
                    .filter(h -> h.getTableColumn()==columna).findFirst().orElseThrow();
            for (int intento=0; intento<3; intento++) {
                if (tabla.getSortOrder().size()==1 && tabla.getSortOrder().getFirst()==columna
                        && columna.getSortType()==direccion) return;
                for (var tipo : List.of(javafx.scene.input.MouseEvent.MOUSE_PRESSED,javafx.scene.input.MouseEvent.MOUSE_RELEASED))
                    cabecera.fireEvent(new javafx.scene.input.MouseEvent(tipo,10,10,10,10,
                            javafx.scene.input.MouseButton.PRIMARY,1,false,false,false,false,
                            tipo==javafx.scene.input.MouseEvent.MOUSE_PRESSED,false,false,false,false,true,
                            new javafx.scene.input.PickResult(cabecera,10,10)));
            }
            assertEquals(List.of(columna),tabla.getSortOrder());
            assertEquals(direccion,columna.getSortType());
        }
        @SuppressWarnings("unchecked") void seleccionar(String id, String texto) {
            ComboBox<Object> combo = (ComboBox<Object>)nodo(id);
            combo.setValue(combo.getItems().stream().filter(o -> o.toString().equals(texto)).findFirst().orElseThrow());
        }
        void sinSeleccion() {
            assertNull(tabla.getSelectionModel().getSelectedItem());
            assertFalse(nodo("detalleContenido").isVisible());
            assertTrue(label("detalleCliente").getText().isEmpty());
            for (var id : List.of("btnEditar", "btnFinalizar", "btnEntregar")) assertTrue(boton(id).isDisabled());
        }
        Timeline timeline() throws Exception {
            var field = AtencionController.class.getDeclaredField("reloj");
            field.setAccessible(true);
            return (Timeline)field.get(controller);
        }
        void tick() throws Exception { timeline().getKeyFrames().getFirst().getOnFinished().handle(new ActionEvent()); }
        void invocarFinalizar() throws Exception {
            var metodo = AtencionController.class.getDeclaredMethod("finalizar");
            metodo.setAccessible(true); metodo.invoke(controller);
        }
        void layout() { root.applyCss(); root.layout(); root.applyCss(); root.layout(); }
        void capturar(String nombre) throws Exception {
            WritableImage img = root.snapshot(null, null);
            var salida = new BufferedImage((int)img.getWidth(), (int)img.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int y=0; y<salida.getHeight(); y++) for (int x=0; x<salida.getWidth(); x++) {
                salida.setRGB(x,y,img.getPixelReader().getArgb(x,y));
            }
            Path path = Path.of("target/atencion-filtros-5g4", nombre);
            Files.createDirectories(path.getParent());
            ImageIO.write(salida,"png",path.toFile());
        }
        @Override public void close() { controller.cerrar(); stage.close(); contexto.close(); }
    }
}
