
package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.security.AccesoService.Modulo;
import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.entity.Cliente;
import com.gatrix.sistemaGatrix.model.entity.DetalleOrden;
import com.gatrix.sistemaGatrix.model.entity.DetalleOrdenId;
import com.gatrix.sistemaGatrix.model.entity.Empleado;
import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.entity.Servicio;
import com.gatrix.sistemaGatrix.model.entity.TipoDocumento;
import com.gatrix.sistemaGatrix.model.entity.Vehiculo;
import com.gatrix.sistemaGatrix.model.repository.ClienteRepository;
import com.gatrix.sistemaGatrix.model.repository.DetalleOrdenRepository;
import com.gatrix.sistemaGatrix.model.repository.EmpleadoRepository;
import com.gatrix.sistemaGatrix.model.repository.OrdenAtencionRepository;
import com.gatrix.sistemaGatrix.model.repository.ServicioRepository;
import com.gatrix.sistemaGatrix.model.repository.VehiculoRepository;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.validation.ValidationUtils;
import com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion;
import com.gatrix.sistemaGatrix.atencion.calculation.EstimacionAtencionCalculator;
import jakarta.transaction.Transactional;
import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;
import com.gatrix.sistemaGatrix.model.repository.OrdenAtencionConsulta.Conteos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AtencionService {

    private final OrdenAtencionRepository ordenAtencionRepository;
    private final DetalleOrdenRepository detalleOrdenRepository;
    private final EmpleadoRepository empleadoRepository;
    private final ClienteRepository clienteRepository;
    private final VehiculoRepository vehiculoRepository;
    private final ServicioRepository servicioRepository;
    private final SesionManager sesionManager;
    private final PagoService pagoService;
    private final Clock clock;
    private final AccesoService accesoService;

    @Transactional
    public void entregarOrden(OrdenAtencion ordenAtencion) {
        accesoService.verificarAcceso(Modulo.ATENCION);
        if (ordenAtencion == null || ordenAtencion.getIdOrden() == null) {
            throw new IllegalArgumentException(
                    "Selecciona una orden válida."
            );
        }

        OrdenAtencion orden = ordenAtencionRepository
                .findByIdParaEntrega(ordenAtencion.getIdOrden())
                .orElseThrow(() -> new IllegalArgumentException(
                        "La orden ya no existe."
                ));

        validarOrdenParaEntrega(orden);
        pagoService.validarPagoCompleto(orden);

        LocalDateTime entrega = LocalDateTime.now(clock);

        if (entrega.isBefore(orden.getFechaHoraFinalizacion())) {
            throw new IllegalArgumentException(
                    "La entrega real no puede ser anterior a la finalización."
            );
        }

        orden.setFechaHoraEntregaReal(entrega);
        orden.setEstado(EstadoOrden.ENTREGADA);

        ordenAtencionRepository.saveAndFlush(orden);
    }

    private void validarOrdenParaEntrega(OrdenAtencion orden) {
        if (orden.getEstado() != EstadoOrden.PAGADA) {
            throw new IllegalArgumentException(
                    "Solo se puede entregar una orden pagada."
            );
        }

        if (orden.getFechaHoraEntregaReal() != null) {
            throw new IllegalArgumentException(
                    "La entrega de la orden ya fue registrada."
            );
        }

        if (orden.getFechaHoraFinalizacion() == null) {
            throw new IllegalArgumentException(
                    "La orden no tiene fecha de finalización."
            );
        }
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public java.util.Optional<Cliente> buscarCliente(TipoDocumento tipo, String documento) {
        accesoService.verificarAcceso(Modulo.ATENCION);
        if (tipo == null || documento == null || documento.isBlank()
                || !ValidationUtils.isValidDocumento(tipo.name(), documento.trim())) {
            throw new IllegalArgumentException("El documento no corresponde al tipo seleccionado.");
        }
        return clienteRepository.findByTipoDocumentoAndNroDocumento(tipo, documento.trim());
    }

    public List<OrdenAtencion> listarOrdenes() {
        accesoService.verificarAcceso(Modulo.ATENCION);
        return ordenAtencionRepository.findAllConDetalle();
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true,
            isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Vista consultar(Filtro filtro, boolean ascendente, int indice, int tamano) {
        accesoService.verificarAcceso(Modulo.ATENCION);
        if (tamano <= 0 || tamano > 100) throw new IllegalArgumentException("Tamaño de página inválido.");
        LocalDate hoy = LocalDate.now(clock);
        var intervalo = filtro.intervalo(hoy, false); // Validar antes de cualquier consulta de negocio.
        var actual = ordenAtencionRepository.contarFiltro(filtro, intervalo);
        var anterior = filtro.tieneComparacion()
                ? ordenAtencionRepository.contarFiltro(filtro, filtro.intervalo(hoy, true)) : Conteos.CERO;
        int total = Math.toIntExact(actual.atenciones());
        int paginas = Math.max(1, (int)((total + (long)tamano - 1) / tamano));
        int pagina = Math.max(0, Math.min(indice, paginas - 1));
        var ids = total == 0 ? List.<Integer>of()
                : ordenAtencionRepository.idsPagina(filtro, intervalo, ascendente, pagina, tamano);
        var filas = ids.isEmpty() ? List.<OrdenAtencion>of() : ordenAtencionRepository.findPaginaConDetalle(ids);
        var porId = filas.stream().collect(java.util.stream.Collectors.toMap(OrdenAtencion::getIdOrden, o -> o));
        var ordenadas = ids.stream().map(porId::get).toList();
        return new Vista(new Pagina(ordenadas, pagina, paginas, total == 0 ? 0 : pagina * tamano + 1,
                (int)Math.min(total, (long)pagina * tamano + tamano), total),
                new Indicadores(new Medida(actual.atenciones(), anterior.atenciones()),
                        new Medida(actual.clientes(), anterior.clientes()),
                        new Medida(actual.enProceso(), anterior.enProceso()),
                        new Medida(actual.finalizadas(), anterior.finalizadas())));
    }

    public List<Servicio> serviciosEnOrdenes() {
        accesoService.verificarAcceso(Modulo.ATENCION);
        return ordenAtencionRepository.findServiciosEnOrdenes();
    }

    public long contarOrdenesProgramadasHoy() {
        accesoService.verificarAcceso(Modulo.DASHBOARD);
        LocalDate hoy = LocalDate.now(clock);
        return ordenAtencionRepository.contarEstadoEnPeriodo(EstadoOrden.REGISTRADA,
                hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay());
    }

    public long contarServiciosEnProceso() {
        return listarOrdenes().stream()
                .filter(orden ->
                        orden.getEstado() == EstadoOrden.EN_PROCESO
                )
                .count();
    }

    public long contarCompletadosHoy() {
        LocalDate hoy = LocalDate.now(clock);

        return listarOrdenes().stream()
                .filter(orden ->
                        orden.getEstado() == EstadoOrden.FINALIZADA
                                || orden.getEstado() == EstadoOrden.PAGADA
                                || orden.getEstado() == EstadoOrden.ENTREGADA
                )
                .filter(orden ->
                        orden.getFechaHoraFinalizacion() != null
                                && orden.getFechaHoraFinalizacion()
                                .toLocalDate()
                                .equals(hoy)
                )
                .count();
    }

    public long contarClientesAtendidosHoy() {
        LocalDate hoy = LocalDate.now(clock);

        return listarOrdenes().stream()
                .filter(orden ->
                        esDeHoy(orden.getFechaHoraIngreso(), hoy)
                )
                .map(orden ->
                        orden.getCliente().getIdCliente()
                )
                .distinct()
                .count();
    }

    public long contarServiciosHoy() {
        accesoService.verificarAcceso(Modulo.DASHBOARD);
        LocalDate hoy = LocalDate.now(clock);
        return ordenAtencionRepository.contarIngresosEnPeriodo(
                hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay());
    }

    @Transactional
    public OrdenAtencion guardarOrden(
            OrdenAtencion editando,
            String nombreCliente,
            TipoDocumento tipoDocumento,
            String nroDocumento,
            String telefono,
            String correo,
            String placa,
            String descripcionVehiculo,
            String modelo,
            String color,
            String tipoVehiculo,
            LocalDateTime fechaHora,
            LocalDateTime fechaHoraEntregaEstimada,
            Empleado operario,
            List<Servicio> servicios,
            String observaciones,
            ModoEstimacion modoEstimacion
    ) {
        return guardarOrden(editando, nombreCliente, tipoDocumento, nroDocumento, telefono, correo,
                placa, descripcionVehiculo, modelo, color, tipoVehiculo, fechaHora,
                fechaHoraEntregaEstimada, operario, servicios, observaciones, modoEstimacion, null);
    }

    /** El ID recuperado se revalida dentro de la transacción; su ficha no se modifica. */
    @Transactional
    public OrdenAtencion guardarOrden(
            OrdenAtencion editando, String nombreCliente, TipoDocumento tipoDocumento,
            String nroDocumento, String telefono, String correo, String placa,
            String descripcionVehiculo, String modelo, String color, String tipoVehiculo,
            LocalDateTime fechaHora, LocalDateTime fechaHoraEntregaEstimada,
            Empleado operario, List<Servicio> servicios, String observaciones,
            ModoEstimacion modoEstimacion, Integer idClienteRecuperado
    ) {
        accesoService.verificarAcceso(Modulo.ATENCION);
        validarDatos(
                nombreCliente,
                tipoDocumento,
                nroDocumento,
                telefono,
                placa,
                descripcionVehiculo,
                operario,
                servicios,
                observaciones
        );

        OrdenAtencion orden;

        if (editando == null || editando.getIdOrden() == null) {
            orden = new OrdenAtencion();
        } else {
            orden = ordenAtencionRepository
                    .findById(editando.getIdOrden())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "La orden ya no existe."
                    ));
        }

        if (orden.getIdOrden() != null
                && orden.getEstado() != EstadoOrden.REGISTRADA
                && orden.getEstado() != EstadoOrden.EN_PROCESO) {
            throw new IllegalStateException("No se puede editar una orden ya finalizada.");
        }
        if (modoEstimacion == null) {
            throw new IllegalArgumentException("Selecciona el modo de estimación.");
        }
        if (modoEstimacion == ModoEstimacion.CONSERVAR && orden.getIdOrden() == null) {
            throw new IllegalArgumentException("Solo se puede conservar la estimación de una orden existente.");
        }

        LocalDateTime ahora = LocalDateTime.now(clock);


        Empleado recepcionista = resolverRecepcionista(orden);

        // Comprobar que el operario existe y sigue activo.
        Empleado operarioGestionado = empleadoRepository
                .findById(operario.getIdEmpleado())
                .orElseThrow(() -> new IllegalArgumentException(
                        "El operario ya no existe."
                ));

        // Una orden en edición conserva a su operario histórico aunque su cargo
        // haya cambiado o el empleado esté inactivo. Solo se exige cargo
        // OPERARIO y estado activo al asignar un empleado diferente o nuevo.
        boolean conservaOperarioHistorico = orden.getIdOrden() != null
                && orden.getOperario() != null
                && java.util.Objects.equals(
                        orden.getOperario().getIdEmpleado(),
                        operarioGestionado.getIdEmpleado()
                );

        if (!conservaOperarioHistorico
                && (operarioGestionado.getCargo() != Cargo.OPERARIO
                || !Boolean.TRUE.equals(operarioGestionado.getActivo()))) {
            throw new IllegalArgumentException(
                    "Selecciona un operario activo."
            );
        }

        // Obtener los servicios directamente de la base de datos.
        List<Servicio> serviciosGestionados = servicios.stream()
                .map(servicio -> {
                    if (servicio == null
                            || servicio.getIdServicio() == null) {
                        throw new IllegalArgumentException(
                                "Selecciona servicios válidos."
                        );
                    }

                    return servicioRepository
                            .findById(servicio.getIdServicio())
                            .orElseThrow(() ->
                                    new IllegalArgumentException(
                                            "Uno de los servicios ya no existe."
                                    )
                            );
                })
                .toList();

        // No permitir servicios desactivados.
        if (serviciosGestionados.stream()
                .anyMatch(servicio ->
                        !Boolean.TRUE.equals(servicio.getActivo())
                )) {
            throw new IllegalArgumentException(
                    "La atención contiene un servicio inactivo."
            );
        }

        // Evitar servicios duplicados en una misma orden.
        if (serviciosGestionados.stream()
                .map(Servicio::getIdServicio)
                .distinct()
                .count() != serviciosGestionados.size()) {
            throw new IllegalArgumentException(
                    "La atención contiene servicios repetidos."
            );
        }

        // Comprobar precios antes de calcular el total.
        if (serviciosGestionados.stream()
                .anyMatch(servicio ->
                        servicio.getPrecioBase() == null
                                || servicio.getPrecioBase().signum() < 0
                )) {
            throw new IllegalArgumentException(
                    "La atención contiene un servicio con precio inválido."
            );
        }

        BigDecimal total = serviciosGestionados.stream()
                .map(Servicio::getPrecioBase)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (total.signum() <= 0) {
            throw new IllegalArgumentException(
                    "La atención debe tener un importe total mayor a cero."
            );
        }

        if (serviciosGestionados.stream().anyMatch(servicio -> servicio.getDuracionEstimadaMinutos() == null
                || servicio.getDuracionEstimadaMinutos() <= 0)) {
            throw new IllegalArgumentException("Todos los servicios deben tener duración positiva en minutos.");
        }

        LocalDateTime fechaIngreso = fechaHora == null ? ahora : fechaHora;
        fechaHoraEntregaEstimada = resolverEstimacion(orden, fechaIngreso,
                fechaHoraEntregaEstimada, serviciosGestionados, modoEstimacion);

        if (fechaHoraEntregaEstimada != null
                && fechaHoraEntregaEstimada.isBefore(fechaIngreso)) {
            throw new IllegalArgumentException(
                    "La entrega estimada no puede ser anterior al ingreso."
            );
        }

        // Resolver cliente después de validar la orden y sus servicios.
        Cliente cliente = resolverCliente(
                nombreCliente.trim(),
                tipoDocumento,
                nroDocumento.trim(),
                telefono == null ? null : telefono.trim(),
                correo == null ? null : correo.trim(),
                idClienteRecuperado
        );

        // Buscar por placa para evitar modificar otro vehículo.
        Vehiculo vehiculo = resolverVehiculo(
                cliente,
                placa.trim().toUpperCase(Locale.ROOT),
                descripcionVehiculo.trim(),
                modelo == null ? null : modelo.trim(),
                color == null ? null : color.trim(),
                tipoVehiculo == null ? null : tipoVehiculo.trim()
        );

        orden.setCliente(cliente);
        orden.setVehiculo(vehiculo);
        orden.setRecepcionista(recepcionista);
        orden.setOperario(operarioGestionado);
        orden.setFechaHoraIngreso(fechaIngreso);
        orden.setFechaHoraEntregaEstimada(
                fechaHoraEntregaEstimada
        );

        orden.setObservaciones(
                observaciones == null || observaciones.isBlank()
                        ? null
                        : observaciones.trim()
        );

        orden.setTotal(total);

        if (orden.getIdOrden() == null) {
            orden.setEstado(
                    fechaIngreso.isAfter(ahora)
                            ? EstadoOrden.REGISTRADA
                            : EstadoOrden.EN_PROCESO
            );
        }

        OrdenAtencion ordenGuardada =
                ordenAtencionRepository.saveAndFlush(orden);

        // Al editar, reemplazar los detalles anteriores.
        if (editando != null && editando.getIdOrden() != null) {
            detalleOrdenRepository
                    .deleteByOrdenAtencion_IdOrden(
                            ordenGuardada.getIdOrden()
                    );

            detalleOrdenRepository.flush();
        }

        List<DetalleOrden> detalles = new ArrayList<>();

        for (Servicio servicio : serviciosGestionados) {
            DetalleOrden detalle = DetalleOrden.builder()
                    .id(new DetalleOrdenId(
                            ordenGuardada.getIdOrden(),
                            servicio.getIdServicio()
                    ))
                    .ordenAtencion(ordenGuardada)
                    .servicio(servicio)
                    .cantidad((short) 1)
                    .precioAplicado(servicio.getPrecioBase())
                    .build();

            detalles.add(detalle);
        }

        detalleOrdenRepository.saveAllAndFlush(detalles);
        ordenGuardada.setDetalles(detalles);

        return ordenGuardada;
    }

    private LocalDateTime resolverEstimacion(OrdenAtencion orden, LocalDateTime ingreso,
                                            LocalDateTime manual, List<Servicio> servicios,
                                            ModoEstimacion modo) {
        return switch (modo) {
            case AUTOMATICA -> EstimacionAtencionCalculator.calcular(ingreso,
                    servicios.stream().map(Servicio::getDuracionEstimadaMinutos).toList());
            case CONSERVAR -> orden.getFechaHoraEntregaEstimada();
            case MANUAL -> {
                if (manual == null) {
                    throw new IllegalArgumentException("Completa la fecha y hora de la estimación manual.");
                }
                yield manual;
            }
        };
    }

    @Transactional
    public void finalizarOrden(OrdenAtencion ordenAtencion) {
        accesoService.verificarAcceso(Modulo.ATENCION);
        if (ordenAtencion == null
                || ordenAtencion.getIdOrden() == null) {
            throw new IllegalArgumentException(
                    "Selecciona una orden válida."
            );
        }

        OrdenAtencion orden = ordenAtencionRepository
                .findById(ordenAtencion.getIdOrden())
                .orElseThrow(() -> new IllegalArgumentException(
                        "La orden ya no existe."
                ));

        if (orden.getEstado() == EstadoOrden.FINALIZADA
                || orden.getEstado() == EstadoOrden.PAGADA
                || orden.getEstado() == EstadoOrden.ENTREGADA) {
            throw new IllegalArgumentException(
                    "La orden ya fue finalizada."
            );
        }

        LocalDateTime finalizacion = LocalDateTime.now(clock);

        if (finalizacion.isBefore(orden.getFechaHoraIngreso())) {
            throw new IllegalArgumentException(
                    "No se puede finalizar antes de la fecha y hora de ingreso."
            );
        }

        orden.setFechaHoraFinalizacion(finalizacion);
        orden.setEstado(EstadoOrden.FINALIZADA);

        ordenAtencionRepository.save(orden);
    }

    private Cliente resolverCliente(
            String nombreCliente,
            TipoDocumento tipoDocumento,
            String nroDocumento,
            String telefono,
            String correo,
            Integer idClienteRecuperado
    ) {
        if (idClienteRecuperado != null) {
            Cliente recuperado = clienteRepository.findById(idClienteRecuperado)
                    .orElseThrow(() -> new IllegalArgumentException("El cliente recuperado ya no existe. Busca nuevamente."));
            if (recuperado.getTipoDocumento() != tipoDocumento
                    || !java.util.Objects.equals(recuperado.getNroDocumento(), nroDocumento)) {
                throw new IllegalArgumentException("El documento no corresponde al cliente recuperado. Busca nuevamente.");
            }
            return recuperado;
        }
        Cliente cliente = clienteRepository
                .findByTipoDocumentoAndNroDocumento(
                        tipoDocumento,
                        nroDocumento
                )
                .orElseGet(Cliente::new);

        cliente.setNombreRazon(nombreCliente);
        cliente.setTipoDocumento(tipoDocumento);
        cliente.setNroDocumento(nroDocumento);

        cliente.setTelefono(
                telefono == null || telefono.isBlank()
                        ? null
                        : telefono
        );

        cliente.setCorreo(
                correo == null || correo.isBlank()
                        ? null
                        : correo
        );

        return clienteRepository.save(cliente);
    }

    private Vehiculo resolverVehiculo(
            Cliente cliente,
            String placa,
            String descripcionVehiculo,
            String modelo,
            String color,
            String tipoVehiculo
    ) {
        Vehiculo vehiculo = vehiculoRepository
                .findByPlacaIgnoreCase(placa)
                .orElseGet(Vehiculo::new);

        // Una placa existente no puede asignarse a otro cliente.
        if (vehiculo.getIdVehiculo() != null
                && vehiculo.getCliente() != null
                && !vehiculo.getCliente()
                .getIdCliente()
                .equals(cliente.getIdCliente())) {
            throw new IllegalArgumentException(
                    "La placa está registrada a otro cliente."
            );
        }

        vehiculo.setCliente(cliente);
        vehiculo.setPlaca(placa);
        vehiculo.setMarca(descripcionVehiculo);

        vehiculo.setModelo(
                modelo == null || modelo.isBlank()
                        ? null
                        : modelo
        );

        vehiculo.setColor(
                color == null || color.isBlank()
                        ? null
                        : color
        );

        vehiculo.setTipoVehiculo(
                tipoVehiculo == null || tipoVehiculo.isBlank()
                        ? null
                        : tipoVehiculo
        );

        return vehiculoRepository.save(vehiculo);
    }

    private Empleado resolverRecepcionista(
            OrdenAtencion orden
    ) {
        // Conservar al recepcionista original al editar una orden.
        if (orden.getRecepcionista() != null) {
            return orden.getRecepcionista();
        }

        if (sesionManager.getUsuarioActual() == null
                || sesionManager.getUsuarioActual()
                .getEmpleado() == null) {
            throw new IllegalStateException(
                    "No hay un empleado asociado a la sesión actual."
            );
        }

        Integer idEmpleado = sesionManager
                .getUsuarioActual()
                .getEmpleado()
                .getIdEmpleado();

        Empleado recepcionista = empleadoRepository
                .findById(idEmpleado)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "El empleado de la sesión ya no existe."
                        )
                );

        if (!Boolean.TRUE.equals(recepcionista.getActivo())
                || (recepcionista.getCargo() != Cargo.RECEPCIONISTA
                && recepcionista.getCargo() != Cargo.ADMINISTRADOR)) {
            throw new IllegalArgumentException(
                    "Solo un recepcionista o administrador activo "
                            + "puede registrar atenciones."
            );
        }

        return recepcionista;
    }

    private void validarDatos(
            String nombreCliente,
            TipoDocumento tipoDocumento,
            String nroDocumento,
            String telefono,
            String placa,
            String descripcionVehiculo,
            Empleado operario,
            List<Servicio> servicios,
            String observaciones
    ) {
        if (nombreCliente == null || nombreCliente.isBlank()) {
            throw new IllegalArgumentException(
                    "Ingresa el nombre del cliente."
            );
        }

        if (nombreCliente.trim().length() > 150) {
            throw new IllegalArgumentException(
                    "El nombre del cliente no debe superar 150 caracteres."
            );
        }

        if (tipoDocumento == null
                || nroDocumento == null
                || nroDocumento.isBlank()) {
            throw new IllegalArgumentException(
                    "Completa el documento del cliente."
            );
        }

        if (!ValidationUtils.isValidDocumento(
                tipoDocumento.name(),
                nroDocumento.trim()
        )) {
            throw new IllegalArgumentException(
                    "El número de documento no corresponde "
                            + "al tipo seleccionado."
            );
        }

        if (ValidationUtils.notEmpty(telefono)
                && !ValidationUtils.isValidTelefono(
                telefono.trim()
        )) {
            throw new IllegalArgumentException(
                    "El teléfono debe contener 9 dígitos "
                            + "y empezar con 9."
            );
        }

        if (!ValidationUtils.notEmpty(placa)) {
            throw new IllegalArgumentException(
                    "Ingresa la placa del vehículo."
            );
        }

        if (placa.trim().length() > 10) {
            throw new IllegalArgumentException(
                    "La placa no debe superar 10 caracteres."
            );
        }

        if (!ValidationUtils.notEmpty(descripcionVehiculo)) {
            throw new IllegalArgumentException(
                    "Ingresa la marca o descripción del vehículo."
            );
        }

        if (descripcionVehiculo.trim().length() > 50) {
            throw new IllegalArgumentException(
                    "La descripción del vehículo "
                            + "no debe superar 50 caracteres."
            );
        }

        if (operario == null
                || operario.getIdEmpleado() == null) {
            throw new IllegalArgumentException(
                    "Selecciona un operario."
            );
        }

        if (servicios == null || servicios.isEmpty()) {
            throw new IllegalArgumentException(
                    "Selecciona al menos un servicio."
            );
        }

        if (observaciones != null
                && observaciones.trim().length() > 250) {
            throw new IllegalArgumentException(
                    "Las observaciones no deben superar 250 caracteres."
            );
        }
    }

    private boolean esDeHoy(
            LocalDateTime fechaHora,
            LocalDate hoy
    ) {
        return fechaHora != null
                && fechaHora.toLocalDate().equals(hoy);
    }
}
