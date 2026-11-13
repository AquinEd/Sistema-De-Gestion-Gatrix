package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

import java.math.BigDecimal;
import com.gatrix.sistemaGatrix.controller.modulos.AtencionController;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableView;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.time.ZoneOffset;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AutorizacionServiciosTest {
    private final SesionManager sesion = new SesionManager();
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
    private final OrdenAtencionRepository ordenes = repositorio(OrdenAtencionRepository.class);
    private final DetalleOrdenRepository detalles = repositorio(DetalleOrdenRepository.class);
    private final ServicioRepository servicios = repositorio(ServicioRepository.class);
    private final EmpleadoRepository empleados = repositorio(EmpleadoRepository.class);
    private final ClienteRepository clientes = repositorio(ClienteRepository.class);
    private final VehiculoRepository vehiculos = repositorio(VehiculoRepository.class);
    private final ProductoRepository productos = repositorio(ProductoRepository.class);
    private final MovimientoInventarioRepository movimientos = repositorio(MovimientoInventarioRepository.class);
    private final PagoRepository pagos = repositorio(PagoRepository.class);
    private final MetodoPagoRepository metodos = repositorio(MetodoPagoRepository.class);
    private final ComprobanteRepository comprobantes = repositorio(ComprobanteRepository.class);

    private final Producto producto = Producto.builder().idProducto(9).nombre("Cera").categoria("Insumo")
            .minimo(1).stock(5).costo(BigDecimal.TEN).build();
    private final Empleado operario = Empleado.builder().idEmpleado(2).activo(true).cargo(Cargo.OPERARIO).build();
    private final Servicio lavado = Servicio.builder().idServicio(3).nombre("Lavado").activo(true)
            .precioBase(BigDecimal.TEN).duracionEstimadaMinutos(30).build();
    private final OrdenAtencion orden = OrdenAtencion.builder().idOrden(4).operario(operario)
            .recepcionista(Empleado.builder().idEmpleado(88).cargo(Cargo.RECEPCIONISTA).activo(true).build())
            .fechaHoraIngreso(LocalDateTime.of(2020, 1, 1, 10, 0)).total(BigDecimal.TEN)
            .cliente(Cliente.builder().nombreRazon("Cliente").tipoDocumento(TipoDocumento.DNI).build())
            .vehiculo(Vehiculo.builder().placa("ABC-123").build()).build();
    private final MetodoPago metodo = MetodoPago.builder().idMetodo(5).nombre("Efectivo").build();
    private final Pago pago = Pago.builder().idPago(6).ordenAtencion(orden).metodoPago(metodo)
            .monto(BigDecimal.TEN).estadoPago(EstadoPago.CONFIRMADO).build();
    private ProductoService almacen;
    private AtencionService atencion;
    private PagoService finanzas;
    private ComprobanteService emision;
    private EmpleadoService catalogoEmpleados;
    private ServicioService catalogoServicios;

    private <T> T repositorio(Class<T> tipo) {
        T doble = mock(tipo);
        beans.registerSingleton(tipo.getSimpleName(), doble);
        return doble;
    }

    private <T> T crear(Class<T> tipo) {
        return tipo.cast(beans.autowire(tipo, DefaultListableBeanFactory.AUTOWIRE_CONSTRUCTOR, false));
    }

    @BeforeEach
    void preparar() {
        beans.registerSingleton("sesion", sesion);
        beans.registerSingleton("acceso", new AccesoService(sesion, usuarios));
        beans.registerSingleton("reloj", Clock.systemDefaultZone());
        finanzas = crear(PagoService.class);
        beans.registerSingleton("finanzas", finanzas);
        atencion = crear(AtencionService.class);
        almacen = crear(ProductoService.class);
        emision = crear(ComprobanteService.class);
        catalogoEmpleados = crear(EmpleadoService.class);
        catalogoServicios = crear(ServicioService.class);

        when(clientes.save(any())).thenReturn(orden.getCliente());
        when(vehiculos.save(any())).thenReturn(orden.getVehiculo());
        when(ordenes.findById(4)).thenReturn(Optional.of(orden));
        when(ordenes.findByIdParaEntrega(4)).thenReturn(Optional.of(orden));
        when(ordenes.saveAndFlush(orden)).thenReturn(orden);
        when(empleados.findById(2)).thenReturn(Optional.of(operario));
        when(servicios.findById(3)).thenReturn(Optional.of(lavado));
        when(productos.findByIdParaMovimiento(9)).thenReturn(Optional.of(producto));
        when(metodos.findById(5)).thenReturn(Optional.of(metodo));
        when(pagos.findById(6)).thenReturn(Optional.of(pago));
        when(pagos.findByOrdenAtencion_IdOrden(4)).thenReturn(Optional.of(pago));
        when(detalles.findByOrdenAtencion_IdOrdenOrderByServicio_NombreAsc(4)).thenReturn(List.of(
                DetalleOrden.builder().servicio(lavado).cantidad((short) 1).precioAplicado(BigDecimal.TEN).build()));
    }

    @AfterEach
    void cerrar() {
        beans.destroySingletons();
    }

    enum Actor { SIN_SESION, CUENTA_INACTIVA, EMPLEADO_INACTIVO, CUENTA_ELIMINADA, CARGO_INCORRECTO }

    private void identificar(Cargo cargo, Actor condicion) {
        if (condicion == Actor.SIN_SESION) return;
        // La sesión conserva el rol anterior. Solo la identidad persistida otorga permiso.
        sesion.setUsuarioActual(Usuario.builder().idUsuario(1).activo(true)
                .empleado(Empleado.builder().activo(true).cargo(Cargo.ADMINISTRADOR).build()).build());
        Usuario vigente = Usuario.builder().idUsuario(1).activo(condicion != Actor.CUENTA_INACTIVA)
                .empleado(Empleado.builder().activo(condicion != Actor.EMPLEADO_INACTIVO).cargo(cargo).build()).build();
        when(usuarios.findActualConEmpleado(1)).thenReturn(
                condicion == Actor.CUENTA_ELIMINADA ? Optional.empty() : Optional.of(vigente));
    }

    private void deniega(Executable accion) {
        assertThrows(IllegalStateException.class, accion);
        verifyNoInteractions(ordenes, detalles, servicios, empleados, clientes, vehiculos,
                productos, movimientos, pagos, metodos, comprobantes);
    }

    private void editar() {
        orden.setEstado(EstadoOrden.EN_PROCESO);
        atencion.guardarOrden(orden, "Cliente", TipoDocumento.DNI, "12345678", "999999999", null,
                "ABC-123", "Auto", null, null, null, orden.getFechaHoraIngreso(), null, operario,
                List.of(lavado), null, ModoEstimacion.CONSERVAR);
    }

    private void finalizar() {
        orden.setEstado(EstadoOrden.EN_PROCESO);
        atencion.finalizarOrden(orden);
    }

    private void entregar() {
        orden.setEstado(EstadoOrden.PAGADA);
        orden.setFechaHoraFinalizacion(orden.getFechaHoraIngreso());
        atencion.entregarOrden(orden);
    }

    private void cobrar() {
        orden.setEstado(EstadoOrden.FINALIZADA);
        finanzas.registrarPago(orden, metodo, null);
    }

    @ParameterizedTest @EnumSource(Actor.class)
    void protegeAtencionFinanzasYComprobantes(Actor condicion) {
        identificar(condicion == Actor.CARGO_INCORRECTO ? Cargo.OPERARIO : Cargo.RECEPCIONISTA, condicion);
        assertAll(
                () -> deniega(this::editar), () -> deniega(this::finalizar), () -> deniega(this::entregar),
                () -> deniega(this::cobrar), () -> deniega(() -> emision.emitirOConsultar(6, TipoComprobante.BOLETA)),
                () -> deniega(() -> emision.vistaPrevia(6, TipoComprobante.BOLETA)),
                () -> deniega(finanzas::listarPagos), () -> deniega(finanzas::totalIngresos),
                () -> deniega(finanzas::listarMetodosPago), () -> deniega(finanzas::listarOrdenesPendientesPago),
                () -> deniega(catalogoEmpleados::listarOperariosActivos), () -> deniega(catalogoServicios::listarServiciosActivos));
    }

    @ParameterizedTest @EnumSource(Actor.class)
    void protegeInventario(Actor condicion) {
        identificar(condicion == Actor.CARGO_INCORRECTO ? Cargo.RECEPCIONISTA : Cargo.OPERARIO, condicion);
        assertAll(() -> deniega(() -> almacen.guardarProducto(producto)),
                () -> deniega(() -> almacen.registrarMovimiento(producto, TipoMovimiento.SALIDA, 1, null)),
                () -> deniega(() -> almacen.listarMovimientos(producto)),
                () -> deniega(almacen::contarCategorias), () -> deniega(almacen::contarMovimientos));
    }

    @ParameterizedTest @EnumSource(value = Actor.class, names = "CARGO_INCORRECTO", mode = EnumSource.Mode.EXCLUDE)
    void lecturasCompartidasExigenActorVigente(Actor condicion) {
        identificar(Cargo.ADMINISTRADOR, condicion);
        assertAll(() -> deniega(finanzas::totalIngresosHoy), () -> deniega(atencion::listarOrdenes),
                () -> deniega(() -> atencion.consultar(
                        new com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.Filtro(
                                com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.Periodo.TODAS,"",null,null),false,0,5)),
                () -> deniega(atencion::serviciosEnOrdenes),
                () -> deniega(almacen::listarProductos), () -> deniega(almacen::contarProductosBajoStock),
                () -> deniega(atencion::contarServiciosHoy), () -> deniega(atencion::contarOrdenesProgramadasHoy));
    }

    @ParameterizedTest
    @EnumSource(value = Cargo.class, names = {"ADMINISTRADOR", "RECEPCIONISTA"})
    void ordenRecuperadaLlegaALaTablaEnLosCincoPeriodos(Cargo cargo) throws Exception {
        identificar(cargo, null);
        orden.setEstado(EstadoOrden.EN_PROCESO);
        orden.setDetalles(List.of());
        when(ordenes.findAllConDetalle()).thenReturn(List.of(orden));
        assertEquals(List.of(orden), atencion.listarOrdenes());

        var reloj = Clock.fixed(orden.getFechaHoraIngreso().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        beans.destroySingleton("reloj");
        beans.registerSingleton("reloj",reloj);
        atencion = crear(AtencionService.class);
        when(ordenes.contarFiltro(any(),any())).thenAnswer(inv -> {
            var intervalo = (com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.Intervalo)inv.getArgument(1);
            return intervalo.contiene(orden.getFechaHoraIngreso())
                    ? new OrdenAtencionConsulta.Conteos(1,0,1,0) : OrdenAtencionConsulta.Conteos.CERO;
        });
        when(ordenes.idsPagina(any(),any(),anyBoolean(),anyInt(),anyInt())).thenReturn(List.of(4));
        when(ordenes.findPaginaConDetalle(List.of(4))).thenReturn(List.of(orden));
        var listo = new CountDownLatch(1);
        try {
            Platform.startup(listo::countDown);
        } catch (IllegalStateException iniciado) {
            Platform.runLater(listo::countDown);
        }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
        var prueba = new FutureTask<Void>(() -> {
            var controlador = new AtencionController(beans.getBean(AccesoService.class), atencion,
                    mock(AlertManager.class), catalogoServicios, reloj);
            var loader = new FXMLLoader(getClass().getResource("/views/modulos/atencion.fxml"));
            loader.setControllerFactory(tipo -> controlador);
            try {
                loader.load();
                var tabla = (TableView<?>) loader.getNamespace().get("tabla");
                var periodo = (ComboBox<?>) loader.getNamespace().get("periodo");
                for (var opcion : List.of("Hoy", "Semana", "Mes", "Todas", "Rango personalizado")) {
                    int indice = periodo.getItems().stream().map(Object::toString).toList().indexOf(opcion);
                    assertTrue(indice >= 0);
                    periodo.getSelectionModel().select(indice);
                    if (opcion.equals("Rango personalizado")) {
                        var fecha = orden.getFechaHoraIngreso().toLocalDate();
                        ((javafx.scene.control.DatePicker)loader.getNamespace().get("fechaInicial")).setValue(fecha);
                        ((javafx.scene.control.DatePicker)loader.getNamespace().get("fechaFinal")).setValue(fecha);
                        ((javafx.scene.control.Button)loader.getNamespace().get("btnAplicarRango")).fire();
                    }
                    controlador.actualizar();
                    assertEquals(List.of(orden), tabla.getItems(), opcion);
                }
            } finally {
                controlador.cerrar();
            }
            return null;
        });
        Platform.runLater(prueba);
        prueba.get(20, TimeUnit.SECONDS);
    }

    @ParameterizedTest @EnumSource(Cargo.class)
    void conservaOperacionesLegitimas(Cargo cargo) {
        identificar(cargo, null);
        assertDoesNotThrow(finanzas::totalIngresosHoy);
        if (cargo == Cargo.OPERARIO) assertThrows(IllegalStateException.class, atencion::listarOrdenes);
        else assertDoesNotThrow(atencion::listarOrdenes);
        if (cargo == Cargo.RECEPCIONISTA) assertThrows(IllegalStateException.class, almacen::listarProductos);
        else assertDoesNotThrow(almacen::listarProductos);
        if (cargo != Cargo.OPERARIO) {
            editar();
            assertEquals(88, orden.getRecepcionista().getIdEmpleado());
            finalizar();
            cobrar();
            entregar();
            assertEquals(EstadoOrden.ENTREGADA, orden.getEstado());
            emision.emitirOConsultar(6, TipoComprobante.BOLETA);
            verify(comprobantes).saveAndFlush(any());
        }
        if (cargo != Cargo.RECEPCIONISTA) {
            almacen.guardarProducto(producto);
            almacen.registrarMovimiento(producto, TipoMovimiento.SALIDA, 1, null);
            assertEquals(4, producto.getStock());
        }
    }
}
