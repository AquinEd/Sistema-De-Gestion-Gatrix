package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.finanzas.reportes.*;
import com.gatrix.sistemaGatrix.finanzas.export.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.io.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class Exportaciones81ServiceTest {
    @TempDir Path dir;
    final SesionManager sesion=new SesionManager();
    final Usuario actor=Usuario.builder().idUsuario(1).build();
    final AccesoService acceso=mock(AccesoService.class);
    final ReporteIngresosService consulta=mock(ReporteIngresosService.class);
    final ReporteIngresosPdfExporter pdf=mock(ReporteIngresosPdfExporter.class);
    final ReporteIngresosXlsxExporter xlsx=mock(ReporteIngresosXlsxExporter.class);
    final ReporteExportacionService reportes=new ReporteExportacionService(consulta,pdf,xlsx,acceso,sesion);
    final EmpleadoRepository empleados=mock(EmpleadoRepository.class);
    final UsuarioRepository usuarios=mock(UsuarioRepository.class);
    final OrdenAtencionRepository ordenes=mock(OrdenAtencionRepository.class);
    final EmpleadoGestionService gestion=new EmpleadoGestionService(empleados,usuarios,ordenes,
            mock(org.springframework.security.crypto.password.PasswordEncoder.class),sesion,acceso);
    final PeriodoReporte periodo=PeriodoReporte.diario(LocalDate.of(2026,1,1));
    Exportaciones81ServiceTest(){sesion.setUsuarioActual(actor);when(consulta.consultar(any())).thenReturn(new ReporteIngresos(LocalDateTime.now(),periodo,List.of()));}

    @Test void cancelaSinConsultarNiCrearArchivo() throws Exception {
        reportes.exportar(periodo,ReporteExportacionService.Formato.PDF,null,false,actor,()->true);
        gestion.exportarXlsx(List.of(),null,false,actor,()->true);
        verifyNoInteractions(acceso,consulta,pdf,xlsx,empleados,usuarios,ordenes);
    }
    @Test void permisosAntesDeConsultaOArchivo() {
        doThrow(new AccesoDenegadoException("denegado")).when(acceso).verificarAcceso(any());
        assertThrows(AccesoDenegadoException.class,()->reportes.exportar(periodo,ReporteExportacionService.Formato.PDF,dir.resolve("a.pdf"),false,actor,()->true));
        doThrow(new AccesoDenegadoException("denegado")).when(acceso).verificarAdministrador();
        assertThrows(AccesoDenegadoException.class,()->gestion.exportarXlsx(List.of(),dir.resolve("a.xlsx"),false,actor,()->true));
        verifyNoInteractions(consulta,pdf,xlsx,empleados,usuarios,ordenes);
    }
    @Test void sesionDistintaYRevocacionDuranteGeneracionNoPublican() throws Exception {
        var destino=dir.resolve("a.pdf");Files.writeString(destino,"previo");
        sesion.cerrarSesion();
        assertThrows(AccesoDenegadoException.class,()->reportes.exportar(periodo,ReporteExportacionService.Formato.PDF,destino,true,actor,()->true));
        sesion.setUsuarioActual(actor);
        doAnswer(inv->{Files.writeString(inv.getArgument(0),"nuevo");sesion.cerrarSesion();return null;}).when(pdf).escribir(any(),any());
        assertThrows(AccesoDenegadoException.class,()->reportes.exportar(periodo,ReporteExportacionService.Formato.PDF,destino,true,actor,()->true));
        assertEquals("previo",Files.readString(destino));
        sesion.setUsuarioActual(actor);
        assertThrows(AccesoDenegadoException.class,()->gestion.exportarXlsx(List.of(),dir.resolve("sesion.xlsx"),false,actor,()->{
            sesion.cerrarSesion(); return true;
        }));
        assertFalse(Files.exists(dir.resolve("sesion.xlsx")));
        sesion.setUsuarioActual(actor);
        doNothing().doThrow(new SesionInvalidaException("revocada")).when(acceso).verificarAdministrador();
        assertThrows(SesionInvalidaException.class,()->gestion.exportarXlsx(List.of(),dir.resolve("a.xlsx"),false,actor,()->true));
        assertFalse(Files.exists(dir.resolve("a.xlsx")));
    }
    @Test void falloDeDocumentoONavegacionNoPublicanNiModificanNegocio() throws Exception {
        doThrow(new IOException("sintético")).when(pdf).escribir(any(),any());
        assertThrows(IOException.class,()->reportes.exportar(periodo,ReporteExportacionService.Formato.PDF,dir.resolve("a.pdf"),false,actor,()->true));
        assertThrows(java.util.concurrent.CancellationException.class,()->gestion.exportarXlsx(List.of(),dir.resolve("a.xlsx"),false,actor,()->false));
        verifyNoInteractions(empleados,usuarios,ordenes);
        try(var files=Files.list(dir)){assertEquals(0,files.count());}
    }
    @Test void empleadosUsaExactamenteListaRecibidaSinConsultasDeFilasOcultas() throws Exception {
        var e=new EmpleadoGestionService.EmpleadoVista(2,"00000002","José","Muñoz",Cargo.OPERARIO,true,null,false,null);
        var destino=dir.resolve("a.xlsx");
        gestion.exportarXlsx(List.of(e),destino,false,actor,()->true);
        try(var w=new org.apache.poi.xssf.usermodel.XSSFWorkbook(Files.newInputStream(destino))) {
            assertEquals(1,w.getSheetAt(0).getLastRowNum());
            assertEquals("EMP-0002",w.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
        }
        verify(acceso,times(2)).verificarAdministrador();verifyNoInteractions(empleados,usuarios,ordenes);
    }
}
