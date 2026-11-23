package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.config.ValidationConfig;
import com.gatrix.sistemaGatrix.controller.formularios.MovimientoInventarioController;
import com.gatrix.sistemaGatrix.controller.formularios.ProductoFormController;
import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.entity.TipoMovimiento;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSession;
import com.gatrix.sistemaGatrix.util.validation.FormValidator;
import com.gatrix.sistemaGatrix.util.style.StyleManager;
import javafx.animation.PauseTransition;
import javafx.util.Duration;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AlmacenFormValidationTest {
    @BeforeAll static void iniciarFx() throws Exception {
        var latch = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); latch.countDown(); };
        try { Platform.startup(inicio); } catch (IllegalStateException e) { Platform.runLater(inicio); }
        assertTrue(latch.await(20, TimeUnit.SECONDS));
    }

    // Regresión de presentación 4B: mismas reglas de 4A, mensajes junto al control.
    @Test void aperturaNoRevelaErroresInclusoConValoresPrecargados() throws Exception {
        Fixture f = enFxValor(Fixture::new);
        try {
            Vista p = enFxValor(f::producto);
            Vista m = enFxValor(f::movimiento);
            enFx(() -> {
                ((ProductoFormController) p.controller()).configure(f.producto, null);
                // Cambios programáticos antes de interactuar tampoco revelan errores.
                p.texto("nombre").setText(" ");
                m.texto("cantidad").setText("0");
            });
            esperarDebounce();
            enFx(() -> {
                for (Vista v : List.of(p, m)) {
                    for (Object objeto : v.loader.getNamespace().values()) {
                        if (objeto instanceof Label label && label.getStyleClass().contains("field-error-message")) {
                            assertFalse(label.isVisible());
                            assertEquals("", label.getText());
                            assertTrue(label.isManaged());
                            assertNotNull(label.getLabelFor());
                        }
                    }
                }
                assertFalse(p.texto("nombre").getStyleClass().contains(FormValidator.ERROR_CLASS));
                assertFalse(m.texto("cantidad").getStyleClass().contains(FormValidator.ERROR_CLASS));
                p.invocar("cancelar");
                m.invocar("cancelar");
            });
        } finally { enFx(f::close); }
    }

    @Test void guardarRevelaCamposYEnfocaSegunPrecedenciaSinAlertasDuplicadas() throws Exception {
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                var p = f.producto();
                p.stage.show();
                p.invocar("guardar");
                assertSame(p.texto("nombre"), p.stage.getScene().getFocusOwner());
                for (String id : List.of("nombre", "categoria", "stock", "minimo", "costo")) {
                    assertTrue(p.mensaje(id).isVisible(), id);
                    assertTrue(((Control) p.loader.getNamespace().get(id)).getStyleClass().contains(FormValidator.ERROR_CLASS));
                }
                assertFalse(p.mensaje("proveedor").isVisible());
                // Inyecta un histórico inválido para probar la validación independientemente del filtro de edición.
                p.texto("nombre").setTextFormatter(null);
                p.texto("nombre").setText("n".repeat(121));
                p.invocar("guardar");
                assertSame(p.combo("categoria"), p.stage.getScene().getFocusOwner(),
                        "La categoría obligatoria conserva prioridad frente a nombre largo");
                assertEquals("", p.error());
                var m = f.movimiento();
                m.stage.show();
                m.invocar("guardar");
                assertSame(m.combo("tipo"), m.stage.getScene().getFocusOwner());
                assertTrue(m.mensaje("tipo").isVisible());
                assertTrue(m.mensaje("producto").isVisible());
                assertTrue(m.mensaje("cantidad").isVisible());
                assertFalse(m.mensaje("motivo").isVisible());
                assertEquals("", m.error());
                avisos.verifyNoInteractions();
            }
        });
    }

    @Test void perderFocoValidaSoloElCampoVisitadoYCorreccionEsReactiva() throws Exception {
        Fixture f = enFxValor(Fixture::new);
        try {
            for (String formulario : List.of("producto-form", "movimiento-inventario")) {
                Vista v = enFxValor(() -> f.cargar(formulario));
                String id = formulario.equals("producto-form") ? "nombre" : "cantidad";
                enFx(() -> {
                    v.stage.show();
                    v.stage.requestFocus();
                    v.texto(id).requestFocus();
                });
                enFx(() -> {
                    assertTrue(v.texto(id).isFocused());
                    v.combo(formulario.equals("producto-form") ? "categoria" : "tipo").requestFocus();
                    assertTrue(v.mensaje(id).isVisible());
                    assertFalse(v.mensaje(formulario.equals("producto-form") ? "stock" : "producto").isVisible());
                    v.texto(id).setText(formulario.equals("producto-form") ? "Producto válido" : "2");
                });
                esperarDebounce();
                enFx(() -> {
                    assertFalse(v.mensaje(id).isVisible());
                    assertEquals("", v.mensaje(id).getText());
                    v.stage.close();
                });
            }
        } finally { enFx(f::close); }
    }

    @Test void stockInsuficienteYFalloTecnicoConservanTratamientoGeneral() throws Exception {
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                var m = f.movimiento();
                m.stage.show();
                m.combo("tipo").setValue(TipoMovimiento.SALIDA);
                m.combo("producto").setValue(f.producto);
                m.texto("cantidad").setText("6");
                avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
                doThrow(new IllegalArgumentException("Stock insuficiente."))
                        .when(f.servicio).registrarMovimiento(any(), any(), anyInt(), anyString());
                m.invocar("guardar");
                assertEquals("Stock insuficiente.", m.error());
                assertFalse(m.mensaje("cantidad").isVisible());
                avisos.verify(() -> AlmacenAvisos.advertencia(m.stage, "Revisa el movimiento", "Stock insuficiente."));
                doThrow(new RuntimeException("Fallo técnico sintético"))
                        .when(f.servicio).registrarMovimiento(any(), any(), anyInt(), anyString());
                m.invocar("guardar");
                assertEquals(com.gatrix.sistemaGatrix.util.dialog.GuardadoFormulario.resultadoNoConfirmado("el registro del movimiento"), m.error());
                assertTrue(m.stage.isShowing());
                assertEquals("6", m.texto("cantidad").getText());
                assertFalse(m.mensaje("cantidad").isVisible());
                avisos.verify(() -> AlmacenAvisos.error(m.stage, "Error de inventario", m.error()));
            }
        });
    }

    @Test void mensajesConCssRealNoDesplazanControlesNiDesbordanVentanaMinima() throws Exception {
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                for (String formulario : List.of("producto-form", "movimiento-inventario")) {
                    Vista v = f.cargar(formulario);
                    v.stage.show();
                    Parent root = v.stage.getScene().getRoot();
                    root.applyCss();
                    root.layout();
                    var tarjeta = root.getChildrenUnmodifiable().getFirst();
                    var limites = tarjeta.localToScene(tarjeta.getLayoutBounds());
                    assertTrue(limites.getMinY() >= 36 && limites.getMaxY() <= 564,
                            formulario + ": la tarjeta debe respetar el margen de la ventana mínima: " + limites);
                    var posiciones = new java.util.HashMap<Control, javafx.geometry.Bounds>();
                    for (Object objeto : v.loader.getNamespace().values()) {
                        if (objeto instanceof Control control) posiciones.put(control, control.localToScene(control.getLayoutBounds()));
                    }
                    v.invocar("guardar");
                    root.applyCss();
                    root.layout();
                    posiciones.forEach((control, antes) -> {
                        var despues = control.localToScene(control.getLayoutBounds());
                        assertEquals(antes.getMinY(), despues.getMinY(), 0.1, control.getId());
                        assertTrue(despues.getMinY() >= 0 && despues.getMaxY() <= 600, control.getId());
                        if (control instanceof Label label && label.isVisible() && label.getLabelFor() != null) {
                            Control campo = (Control) label.getLabelFor();
                            assertSame(campo.getParent(), label.getParent());
                            assertTrue(despues.getMinY() >= campo.localToScene(campo.getLayoutBounds()).getMaxY());
                        }
                    });
                    // Capturas de QA regenerables, solo en target (fuera del diff).
                    var imagen = root.snapshot(null, null);
                    var salida = new java.awt.image.BufferedImage((int) imagen.getWidth(), (int) imagen.getHeight(),
                            java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    for (int y = 0; y < salida.getHeight(); y++)
                        for (int x = 0; x < salida.getWidth(); x++) salida.setRGB(x, y, imagen.getPixelReader().getArgb(x, y));
                    javax.imageio.ImageIO.write(salida, "png", new java.io.File("target/" + formulario + "-4b.png"));
                    v.stage.close();
                }
                avisos.verifyNoInteractions();
            }
        });
    }

    // Caracterización: FXML real y fábrica Spring; servicios y avisos aislados, sin datasource.
    @Test void productoConservaObligatoriosLimitesYMensajes() throws Exception {
        enFx(() -> {
            try (var f = new Fixture()) {
                var vista = f.producto();
                comprobarErrorProducto(f, vista, "nombre", "Completa el nombre y la categoría del producto.");
                vista.texto("nombre").setText("   ");
                comprobarErrorProducto(f, vista, "nombre", "Completa el nombre y la categoría del producto.");
                // Esta prueba ejercita validateAll incluso si se omite el filtro de edición.
                vista.texto("nombre").setTextFormatter(null);
                vista.texto("nombre").setText("n".repeat(121));
                vista.combo("categoria").setValue("Químicos");
                comprobarErrorProducto(f, vista, "nombre", "El nombre no puede superar 120 caracteres.");
                vista.texto("nombre").setText("n".repeat(120));
                vista.combo("categoria").setValue("c".repeat(61));
                comprobarErrorProducto(f, vista, "categoria", "La categoría no puede superar 60 caracteres.");
                vista.combo("categoria").setValue("c".repeat(60));
                vista.texto("proveedor").setText("p".repeat(121));
                comprobarErrorProducto(f, vista, "proveedor", "El proveedor no puede superar 120 caracteres.");
                vista.texto("proveedor").setText("p".repeat(120));
                vista.texto("stock").setText("2147483648");
                comprobarErrorProducto(f, vista, "stock", "Stock inicial: ingresa un entero mayor o igual a cero.");
                vista.texto("stock").setText("0");
                vista.texto("minimo").setText("2147483648");
                comprobarErrorProducto(f, vista, "minimo", "Stock mínimo: ingresa un entero mayor o igual a cero.");
                vista.texto("minimo").setText("0");
                comprobarErrorProducto(f, vista, "costo", "Costo: ingresa un importe válido no negativo.");
            }
        });
    }

    @Test void productoValidoConservaDatosYCancelacionDeConfirmacion() throws Exception {
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                var vista = f.producto();
                vista.texto("nombre").setText(" Nuevo champú ");
                vista.combo("categoria").setValue("Químicos");
                vista.texto("stock").setText("2147483647");
                vista.texto("minimo").setText("0");
                vista.texto("costo").setText("12,30");
                vista.texto("proveedor").setText(" Proveedor ");
                vista.invocar("guardar"); // Confirmación cancelada: aún no escribe.
                verify(f.servicio, never()).guardarProducto(any());
                avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
                vista.invocar("guardar");
                verify(f.servicio).guardarProducto(argThat(p -> "Nuevo champú".equals(p.getNombre())
                        && p.getStock() == Integer.MAX_VALUE && p.getMinimo() == 0
                        && new BigDecimal("12.30").equals(p.getCosto()) && "Proveedor".equals(p.getProveedor())));
            }
        });
    }

    @Test void cancelarNoConsultaDuplicadosYRefrescoFallidoNoNiegaPersistencia() throws Exception {
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                var vista = f.producto();
                ((ProductoFormController) vista.controller()).configure(f.producto,
                        () -> { throw new RuntimeException("Refresco sintético fallido"); });
                clearInvocations(f.servicio);
                vista.invocar("guardar");
                verifyNoInteractions(f.servicio);
                avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
                vista.invocar("guardar");
                verify(f.servicio).guardarProducto(any());
                avisos.verify(() -> AlmacenAvisos.advertencia(any(), eq("Producto guardado"),
                        eq("El producto se guardó, pero no se pudo actualizar Almacén. Usa Refrescar para volver a cargarlo.")));
                avisos.verify(() -> AlmacenAvisos.error(any(), anyString(), anyString()), never());
            }
        });
    }

    @Test void edicionNoReenviaStockYRechazaDuplicados() throws Exception {
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                var vista = f.producto();
                ((ProductoFormController) vista.controller()).configure(f.producto, null);
                assertFalse(vista.texto("stock").isEditable());
                vista.texto("stock").clear();
                vista.texto("nombre").setText(" Otro ");
                when(f.servicio.existeNombreParaFormulario("Otro", 1)).thenReturn(true);
                avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
                vista.invocar("guardar");
                assertEquals("Ya existe un producto con ese nombre.", vista.error());
                assertFalse(vista.mensaje("nombre").isVisible(), "La consulta de duplicados conserva tratamiento general");
                verify(f.servicio, never()).guardarProducto(any());
                vista.texto("nombre").setText("Champú");
                avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
                vista.invocar("guardar");
                verify(f.servicio).guardarProducto(argThat(p -> p.getStock() == null && p.getIdProducto() == 1));
                verify(f.servicio).existeNombreParaFormulario("Champú", 1);
            }
        });
    }

    @Test void formularioAbiertoConservaNombreAnteriorAunqueLaListaYaIncluyaElNuevo() throws Exception {
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                var vista = f.producto();
                ((ProductoFormController) vista.controller()).configure(f.producto, null);
                // El nombre vigente de la misma fila se excluye en la consulta del servicio.
                when(f.servicio.existeNombreParaFormulario("Champú", 1)).thenReturn(false);
                vista.texto("minimo").setText("3");
                avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
                vista.invocar("guardar");
                verify(f.servicio).guardarProducto(argThat(p -> p.getIdProducto() == 1
                        && "Champú".equals(p.getNombre()) && p.getMinimo() == 3));
            }
        });
    }

    @Test void refrescoFallidoNoMuestraErrorDeGuardadoNiPermiteReintento() throws Exception {
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                var vista = f.producto();
                ((ProductoFormController) vista.controller()).configure(f.producto,
                        () -> { throw new RuntimeException("Refresco sintético fallido"); });
                vista.stage.show();
                avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
                vista.invocar("guardar");
                verify(f.servicio).guardarProducto(any());
                assertFalse(vista.stage.isShowing(), "Persistió: cerrar para evitar guardar de nuevo");
                avisos.verify(() -> AlmacenAvisos.error(any(), anyString(), anyString()), never());
                avisos.verify(() -> AlmacenAvisos.advertencia(any(), eq("Producto guardado"), anyString()));
            }
        });
    }

    @Test void falloDelServicioNoEjecutaRefrescoNiCierraFormulario() throws Exception {
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                var vista = f.producto();
                Runnable callback = mock(Runnable.class);
                ((ProductoFormController) vista.controller()).configure(f.producto, callback);
                vista.stage.show();
                avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
                doThrow(new RuntimeException("Fallo sintético")).when(f.servicio).guardarProducto(any());
                vista.invocar("guardar");
                assertTrue(vista.stage.isShowing());
                verifyNoInteractions(callback);
                avisos.verify(() -> AlmacenAvisos.error(any(), eq("Error de inventario"), anyString()));
                avisos.verify(() -> AlmacenAvisos.advertencia(any(), eq("Producto guardado"), anyString()), never());
            }
        });
    }

    @Test void movimientoConservaMensajesYRangos() throws Exception {
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                var vista = f.movimiento();
                vista.invocar("guardar");
                assertEquals("Selecciona el tipo de movimiento.", vista.mensaje("tipo").getText());
                vista.combo("tipo").setValue(TipoMovimiento.ENTRADA);
                vista.invocar("guardar");
                assertEquals("Selecciona un producto.", vista.mensaje("producto").getText());
                vista.combo("producto").setValue(f.producto);
                for (String cantidad : List.of("", "2147483648", "0")) {
                    vista.texto("cantidad").setText(cantidad);
                    vista.invocar("guardar");
                    assertEquals(cantidad.equals("0") ? "La cantidad debe ser mayor que cero."
                            : "Ingresa una cantidad entera válida.", vista.mensaje("cantidad").getText());
                }
                vista.texto("cantidad").setText("1");
                ((TextArea) vista.loader.getNamespace().get("motivo")).setText("m".repeat(251));
                vista.invocar("guardar");
                assertEquals("El motivo no puede superar 250 caracteres.", vista.mensaje("motivo").getText());
                assertEquals("", vista.error());
                avisos.verifyNoInteractions();
                verify(f.servicio, never()).registrarMovimiento(any(), any(), anyInt(), any());
            }
        });
    }

    @Test void movimientoValidoPermiteNuevoIntentoTrasCancelarConfirmacion() throws Exception {
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                var vista = f.movimiento();
                vista.stage.show();
                vista.combo("tipo").setValue(TipoMovimiento.AJUSTE);
                vista.combo("producto").setValue(f.producto);
                vista.texto("cantidad").setText("2147483647");
                ((TextArea) vista.loader.getNamespace().get("motivo")).setText("m".repeat(250));
                vista.invocar("guardar");
                verify(f.servicio, never()).registrarMovimiento(any(), any(), anyInt(), any());
                avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
                vista.invocar("guardar");
                verify(f.servicio).registrarMovimiento(f.producto, TipoMovimiento.AJUSTE,
                        Integer.MAX_VALUE, "m".repeat(250));
                assertFalse(vista.stage.isShowing());
                avisos.verify(() -> AlmacenAvisos.confirmar(any(), eq("Descartar cambios"), anyString()), never());
            }
        });
    }

    @Test void cantidadesRechazanPegadoAmbiguoSinCambiarSeleccion() throws Exception {
        enFx(() -> {
            try (var f = new Fixture()) {
                var p = f.producto();
                var m = f.movimiento();
                for (var campo : List.of(p.texto("stock"), p.texto("minimo"), m.texto("cantidad"))) {
                    campo.setText("1234");
                    campo.selectRange(1, 3);
                    for (String entrada : List.of("-5", "+5", "1,5", "1.5", " 5 ", "a12b")) {
                        campo.replaceSelection(entrada);
                        assertEquals("1234", campo.getText(), entrada);
                        assertEquals(1, campo.getSelection().getStart());
                        assertEquals(3, campo.getCaretPosition());
                    }
                }
            }
        });
    }

    @Test void caracterizacion81EdicionCompletaEnCadaCampoNumerico() throws Exception {
        enFx(() -> {
            try (var f = new Fixture()) {
                var p = f.producto();
                var m = f.movimiento();
                for (var campo : List.of(p.texto("stock"), p.texto("minimo"), m.texto("cantidad")))
                    MascarasNumericas81.entero(campo);
                MascarasNumericas81.decimal(p.texto("costo"));
            }
        });
    }

    @Test void mascarasConservanPegadoCompletoYLimites() throws Exception {
        enFx(() -> {
            try (var f = new Fixture()) {
                var p = f.producto();
                p.texto("stock").replaceText(0, 0, "a12b");
                assertEquals("", p.texto("stock").getText());
                p.texto("stock").setText("12345678901");
                assertEquals("", p.texto("stock").getText());
                p.texto("costo").setText("1.234");
                assertEquals("", p.texto("costo").getText());
                var m = f.movimiento();
                m.texto("cantidad").replaceText(0, 0, "a12b");
                assertEquals("", m.texto("cantidad").getText());
            }
        });
    }

    @Test void dosAperturasDeMovimientoNoCompartenControladorNiVentana() throws Exception {
        enFx(() -> {
            try (var f = new Fixture()) {
                var primera = f.movimiento();
                var segunda = f.movimiento();
                assertNotSame(primera.controller(), segunda.controller(),
                        "Cada FXML necesita su propio controlador con campos y ventana independientes");
                primera.stage.show();
                segunda.stage.show();
                primera.invocar("cancelar");
                assertFalse(primera.stage.isShowing());
                assertTrue(segunda.stage.isShowing());
                assertNull(segunda.combo("tipo").getValue());
            }
        });
    }

    @Test void correccionReactivaYCierreLiberanReglasYTemporizadoresEnAmbosFormularios() throws Exception {
        Fixture f = enFxValor(Fixture::new);
        try {
            for (String formulario : List.of("producto-form", "movimiento-inventario")) {
                for (int apertura = 0; apertura < 3; apertura++) {
                    boolean cancelar = apertura != 1;
                    Vista v = enFxValor(() -> f.cargar(formulario));
                    TextField campo = enFxValor(() -> v.texto(formulario.equals("producto-form") ? "nombre" : "cantidad"));
                    FormValidationSession sesion = enFxValor(v::sesion);
                    enFx(() -> {
                        v.stage.show();
                        campo.setText(formulario.equals("producto-form") ? "   " : "0");
                        sesion.validateAll();
                        assertTrue(campo.getStyleClass().contains(FormValidator.ERROR_CLASS));
                        assertTrue(v.mensaje(formulario.equals("producto-form") ? "nombre" : "cantidad").isVisible());
                        campo.setText(formulario.equals("producto-form") ? "Producto válido" : "2");
                    });
                    esperarDebounce();
                    enFx(() -> {
                        assertFalse(campo.getStyleClass().contains(FormValidator.ERROR_CLASS));
                        assertFalse(v.mensaje(formulario.equals("producto-form") ? "nombre" : "cantidad").isVisible());
                        assertEquals(1, java.util.Collections.frequency(campo.getStyleClass(), FormValidator.VALID_CLASS));
                        // Deja un timer pendiente al cerrar; tampoco debe resucitar estilos después.
                        campo.setText("");
                        if (cancelar) v.invocar("cancelar");
                        else v.stage.close();
                        assertFalse(sesion.isRegistered(campo));
                        assertEquals("", v.mensaje(formulario.equals("producto-form") ? "nombre" : "cantidad").getText());
                        assertThrows(IllegalStateException.class, sesion::validateAll);
                        campo.setText("9999999999");
                    });
                    esperarDebounce();
                    enFx(() -> {
                        assertFalse(campo.getStyleClass().contains(FormValidator.ERROR_CLASS));
                        assertFalse(campo.getStyleClass().contains(FormValidator.VALID_CLASS));
                    });
                }
            }
            enFx(() -> verify(f.servicio, never()).guardarProducto(any()));
            enFx(() -> verify(f.servicio, never()).registrarMovimiento(any(), any(), anyInt(), any()));
        } finally { enFx(f::close); }
    }

    @Test void cancelarYCierreExternoCompartenDecisionSinEscrituras() throws Exception {
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                for (String formulario : List.of("producto-form", "movimiento-inventario")) {
                    for (boolean revertir : List.of(false, true)) {
                        Vista v = f.cargar(formulario);
                        v.stage.show();
                        clearInvocations(f.servicio);
                        TextField campo = v.texto(formulario.equals("producto-form") ? "nombre" : "cantidad");
                        String inicial = campo.getText();
                        campo.setText("23");
                        var cancelar = v.stage.getScene().getRoot().lookupAll(".button").stream()
                                .filter(javafx.scene.control.Button.class::isInstance)
                                .map(javafx.scene.control.Button.class::cast)
                                .filter(b -> "Cancelar".equals(b.getText())).findFirst().orElseThrow();
                        cancelar.fire(); FxTestSupport.awaitAll();
                        assertTrue(v.stage.isShowing());
                        assertEquals("23", campo.getText());
                        if (revertir) campo.setText(inicial);
                        avisos.when(() -> AlmacenAvisos.confirmar(eq(v.stage), eq("Descartar cambios"), anyString()))
                                .thenReturn(true);
                        v.stage.fireEvent(new javafx.stage.WindowEvent(v.stage, javafx.stage.WindowEvent.WINDOW_CLOSE_REQUEST));
                        assertFalse(v.stage.isShowing());
                        avisos.verify(() -> AlmacenAvisos.confirmar(eq(v.stage), eq("Descartar cambios"), anyString()),
                                times(revertir ? 1 : 2));
                        verifyNoInteractions(f.servicio);
                    }
                }
            }
        });
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "gatrix.resourceJar", matches = ".+")
    void formulariosEmpaquetadosAbrenYCierranSinCambios() throws Exception {
        String base = "jar:" + java.nio.file.Path.of(System.getProperty("gatrix.resourceJar")).toAbsolutePath().toUri()
                + "!/BOOT-INF/classes/";
        enFx(() -> {
            try (var f = new Fixture(); var avisos = mockStatic(AlmacenAvisos.class)) {
                for (String nombre : List.of("producto-form", "movimiento-inventario")) {
                    var url = java.net.URI.create(base + "views/formularios/" + nombre + ".fxml").toURL();
                    Vista vista = f.cargar(url);
                    if (vista.controller() instanceof ProductoFormController producto) producto.configure(f.producto, null);
                    var scene = vista.stage.getScene();
                    scene.getStylesheets().setAll(base + "css/general.css", base + "css/modules.css", base + "css/forms.css");
                    for (String css : scene.getStylesheets()) {
                        try (var stream = java.net.URI.create(css).toURL().openStream()) { assertTrue(stream.read() >= 0); }
                    }
                    vista.stage.show();
                    scene.getRoot().applyCss();
                    vista.invocar("cancelar");
                    assertFalse(vista.stage.isShowing());
                }
                avisos.verifyNoInteractions();
            }
        });
    }

    private static void esperarDebounce() throws Exception {
        var latch = new CountDownLatch(1);
        enFx(() -> {
            var pausa = new PauseTransition(Duration.millis(450));
            pausa.setOnFinished(e -> latch.countDown());
            pausa.play();
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS), "El hilo FX debe seguir procesando eventos");
    }

    private static void comprobarErrorProducto(Fixture f, Vista vista, String campo, String esperado) throws Exception {
        try (var avisos = mockStatic(AlmacenAvisos.class)) {
            vista.invocar("guardar");
            assertEquals(esperado, vista.mensaje(campo).getText());
            assertTrue(vista.mensaje(campo).isVisible());
            assertEquals("", vista.error());
            avisos.verifyNoInteractions();
            verify(f.servicio, never()).guardarProducto(any());
        }
    }

    private static class Fixture implements AutoCloseable {
        final ProductoService servicio = mock(ProductoService.class);
        final Producto producto = Producto.builder().idProducto(1).nombre("Champú").categoria("Químicos")
                .stock(5).minimo(1).costo(BigDecimal.TEN).build();
        final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        final java.util.ArrayList<Stage> ventanas = new java.util.ArrayList<>();
        Fixture() {
            when(servicio.listarProductos()).thenReturn(List.of(producto));
            context.registerBean(ProductoService.class, () -> servicio);
            context.register(ValidationConfig.class, FormValidationSessionFactory.class,
                    ProductoFormController.class, MovimientoInventarioController.class);
            FxTestSupport.register(context); context.refresh();
        }
        Vista producto() throws Exception {
            Vista v = cargar("producto-form");
            ((ProductoFormController) v.controller()).configure(null, null);
            return v;
        }
        Vista movimiento() throws Exception { return cargar("movimiento-inventario"); }
        Vista cargar(String nombre) throws Exception {
            return cargar(getClass().getResource("/views/formularios/" + nombre + ".fxml"));
        }
        Vista cargar(java.net.URL recurso) throws Exception {
            var loader = new FXMLLoader(recurso);
            loader.setControllerFactory(context::getBean);
            Parent root = loader.load(); FxTestSupport.await(loader.getController());
            var stage = new Stage(javafx.stage.StageStyle.TRANSPARENT);
            ventanas.add(stage);
            stage.setScene(new Scene(root, 900, 600));
            StyleManager.applyForms(stage.getScene());
            ((com.gatrix.sistemaGatrix.util.dialog.DialogController) loader.getController()).setDialogStage(stage);
            return new Vista(loader, stage);
        }
        @Override public void close() { ventanas.forEach(Stage::close); context.close(); }
    }
    private record Vista(FXMLLoader loader, Stage stage) {
        Object controller() { return loader.getController(); }
        TextField texto(String id) { return (TextField) loader.getNamespace().get(id); }
        @SuppressWarnings("unchecked") ComboBox<Object> combo(String id) {
            return (ComboBox<Object>) loader.getNamespace().get(id);
        }
        String error() { return ((Label) loader.getNamespace().get("error")).getText(); }
        Label mensaje(String campo) { return (Label) loader.getNamespace().get(campo + "Error"); }
        FormValidationSession sesion() throws Exception {
            var field = controller().getClass().getDeclaredField("validation");
            field.setAccessible(true);
            return (FormValidationSession) field.get(controller());
        }
        void invocar(String nombre) throws Exception {
            boolean pendiente = FxTestSupport.isBusy(controller());
            var metodo = controller().getClass().getDeclaredMethod(nombre);
            metodo.setAccessible(true);
            metodo.invoke(controller());
            if (!pendiente) FxTestSupport.await(controller());
        }
    }
    private static void enFx(Accion accion) throws Exception {
        enFxValor(() -> { accion.run(); return null; });
    }
    private static <T> T enFxValor(Callable<T> accion) throws Exception {
        var task = new FutureTask<T>(accion);
        Platform.runLater(task);
        try { return task.get(30, TimeUnit.SECONDS); }
        catch (ExecutionException e) {
            if (e.getCause() instanceof AssertionError assertion) throw assertion;
            throw e;
        }
    }
    private interface Accion { void run() throws Exception; }
}
