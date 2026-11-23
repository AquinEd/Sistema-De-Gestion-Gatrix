package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.finanzas.reportes.*;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.Clock;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReportesPermisos81Test {
    @TempDir Path dir;
    @ParameterizedTest @EnumSource(Cargo.class)
    void matrizVigenteEnServiciosParaCadaCargo(Cargo cargo)throws Exception {
        var sesion=new SesionManager();
        var actor=Usuario.builder().idUsuario(1).activo(true).empleado(Empleado.builder()
                .idEmpleado(1).activo(true).cargo(cargo).build()).build();
        sesion.setUsuarioActual(actor);
        var usuarios=mock(UsuarioRepository.class);
        when(usuarios.findActualConEmpleado(1)).thenReturn(Optional.of(actor));
        var acceso=new AccesoService(sesion,usuarios);
        var pagos=mock(PagoRepository.class);when(pagos.consultarIngresos(any(),any(),any())).thenReturn(List.of());
        var reportes=new ReporteIngresosService(pagos,acceso,Clock.systemUTC());
        var periodo=PeriodoReporte.diario(java.time.LocalDate.of(2026,1,1));
        if(cargo==Cargo.OPERARIO) {
            assertThrows(AccesoDenegadoException.class,()->reportes.consultar(periodo));verifyNoInteractions(pagos);
        }else assertEquals(0,reportes.consultar(periodo).cantidad());
        var empleados=mock(EmpleadoRepository.class);var ordenes=mock(OrdenAtencionRepository.class);
        var gestion=new EmpleadoGestionService(empleados,usuarios,ordenes,
                mock(org.springframework.security.crypto.password.PasswordEncoder.class),sesion,acceso);
        var destino=dir.resolve("empleados.xlsx");
        if(cargo==Cargo.ADMINISTRADOR) {
            gestion.exportarXlsx(List.of(),destino,false,actor,()->true);assertTrue(Files.exists(destino));
        }else {
            assertThrows(AccesoDenegadoException.class,()->gestion.exportarXlsx(List.of(),destino,false,actor,()->true));
            assertFalse(Files.exists(destino));
        }
        verifyNoInteractions(empleados,ordenes);
    }
}
