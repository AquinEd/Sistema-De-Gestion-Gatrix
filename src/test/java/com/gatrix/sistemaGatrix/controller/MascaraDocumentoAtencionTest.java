package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.TipoDocumento;
import javafx.scene.control.ComboBox;
import javafx.scene.input.Clipboard;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.Optional;
import static com.gatrix.sistemaGatrix.controller.BusquedaClienteFormTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MascaraDocumentoAtencionTest {
    @BeforeAll static void iniciar() throws Exception { iniciarFx(); }

    @ParameterizedTest @EnumSource(value = TipoDocumento.class, names = {"DNI", "RUC"})
    void rechazaLetrasSinDuplicarYPermiteSeguirEditando(TipoDocumento tipo) throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> {
                ((ComboBox<TipoDocumento>) f.ns.get("tipoDocumento")).setValue(tipo);
                var campo = f.campo("documento");
                campo.replaceSelection("1");
                campo.replaceSelection("a");
                assertEquals("1", campo.getText());
                campo.replaceSelection("234");
                for (int posicion : new int[]{0, 2, 4}) {
                    campo.positionCaret(posicion);
                    campo.replaceSelection("x");
                    assertEquals("1234", campo.getText());
                    assertEquals(posicion, campo.getCaretPosition());
                }
                campo.selectRange(1, 3);
                campo.replaceSelection("x");
                assertEquals("23", campo.getSelectedText());
                campo.replaceSelection("a56z");
                assertEquals("1564", campo.getText());
                assertEquals(3, campo.getCaretPosition());
                campo.deletePreviousChar();
                campo.deleteNextChar();
                assertEquals("15", campo.getText());
                campo.selectAll();
                String maximo = "2".repeat(tipo == TipoDocumento.DNI ? 8 : 11);
                campo.replaceSelection(maximo);
                campo.replaceSelection("9");
                assertEquals(maximo, campo.getText());
                campo.deletePreviousChar();
                assertEquals(maximo.length() - 1, campo.getLength());
                return null;
            });
        }
    }

    @Test void pegarUsaElRangoSeleccionadoYRespetaElLimite() throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> {
                f.documento("1234");
                var campo = f.campo("documento");
                var contenido = mock(Clipboard.class);
                when(contenido.hasString()).thenReturn(true);
                when(contenido.getString()).thenReturn("56", "x7y8", "abc", "123456789");
                try (var sistema = mockStatic(Clipboard.class)) {
                    sistema.when(Clipboard::getSystemClipboard).thenReturn(contenido);
                    campo.selectRange(1, 3);
                    campo.paste();
                    assertEquals("1564", campo.getText());
                    campo.paste();
                    assertEquals("156784", campo.getText());
                    assertEquals(5, campo.getCaretPosition());
                    campo.selectRange(1, 5);
                    campo.paste();
                    assertEquals("5678", campo.getSelectedText());
                    campo.paste();
                    assertEquals("156784", campo.getText());
                }
                return null;
            });
        }
    }

    @Test void busquedaCambioDeTipoYReaperturaMantienenEdicion() throws Exception {
        for (int apertura = 0; apertura < 2; apertura++) {
            try (var f = fx(Fixture::new)) {
                fx(() -> {
                    f.documento("12345678");
                    when(f.servicio.buscarCliente(any(), anyString())).thenReturn(Optional.of(existente()));
                    f.campo("documento").requestFocus();
                    return null;
                });
                f.consultar(() -> ctrlB(f.campo("documento"), true));
                fx(() -> {
                    var campo = f.campo("documento");
                    campo.end();
                    campo.replaceSelection("x");
                    assertEquals("12345678", campo.getText());
                    assertFalse(f.campo("cliente").isEditable());
                    var tipos = (ComboBox<TipoDocumento>) f.ns.get("tipoDocumento");
                    tipos.setValue(TipoDocumento.RUC);
                    campo.replaceSelection("12a34");
                    assertEquals("1234", campo.getText());
                    tipos.setValue(TipoDocumento.CE);
                    campo.replaceSelection("Ab-123");
                    assertEquals("Ab-123", campo.getText());
                    campo.appendText("0".repeat(10));
                    assertEquals("Ab-123", campo.getText());
                    return null;
                });
            }
        }
    }
}
