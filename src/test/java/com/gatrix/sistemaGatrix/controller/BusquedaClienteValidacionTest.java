package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.TipoDocumento;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSession;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;
import com.gatrix.sistemaGatrix.util.validation.FormValidator;
import javafx.scene.control.ComboBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.util.Optional;
import static com.gatrix.sistemaGatrix.controller.BusquedaClienteFormTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BusquedaClienteValidacionTest {
    @BeforeAll static void iniciar() throws Exception { iniciarFx(); }

    static void afirmarEstado(Fixture f, boolean valido) {
        var estilos = f.campo("cliente").getStyleClass();
        assertEquals(valido, estilos.contains(FormValidator.VALID_CLASS), "field-valid");
        assertEquals(!valido, estilos.contains(FormValidator.ERROR_CLASS), "field-error");
        assertFalse(estilos.contains(FormValidator.WARNING_CLASS));
        f.campo("cliente").applyCss();
        assertEquals(javafx.scene.paint.Color.web(valido ? "#20a464" : "#d83e45"),
                f.campo("cliente").getBorder().getStrokes().getFirst().getTopStroke());
    }

    @Test void encontradoRevalidaNombreSinCambiarFocoNiBorrarOtrosErrores() throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> {
                f.documento("12345678");
                sesion(f).validateFields(f.campo("cliente"), f.campo("placa"));
                afirmarEstado(f, false);
                when(f.servicio.buscarCliente(any(), anyString())).thenReturn(Optional.of(existente()));
                f.campo("documento").requestFocus(); return null;
            });
            f.consultar(() -> f.buscar.fire());
            fx(() -> {
                assertEquals("Cliente existente", f.campo("cliente").getText());
                assertFalse(f.campo("cliente").isFocused());
                afirmarEstado(f, true);
                assertTrue(f.campo("placa").getStyleClass().contains(FormValidator.ERROR_CLASS));
                return null;
            });
        }
    }

    @ParameterizedTest
    @CsvSource({"Nombre manual,true", "'   ',false", "'',false"})
    void inexistenteRevalidaNombreConservado(String nombre, boolean valido) throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> { f.documento("12345678"); f.campo("documento").requestFocus(); return null; });
            fx(() -> {
                sesion(f).validateFields(f.campo("cliente"));
                f.campo("cliente").setText(nombre);
                afirmarEstado(f, false);
                assertTrue(f.campo("documento").isFocused()); return null;
            });
            f.consultar(() -> f.buscar.fire());
            fx(() -> {
                assertEquals(nombre, f.campo("cliente").getText()); afirmarEstado(f, valido);
                verify(f.alertas).informacion(eq(f.stage), eq("Cliente no encontrado"), anyString()); return null;
            });
        }
    }

    @ParameterizedTest
    @CsvSource({"'',false", "'   ',false", "123,false", "'',true", "'   ',true", "123,true"})
    @SuppressWarnings("unchecked")
    void botonYCtrlBPriorizanVacioSobreFormatoSinConsultar(String numero, boolean teclado) throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> {
                // CE admite espacios en la máscara: la búsqueda debe reconocerlos como ausencia.
                ((ComboBox<TipoDocumento>) f.ns.get("tipoDocumento"))
                        .setValue(numero.isBlank() ? TipoDocumento.CE : TipoDocumento.DNI);
                f.campo("documento").setText(numero); f.campo("documento").requestFocus(); return null;
            });
            fx(() -> {
                if (teclado) { assertTrue(f.campo("documento").isFocused()); ctrlB(f.campo("documento"), true); }
                else f.buscar.fire();
                String esperado = numero.isBlank() ? "Por favor, ingrese un número de documento de identidad."
                        : "El documento no corresponde al tipo seleccionado.";
                verify(f.alertas, times(1)).advertencia(eq(f.stage), eq("Revisa el documento"), eq(esperado));
                verifyNoMoreInteractions(f.alertas); verifyNoInteractions(f.servicio);
                assertTrue(f.campo("documento").getStyleClass().contains(FormValidator.ERROR_CLASS)); return null;
            });
        }
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
    void cambiarDocumentoRevalidaNombreVaciadoYConservaManualValido(boolean manual) throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> { f.documento("12345678");
                when(f.servicio.buscarCliente(any(), anyString())).thenReturn(Optional.of(existente())); return null; });
            f.consultar(() -> f.buscar.fire());
            fx(() -> {
                if (manual) f.campo("cliente").setText("Nombre manual conservado");
                sesion(f).validateFields(f.campo("cliente")); afirmarEstado(f, true);
                f.campo("documento").setText("87654321");
                assertEquals(manual ? "Nombre manual conservado" : "", f.campo("cliente").getText());
                afirmarEstado(f, manual);
                assertTrue(f.campo("cliente").isEditable()); return null;
            });
        }
    }

    @Test void reaperturasRevalidanSinAcumularRegistrosNiListenersTrasCerrar() throws Exception {
        for (int i = 0; i < 3; i++) {
            var f = fx(Fixture::new);
            try (f) {
                fx(() -> {
                    f.documento("12345678");
                    for (int j = 0; j < 3; j++) f.controller.setDialogStage(f.stage);
                    when(f.servicio.buscarCliente(any(), anyString())).thenReturn(Optional.of(existente()));
                    f.campo("documento").requestFocus(); return null;
                });
                f.consultar(() -> ctrlB(f.campo("documento"), true));
                fx(() -> {
                    afirmarEstado(f, true);
                    assertEquals(1, java.util.Collections.frequency(f.campo("cliente").getStyleClass(), FormValidator.VALID_CLASS));
                    verify(f.context.getBean(FormValidationSessionFactory.class), times(1)).create();
                    verify(f.servicio, times(1)).buscarCliente(any(), anyString()); return null;
                });
            }
            fx(() -> {
                // Si quedara el listener documental de la sesión cerrada, intentaría revalidarla.
                f.campo("documento").setText("87654321");
                assertFalse(f.campo("cliente").getStyleClass().contains(FormValidator.VALID_CLASS));
                assertFalse(f.campo("cliente").getStyleClass().contains(FormValidator.ERROR_CLASS)); return null;
            });
        }
    }

    static FormValidationSession sesion(Fixture f) throws Exception {
        var campo = f.controller.getClass().getDeclaredField("validation");
        campo.setAccessible(true); return (FormValidationSession) campo.get(f.controller);
    }
}
