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
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Verifica el interceptor Spring con un transaction manager simulado, no PostgreSQL. */
class ComprobanteExportacionTest {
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
