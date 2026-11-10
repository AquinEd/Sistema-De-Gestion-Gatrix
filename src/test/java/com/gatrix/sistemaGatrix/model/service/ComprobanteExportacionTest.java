package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.TipoComprobante;
import com.gatrix.sistemaGatrix.finanzas.export.ComprobanteWordExporter;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.SimpleTransactionStatus;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.TransactionSystemException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Verifica el interceptor Spring con un transaction manager simulado, no PostgreSQL. */
class ComprobanteExportacionTest {
    @TempDir Path carpeta;

    /** Caracterización: un rollback de PostgreSQL no deshace el archivo ya publicado. */
    @Test void falloDeCommitPuedeDejarArchivoPublicado() throws Exception {
        var comprobantes = mock(ComprobanteService.class);
        var exporter = mock(ComprobanteWordExporter.class);
        var manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        doThrow(new TransactionSystemException("Commit fallido simulado")).when(manager).commit(any());
        Path destino = carpeta.resolve("comprobante.docx");
        doAnswer(inv -> { Files.writeString(destino, "archivo publicado simulado"); return null; })
                .when(exporter).guardar(eq(destino), any());
        var proxy = new ProxyFactory(new ComprobanteExportacionService(comprobantes, exporter));
        proxy.addAdvice(new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
        var service = (ComprobanteExportacionService) proxy.getProxy();
        assertThrows(TransactionSystemException.class, () -> service.exportar(1, TipoComprobante.BOLETA, destino));
        assertTrue(Files.exists(destino));
    }

    @Test void errorDePersistenciaNoInvocaEscritura() throws Exception {
        var comprobantes = mock(ComprobanteService.class);
        var exporter = mock(ComprobanteWordExporter.class);
        when(comprobantes.emitirOConsultar(anyInt(), any()))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("Fallo simulado"));
        var service = new ComprobanteExportacionService(comprobantes, exporter);
        assertThrows(org.springframework.dao.DataAccessException.class,
                () -> service.exportar(1, TipoComprobante.BOLETA, carpeta.resolve("no-creado.docx")));
        verifyNoInteractions(exporter);
    }

    @Test void errorDeEscrituraRevierteLaTransaccionDeEmision() throws Exception {
        var comprobantes = mock(ComprobanteService.class);
        var exporter = mock(ComprobanteWordExporter.class);
        var manager = mock(PlatformTransactionManager.class);
        var status = new SimpleTransactionStatus();
        when(manager.getTransaction(any())).thenReturn(status);
        var target = new ComprobanteExportacionService(comprobantes, exporter);
        var proxy = new ProxyFactory(target);
        proxy.addAdvice(new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
        var service = (ComprobanteExportacionService) proxy.getProxy();
        Path destino = Path.of("comprobante.docx");
        doThrow(new IOException("Disco no disponible")).when(exporter).guardar(eq(destino), any());
        assertThrows(IOException.class, () -> service.exportar(1, TipoComprobante.BOLETA, destino));
        verify(manager).rollback(status);
        verify(manager, never()).commit(any());
    }
}
