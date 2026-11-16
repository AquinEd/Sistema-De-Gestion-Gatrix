package com.gatrix.sistemaGatrix.empleados.export;

import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class EmpleadosCsvTest {
    @Test void estructuraExactaUnicodeEscapeSinFilasAdicionalesNiAtributosSensibles() {
        var empleado = new EmpleadoVista(7,"00123456","=1+1\";\"+1+2","Ñúñez\r\nPérez",
                Cargo.ADMINISTRADOR,true,"-usuario",true,java.time.LocalDateTime.of(2026,1,1,0,0));
        String csv = EmpleadosCsv.serializar(List.of(empleado));
        var bytes = csv.getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(new byte[]{(byte)0xef,(byte)0xbb,(byte)0xbf}, java.util.Arrays.copyOf(bytes,3));
        assertTrue(csv.startsWith("\ufeffCódigo;DNI;Nombres;Apellidos;Cargo;Estado;Usuario;Estado cuenta\r\n"));
        assertEquals(2, csv.split("\r\n", -1).length);
        var filas = CsvLectura.leer(csv);
        assertEquals(List.of("Código","DNI","Nombres","Apellidos","Cargo","Estado","Usuario","Estado cuenta"), filas.getFirst());
        assertEquals(List.of("EMP-0007","00123456","'=1+1\";\"+1+2","Ñúñez\\r\\nPérez",
                "Administración","Activo","'-usuario","Habilitada"), filas.get(1));
        assertEquals("=1+1\";\"+1+2", empleado.nombres(), "La vista original permanece intacta");
        assertEquals("Ñúñez\r\nPérez", empleado.apellidos());
        assertFalse(csv.contains("2026"), "No exporta ni siquiera ultimoAcceso, ni atributos adicionales");
    }

    @Test void traduccionesNullVacioYOrdenDeEntrada() {
        var sinCuenta = new EmpleadoVista(3,"00000003","José","Prueba",Cargo.OPERARIO,false,null,false,null);
        var deshabilitada = new EmpleadoVista(2,"00000002","María","Prueba",Cargo.RECEPCIONISTA,true,"",false,null);
        var filas = CsvLectura.leer(EmpleadosCsv.serializar(List.of(sinCuenta,deshabilitada)));
        assertEquals(List.of("EMP-0003","00000003","José","Prueba","Operaciones","Inactivo","","Sin cuenta"), filas.get(1));
        assertEquals(List.of("EMP-0002","00000002","María","Prueba","Recepción","Activo","","Deshabilitada"), filas.get(2));
    }

    @Test void sinResultadosSoloCabecera() {
        assertEquals(1, CsvLectura.leer(EmpleadosCsv.serializar(List.of())).size());
        assertFalse(EmpleadosCsv.serializar(List.of()).contains("\r\n"));
    }

    @Test void separadoresYComillasInterioresNoCreanCeldas() {
        var e = new EmpleadoVista(1,"00123456","Ana;\"=1+1","@SUM(1;2)",Cargo.OPERARIO,true,null,false,null);
        var filas = CsvLectura.leer(EmpleadosCsv.serializar(List.of(e)));
        assertEquals("Ana;\"=1+1", filas.get(1).get(2));
        assertEquals("'@SUM(1;2)", filas.get(1).get(3));
    }
}
