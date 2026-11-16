package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.finanzas.export.ComprobanteWordExporter;
import com.gatrix.sistemaGatrix.model.entity.Comprobante;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.*;

import java.io.IOException;
import java.nio.file.*;
import java.util.Optional;

import static com.gatrix.sistemaGatrix.model.entity.TipoComprobante.BOLETA;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ComprobanteExportacionTest extends DatosDePruebaComprobante {
    @TempDir Path carpeta;
    final Gestor manager = new Gestor();
    final ComprobanteWordExporter word = mock(ComprobanteWordExporter.class);
    final ComprobanteExportacionService exportacion = proxy(new ComprobanteExportacionService(proxy(service), word));

    @SuppressWarnings("unchecked")
    private <T> T proxy(T target) {
        var factory = new ProxyFactory(target);
        factory.addAdvice(new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
        return (T) factory.getProxy();
    }

    @Test void falloDeCommitNoPublicaArchivo() throws Exception {
        Path destino = carpeta.resolve("comprobante.docx");
        Files.writeString(destino, "original");
        manager.fallar = true;
        assertThrows(TransactionSystemException.class, () -> exportacion.exportar(1, BOLETA, destino));
        verifyNoInteractions(word);
        verify(comprobantes).saveAndFlush(any());
        assertEquals(1, manager.intentos);
        assertEquals("original", Files.readString(destino));
    }

    @Test void falloEnFlushNoPublica() {
        doThrow(new DataIntegrityViolationException("simulado")).when(comprobantes).saveAndFlush(any());
        assertThrows(DataIntegrityViolationException.class,
                () -> exportacion.exportar(1, BOLETA, carpeta.resolve("fallo.docx")));
        verifyNoInteractions(word);
        assertEquals(0, manager.intentos);
        assertEquals(1, manager.rollbacks);
    }

    @Test void validacionNoEmiteNiPublica() {
        assertThrows(IllegalArgumentException.class,
                () -> exportacion.exportar(1, null, carpeta.resolve("invalido.docx")));
        verify(comprobantes, never()).saveAndFlush(any());
        verifyNoInteractions(word);
    }

    @Test void rechazaTransaccionExteriorAntesDeEmitir() {
        new TransactionTemplate(manager).executeWithoutResult(status -> {
            assertThrows(IllegalTransactionStateException.class,
                    () -> exportacion.exportar(1, BOLETA, carpeta.resolve("exterior.docx")));
            verifyNoInteractions(comprobantes, word);
        });
    }

    @Test void archivoFallidoTrasCommitPermiteReexportarLaMismaEmision() throws Exception {
        Path destino = carpeta.resolve("comprobante.docx");
        var registrado = org.mockito.ArgumentCaptor.forClass(Comprobante.class);
        doAnswer(inv -> {
            assertEquals(1, manager.confirmados);
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            throw new IOException("disco");
        }).doCallRealMethod().when(word).guardar(eq(destino), any());
        assertThrows(IOException.class, () -> exportacion.exportar(1, BOLETA, destino));
        assertFalse(Files.exists(destino));
        assertEquals(0, manager.rollbacks);
        verify(comprobantes).saveAndFlush(registrado.capture());
        Comprobante fila = registrado.getValue();
        when(comprobantes.findByPago_IdPago(1)).thenReturn(Optional.of(fila));
        var resultado = exportacion.exportar(1, BOLETA, destino);
        assertEquals(BOLETA, resultado.tipo());
        assertEquals("BI01-00000001", resultado.serieNumero());
        assertEquals(fila.getFechaEmision(), resultado.fecha());
        assertEquals(2, manager.confirmados);
        assertTrue(Files.size(destino) > 0);
        verify(comprobantes, times(1)).saveAndFlush(any());
        verify(pagos, never()).save(any());
    }

    /** Spring gestiona propagación y limpieza; solo se simula el recurso transaccional. */
    static class Gestor extends AbstractPlatformTransactionManager {
        boolean activa, fallar;
        int intentos, confirmados, rollbacks;
        protected Object doGetTransaction() { return this; }
        protected boolean isExistingTransaction(Object tx) { return activa; }
        protected void doBegin(Object tx, TransactionDefinition definition) { activa = true; }
        protected void doCommit(DefaultTransactionStatus status) {
            intentos++;
            if (fallar) throw new TransactionSystemException("respuesta perdida");
            confirmados++;
        }
        protected void doRollback(DefaultTransactionStatus status) { rollbacks++; }
        protected void doCleanupAfterCompletion(Object tx) { activa = false; }
    }
}