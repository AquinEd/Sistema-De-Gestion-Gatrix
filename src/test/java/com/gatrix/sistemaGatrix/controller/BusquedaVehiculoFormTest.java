package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.BusquedaClienteFormTest.Fixture;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.AtencionService.FichaVehiculo;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.stage.Window;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;

import static com.gatrix.sistemaGatrix.controller.BusquedaClienteFormTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BusquedaVehiculoFormTest {
    static final FichaVehiculo AUTO = new FichaVehiculo(9, "ABC-123", "Marca", "Modelo", "Azul", "Sedán");
    static final FichaVehiculo OTRO = new FichaVehiculo(10, "DEF-456", "Otra", "", "", "");
    Fixture f;
    Button buscar;

    @BeforeAll static void iniciar() throws Exception { iniciarFx(); }
    @BeforeEach void abrir() throws Exception {
        f = fx(Fixture::new);
        buscar = fx(() -> (Button) f.ns.get("btnBuscarVehiculo"));
    }
    @AfterEach void cerrar() throws Exception { f.close(); }

    void identificar() throws Exception {
        fx(() -> {
            f.documento("12345678");
            when(f.servicio.buscarCliente(any(), anyString())).thenReturn(Optional.of(existente()));
            return null;
        });
        f.consultar(f.buscar::fire);
    }

    CompletableFuture<Void> iniciarConsulta(Runnable accion) throws Exception {
        return fx(() -> {
            var fin = new CompletableFuture<Void>();
            buscar.disableProperty().addListener((obs, anterior, deshabilitado) -> {
                if (!deshabilitado) fin.complete(null);
            });
            accion.run();
            return fin;
        });
    }

    @Test void documentoEscritoOPlacaInvalidaNoConsultan() throws Exception {
        fx(() -> {
            f.documento("12345678");
            buscar.fire();
            verify(f.alertas).informacion(eq(f.stage), eq("Identifica al cliente"), anyString());
            f.campo("placa").setText("ABC");
            buscar.fire();
            verify(f.alertas).advertencia(eq(f.stage), eq("Revisa la placa"), anyString());
            verifyNoInteractions(f.servicio);
            return null;
        });
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void botonYAtajoRecuperanMismoVehiculo(boolean teclado) throws Exception {
        identificar();
        fx(() -> {
            Label indicador = (Label) f.ns.get("indicadorAtajoPlaca");
            assertEquals("Atajo: Ctrl+Shift+P", indicador.getText());
            assertTrue(indicador.isVisible());
            buscar.setDisable(true);
            assertFalse(indicador.isVisible());
            assertFalse(indicador.isManaged());
            buscar.setDisable(false);
            f.campo("placa").setText("abc123");
            f.campo("placa").requestFocus();
            when(f.servicio.consultarVehiculos(42, TipoDocumento.DNI, "12345678", "ABC-123")).thenReturn(List.of(AUTO));
            return null;
        });
        iniciarConsulta(() -> {
            if (!teclado) buscar.fire();
            else for (int i = 0; i < 2; i++) Event.fireEvent(f.campo("placa"),
                    new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.P, true, true, false, false));
        }).get(10, TimeUnit.SECONDS);
        fx(() -> {
            verify(f.servicio).consultarVehiculos(42, TipoDocumento.DNI, "12345678", "ABC-123");
            assertEquals("Marca", f.campo("vehiculo").getText());
            assertFalse(f.campo("vehiculo").isEditable());
            assertEquals("Cliente existente", f.campo("cliente").getText());
            if (teclado) f.campo("documento").setText("87654321");
            else f.campo("placa").setText("DEF-456");
            assertTrue(f.campo("vehiculo").isEditable());
            assertTrue(f.campo("modelo").getText().isEmpty());
            assertEquals(teclado ? "" : "DEF-456", f.campo("placa").getText());
            return null;
        });
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"false,1", "false,2", "true,2"})
    void selectorExplicitoPermiteCancelarOElegirSegundo(boolean confirmar, int cantidad) throws Exception {
        identificar();
        fx(() -> {
            when(f.servicio.consultarVehiculos(42, TipoDocumento.DNI, "12345678", ""))
                    .thenReturn(List.of(AUTO, OTRO).subList(0, cantidad));
            return null;
        });
        var fin = iniciarConsulta(buscar::fire);
        DialogPane panel = null;
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (panel == null && System.nanoTime() < limite) {
            panel = fx(() -> Window.getWindows().stream().filter(w -> w != f.stage && w.isShowing())
                    .map(w -> w.getScene().getRoot()).filter(DialogPane.class::isInstance)
                    .map(DialogPane.class::cast).findFirst().orElse(null));
            if (panel == null) Thread.sleep(10);
        }
        assertNotNull(panel);
        final DialogPane selector = panel;
        fx(() -> {
            ListView<?> lista = (ListView<?>) selector.getContent();
            selector.applyCss();
            assertTrue(lista.getStyleClass().contains("service-list"));
            assertEquals(SelectionMode.SINGLE, lista.getSelectionModel().getSelectionMode());
            assertEquals(((ListView<?>) f.ns.get("servicios")).getBorder(), lista.getBorder());
            Button aceptar = (Button) selector.lookupButton(selector.getButtonTypes().getFirst());
            assertTrue(aceptar.isDisabled());
            assertNull(lista.getSelectionModel().getSelectedItem());
            lista.getSelectionModel().select(cantidad - 1);
            if (confirmar) aceptar.fire();
            else ((Button) selector.lookupButton(ButtonType.CANCEL)).fire();
            return null;
        });
        fin.get(10, TimeUnit.SECONDS);
        fx(() -> {
            assertEquals(confirmar ? "DEF-456" : "", f.campo("placa").getText());
            assertEquals(confirmar ? "Otra" : "", f.campo("vehiculo").getText());
            return null;
        });
    }

    @Test void guardarTransmiteAmbosIdsYConservaElServicioElegido() throws Exception {
        identificar();
        fx(() -> {
            f.campo("placa").setText("ABC123");
            ((ComboBox<?>) f.ns.get("operario")).getSelectionModel().selectFirst();
            ((ListView<?>) f.ns.get("servicios")).getSelectionModel().selectFirst();
            when(f.servicio.consultarVehiculos(any(), any(), anyString(), anyString())).thenReturn(List.of(AUTO));
            return null;
        });
        iniciarConsulta(buscar::fire).get(10, TimeUnit.SECONDS);
        fx(() -> {
            ((Button) f.ns.get("btnGuardar")).fire();
            verify(f.servicio).guardarOrden(isNull(), eq("Cliente existente"), eq(TipoDocumento.DNI),
                    eq("12345678"), anyString(), anyString(), eq("ABC-123"), eq("Marca"), eq("Modelo"),
                    eq("Azul"), eq("Sedán"), any(), any(), any(), argThat(lista -> lista.size() == 1),
                    anyString(), any(), eq(42), eq(9));
            return null;
        });
    }

    @Test void otraAperturaNoReutilizaLosFiltrosDeLaPlacaAnterior() throws Exception {
        var anterior = f;
        anterior.close();
        f = fx(Fixture::new);
        buscar = fx(() -> (Button) f.ns.get("btnBuscarVehiculo"));
        identificar();
        fx(() -> {
            f.controller.setDialogStage(f.stage);
            f.campo("placa").setText("ABC123");
            f.campo("placa").requestFocus();
            return null;
        });
        iniciarConsulta(() -> Event.fireEvent(f.campo("placa"),
                new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.P, true, true, false, false)))
                .get(10, TimeUnit.SECONDS);
        verify(f.servicio).consultarVehiculos(42, TipoDocumento.DNI, "12345678", "ABC-123");
        verifyNoInteractions(anterior.servicio);
    }

    @Test void sinVehiculosFalloTecnicoYPlacaAjenaTienenMensajesDistintos() throws Exception {
        identificar();
        fx(() -> {
            when(f.servicio.consultarVehiculos(any(), any(), anyString(), anyString())).thenReturn(List.of())
                    .thenThrow(new IllegalStateException("detalle interno"))
                    .thenThrow(new com.gatrix.sistemaGatrix.model.service.AtencionService.VehiculoDeOtroClienteException());
            return null;
        });
        iniciarConsulta(buscar::fire).get(10, TimeUnit.SECONDS);
        fx(() -> {
            verify(f.alertas).informacion(eq(f.stage), anyString(), contains("no tiene vehículos"));
            f.campo("placa").setText("ABC123");
            return null;
        });
        iniciarConsulta(buscar::fire).get(10, TimeUnit.SECONDS);
        iniciarConsulta(buscar::fire).get(10, TimeUnit.SECONDS);
        fx(() -> {
            verify(f.alertas).error(eq(f.stage), anyString(), argThat(s -> !s.contains("interno")));
            verify(f.alertas).advertencia(eq(f.stage), eq("Revisa la asociación"),
                    eq("La placa pertenece a un vehículo de otro cliente. Verifique el número de placa ingresado."));
            assertTrue(f.campo("vehiculo").isEditable());
            assertTrue(f.campo("vehiculo").getText().isEmpty());
            return null;
        });
    }

    @Test void cambioDePlacaDescartaRespuestaTardia() throws Exception {
        identificar();
        var liberar = new CountDownLatch(1);
        fx(() -> {
            f.campo("placa").setText("ABC-123");
            when(f.servicio.consultarVehiculos(any(), any(), anyString(), anyString())).thenAnswer(inv -> {
                assertFalse(Platform.isFxApplicationThread());
                assertTrue(liberar.await(5, TimeUnit.SECONDS));
                return List.of(AUTO);
            });
            return null;
        });
        var fin = iniciarConsulta(buscar::fire);
        fx(() -> { f.campo("placa").setText("DEF-456"); return null; });
        liberar.countDown();
        fin.get(10, TimeUnit.SECONDS);
        fx(() -> { assertTrue(f.campo("vehiculo").getText().isEmpty()); return null; });
    }

    @Test void confirmacionCanceladaYConsultaVaciaConservanDatosManuales() throws Exception {
        identificar();
        fx(() -> {
            f.campo("placa").setText("ABC-123");
            f.campo("vehiculo").setText("Manual");
            when(f.servicio.consultarVehiculos(any(), any(), anyString(), anyString()))
                    .thenReturn(List.of(AUTO)).thenReturn(List.of());
            return null;
        });
        iniciarConsulta(buscar::fire).get(10, TimeUnit.SECONDS);
        iniciarConsulta(buscar::fire).get(10, TimeUnit.SECONDS);
        fx(() -> {
            verify(f.alertas).confirmar(eq(f.stage), eq("Reemplazar datos del vehículo"), anyString());
            verify(f.alertas).informacion(eq(f.stage), eq("Vehículo no encontrado"), anyString());
            assertTrue(f.campo("vehiculo").isEditable());
            assertEquals("Manual", f.campo("vehiculo").getText());
            return null;
        });
    }
}
