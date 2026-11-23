package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.finanzas.reportes.*;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Exclusivamente el clúster creado por Invoke-ReportesPostgres.ps1; nunca configuración dev. */
@EnabledIfEnvironmentVariable(named="GATRIX_REPORTES81_IT",matches="efimero")
@SpringBootTest(properties={
        "spring.profiles.active=reportes-81","spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=validate","spring.jpa.open-in-view=false",
        "spring.jpa.show-sql=false","logging.level.org.hibernate.orm.jdbc.error=OFF"
})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ReportesIngresosPostgresIT {
    static final String URL="jdbc:postgresql://127.0.0.1:55581/gatrix_reportes_81";
    @DynamicPropertySource static void entorno(DynamicPropertyRegistry p)throws Exception {
        var esperado=Path.of(Objects.requireNonNull(System.getenv("GATRIX_REPORTES81_DATA"))).toRealPath();
        var target=Path.of("target").toRealPath();
        assertTrue(esperado.startsWith(target));
        assertTrue(esperado.getParent().getFileName().toString().startsWith("reportes81-pg-"));
        assertEquals("data",esperado.getFileName().toString());
        try(var c=DriverManager.getConnection(URL,"reportes_81","");var s=c.createStatement();
            var r=s.executeQuery("select host(inet_server_addr()),inet_server_port(),current_database(),current_user,current_setting('data_directory'),shobj_description(oid,'pg_database') from pg_database where datname=current_database()")) {
            assertTrue(r.next());assertEquals("127.0.0.1",r.getString(1));assertEquals(55581,r.getInt(2));
            assertEquals("gatrix_reportes_81",r.getString(3));assertEquals("reportes_81",r.getString(4));
            assertEquals(esperado,Path.of(r.getString(5)).toRealPath());
            assertEquals("Gatrix 8.1 efimero "+System.getenv("GATRIX_REPORTES81_RUN"),r.getString(6));
        }
        p.add("spring.datasource.url",()->URL);p.add("spring.datasource.username",()->"reportes_81");p.add("spring.datasource.password",()->"");
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired ReporteIngresosService reportes;
    @Autowired SesionManager sesion;
    @Autowired UsuarioRepository usuarios;
    @Autowired jakarta.persistence.EntityManagerFactory emf;
    @Autowired ReporteExportacionService exportacion;
    @org.junit.jupiter.api.io.TempDir Path archivos;
    @BeforeAll void preparar() {
        jdbc.update("insert into empleado(dni,nombres,apellidos,cargo,activo) values ('88000002','Operario','QA','OPERARIO',true)");
        jdbc.update("insert into cliente(nombre_razon,tipo_documento,nro_documento,telefono) values ('Cliente QA','DNI','88000001','999888777')");
        jdbc.update("insert into vehiculo(id_cliente,placa,marca) values (1,'QAT-081','Prueba')");
        pago("2026-12-30 23:59:59.999999","1.00","CONFIRMADO",1);
        pago("2026-12-31 00:00:00","0.10","CONFIRMADO",1);
        pago("2026-12-31 23:59:59.999999","0.20","CONFIRMADO",2);
        pago("2026-12-31 12:00:00","0.20","CONFIRMADO",1);
        pago("2027-01-01 00:00:00","2.00","CONFIRMADO",1);
        pago("2026-12-31 12:00:00","10.00","PENDIENTE",1);
        pago("2026-12-31 12:00:00","10.00","ANULADO",1);
    }
    int pago(String fecha,String monto,String estado,int metodo) {
        var id=jdbc.queryForObject("insert into orden_atencion(id_cliente,id_vehiculo,id_recepcionista,id_operario,fecha_hora_ingreso,estado,total) values(1,1,1,2,current_timestamp,'EN_PROCESO',0) returning id_orden",Integer.class);
        var mitad=new BigDecimal(monto).divide(BigDecimal.valueOf(2));
        jdbc.update("insert into detalle_orden(id_orden,id_servicio,cantidad,precio_aplicado) values(?,1,1,?),(?,2,1,?)",id,mitad,id,mitad);
        jdbc.update("update orden_atencion set fecha_hora_ingreso=timestamp '2020-01-01' where id_orden=?",id);
        return jdbc.queryForObject("insert into pago(id_orden,id_metodo,fecha_hora,monto,estado_pago) values(?,?,?::timestamp,?,?) returning id_pago",
                Integer.class,id,metodo,fecha,new BigDecimal(monto),estado);
    }
    @BeforeEach void entrar(){sesion.setUsuarioActual(usuarios.findActualConEmpleado(1).orElseThrow());}
    @AfterEach void salir(){sesion.cerrarSesion();}
    @Test void consultaJpaRealPorPagoSinMultiplicarDosServiciosNiImportesIguales() {
        assertEquals("validate",emf.getProperties().get("hibernate.hbm2ddl.auto"));
        var r=reportes.consultar(PeriodoReporte.diario(LocalDate.of(2026,12,31)));
        assertEquals(3,r.cantidad());assertEquals(0,new BigDecimal("0.50").compareTo(r.total()));
        assertEquals(2,r.metodos().size());
        assertEquals(3,r.pagos().stream().map(IngresoReporte::idPago).distinct().count());
        assertEquals(List.of(LocalTime.MIDNIGHT,LocalTime.NOON,LocalTime.of(23,59,59,999999000)),
                r.pagos().stream().map(p->p.fecha().toLocalTime()).toList());
    }
    @Test void semanaMesAnioYVacioEnPostgres() {
        assertEquals(5,reportes.consultar(PeriodoReporte.semanal(LocalDate.of(2027,1,3))).cantidad());
        assertEquals(4,reportes.consultar(PeriodoReporte.mensual(LocalDate.of(2026,12,31))).cantidad());
        assertEquals(1,reportes.consultar(PeriodoReporte.diario(LocalDate.of(2027,1,1))).cantidad());
        assertEquals(0,reportes.consultar(PeriodoReporte.diario(LocalDate.of(2026,1,1))).cantidad());
    }
    @Test void sesionAusenteYRevocacionRealNoConsultanIngresos() {
        sesion.cerrarSesion();
        assertThrows(SesionInvalidaException.class,()->reportes.consultar(PeriodoReporte.diario(LocalDate.now())));
        entrar();
        jdbc.update("update usuario set activo=false where id_usuario=1");
        try {assertThrows(SesionInvalidaException.class,()->reportes.consultar(PeriodoReporte.diario(LocalDate.now())));}
        finally {jdbc.update("update usuario set activo=true where id_usuario=1");}
    }
    @Test void exportacionFallidaConservaPagosYComprobantes() {
        var antes=jdbc.queryForList("select to_jsonb(p)::text from pago p order by id_pago",String.class);
        var comprobantes=jdbc.queryForObject("select count(*) from comprobante",Integer.class);
        assertThrows(java.io.IOException.class,()->exportacion.exportar(PeriodoReporte.diario(LocalDate.of(2026,12,31)),
                ReporteExportacionService.Formato.PDF,archivos.resolve("inexistente/reporte.pdf"),false,sesion.getUsuarioActual(),()->true));
        assertEquals(antes,jdbc.queryForList("select to_jsonb(p)::text from pago p order by id_pago",String.class));
        assertEquals(comprobantes,jdbc.queryForObject("select count(*) from comprobante",Integer.class));
    }

    @Test void treintaPagosDeCincoMetodosLleganOrdenadosAUnaHojaYATodasLasPaginas() throws Exception {
        var ids = new java.util.ArrayList<Integer>();
        for (int i = 1; i <= 30; i++) {
            var dia = i <= 15 ? LocalDate.of(2026, 10, 1).plusDays(i - 1)
                    : LocalDate.of(2026, 11, 5).plusDays(i - 16);
            int id = pago(dia + " 12:00:00", new BigDecimal("0.10").multiply(BigDecimal.valueOf(i)).toPlainString(),
                    "CONFIRMADO", (i - 1) % 5 + 1);
            jdbc.update("update pago set nro_operacion=? where id_pago=?", "PAGO-QA-%06d".formatted(i), id);
            ids.add(id);
        }
        var periodo = PeriodoReporte.rango(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 22));
        var dto = reportes.consultar(periodo);
        assertEquals(ids, dto.pagos().stream().map(IngresoReporte::idPago).toList());
        assertEquals(30, dto.cantidad());
        assertEquals(0, new BigDecimal("46.50").compareTo(dto.total()));
        assertEquals(0, dto.total().compareTo(dto.metodos().stream().map(ReporteIngresos.Metodo::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add)));
        // Caracteriza el filtro sin deducir las fechas de los ID 1-15 de la base habitual.
        assertEquals(15, reportes.consultar(PeriodoReporte.rango(LocalDate.of(2026, 10, 28),
                LocalDate.of(2026, 11, 22))).cantidad());
        var antes = jdbc.queryForList("select to_jsonb(p)::text from pago p order by id_pago", String.class);
        Path carpeta = Path.of("target/8-1d/postgres");
        Files.createDirectories(carpeta);
        var pdf = carpeta.resolve("ingresos-30.pdf");
        var xlsx = carpeta.resolve("ingresos-30.xlsx");
        exportacion.exportar(periodo, ReporteExportacionService.Formato.PDF, pdf, true, sesion.getUsuarioActual(), () -> true);
        exportacion.exportar(periodo, ReporteExportacionService.Formato.XLSX, xlsx, true, sesion.getUsuarioActual(), () -> true);
        try (var documento = org.apache.pdfbox.Loader.loadPDF(pdf.toFile())) {
            var texto = new org.apache.pdfbox.text.PDFTextStripper().getText(documento);
            var encontrados = new java.util.ArrayList<String>();
            var matcher = java.util.regex.Pattern.compile("PAGO-QA-\\d{6}").matcher(texto);
            while (matcher.find()) encontrados.add(matcher.group());
            assertEquals(dto.pagos().stream().map(IngresoReporte::operacion).toList(), encontrados);
            assertEquals(30, new HashSet<>(encontrados).size());
        }
        try (var libro = new org.apache.poi.xssf.usermodel.XSSFWorkbook(Files.newInputStream(xlsx))) {
            assertEquals(1, libro.getNumberOfSheets());
            assertNull(libro.getSheetAt(0).getPaneInformation());
            var hoja = libro.getSheetAt(0);
            int encabezado = -1;
            for (var fila : hoja) {
                var primera = fila.getCell(0);
                if (primera != null && primera.getCellType() == org.apache.poi.ss.usermodel.CellType.STRING
                        && "Pago".equals(primera.getStringCellValue())) encabezado = fila.getRowNum();
            }
            assertTrue(encabezado >= 0);
            for (int i = 0; i < 30; i++)
                assertEquals(ids.get(i).doubleValue(), hoja.getRow(encabezado + 1 + i).getCell(0).getNumericCellValue());
            assertEquals(46.50, hoja.getRow(5).getCell(1).getNumericCellValue());
        }
        assertEquals(antes, jdbc.queryForList("select to_jsonb(p)::text from pago p order by id_pago", String.class));
    }
}
