package com.gatrix.sistemaGatrix.model.service;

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
import com.gatrix.sistemaGatrix.util.ValidationUtils;
import com.gatrix.sistemaGatrix.util.ModoEstimacion;
import com.gatrix.sistemaGatrix.util.EstimacionAtencionCalculator;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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

    @Transactional
    public void entregarOrden(OrdenAtencion ordenAtencion) {
        if (ordenAtencion == null || ordenAtencion.getIdOrden() == null) {
            throw new IllegalArgumentException("Selecciona una orden válida.");
        }
        OrdenAtencion orden = ordenAtencionRepository.findByIdParaEntrega(ordenAtencion.getIdOrden())
                .orElseThrow(() -> new IllegalArgumentException("La orden ya no existe."));
        validarOrdenParaEntrega(orden);
        pagoService.validarPagoCompleto(orden);
        LocalDateTime entrega = LocalDateTime.now(clock);
        if (entrega.isBefore(orden.getFechaHoraFinalizacion())) {
            throw new IllegalArgumentException("La entrega real no puede ser anterior a la finalización.");
        }
        orden.setFechaHoraEntregaReal(entrega);
        orden.setEstado(EstadoOrden.ENTREGADA);
        ordenAtencionRepository.saveAndFlush(orden);
    }

    private void validarOrdenParaEntrega(OrdenAtencion orden) {
        if (orden.getEstado() != EstadoOrden.PAGADA) {
            throw new IllegalArgumentException("Solo se puede entregar una orden pagada.");
        }
        if (orden.getFechaHoraEntregaReal() != null) {
            throw new IllegalArgumentException("La entrega de la orden ya fue registrada.");
        }
        if (orden.getFechaHoraFinalizacion() == null) {
            throw new IllegalArgumentException("La orden no tiene fecha de finalización.");
        }
    }

    public List<OrdenAtencion> listarOrdenes() {
        return ordenAtencionRepository.findAllConDetalle();
    }

    public long contarOrdenesProgramadasHoy() {
        LocalDate hoy = LocalDate.now();

        return listarOrdenes().stream()
                .filter(orden -> orden.getEstado() == EstadoOrden.REGISTRADA)
                .filter(orden -> esDeHoy(orden.getFechaHoraIngreso(), hoy))
                .count();
    }

    public long contarServiciosEnProceso() {
        return listarOrdenes().stream()
                .filter(orden -> orden.getEstado() == EstadoOrden.EN_PROCESO)
                .count();
    }

    public long contarCompletadosHoy() {
        LocalDate hoy = LocalDate.now();

        return listarOrdenes().stream()
                .filter(orden -> orden.getEstado() == EstadoOrden.FINALIZADA
                        || orden.getEstado() == EstadoOrden.PAGADA
                        || orden.getEstado() == EstadoOrden.ENTREGADA)
                .filter(orden -> orden.getFechaHoraFinalizacion() != null
                        && orden.getFechaHoraFinalizacion().toLocalDate().equals(hoy))
                .count();
    }

    public long contarClientesAtendidosHoy() {
        LocalDate hoy = LocalDate.now();

        return listarOrdenes().stream()
                .filter(orden -> esDeHoy(orden.getFechaHoraIngreso(), hoy))
                .map(orden -> orden.getCliente().getIdCliente())
                .distinct()
                .count();
    }

    public long contarServiciosHoy() {
        LocalDate hoy = LocalDate.now();

        return listarOrdenes().stream()
                .filter(orden -> esDeHoy(orden.getFechaHoraIngreso(), hoy))
                .count();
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
            orden = ordenAtencionRepository.findById(editando.getIdOrden())
                    .orElseThrow(() -> new IllegalArgumentException("La orden ya no existe."));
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

        Empleado recepcionista = resolverRecepcionista(orden);
        Empleado operarioGestionado = empleadoRepository.findById(operario.getIdEmpleado())
                .orElseThrow(() -> new IllegalArgumentException("El operario ya no existe."));

        List<Servicio> serviciosGestionados = servicios.stream()
                .map(servicio -> servicioRepository.findById(servicio.getIdServicio())
                        .orElseThrow(() -> new IllegalArgumentException("Uno de los servicios ya no existe.")))
                .toList();

        if (serviciosGestionados.stream().anyMatch(servicio -> servicio.getDuracionEstimadaMinutos() == null
                || servicio.getDuracionEstimadaMinutos() <= 0)) {
            throw new IllegalArgumentException("Todos los servicios deben tener duración positiva en minutos.");
        }

        BigDecimal total = serviciosGestionados.stream()
                .map(Servicio::getPrecioBase)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        LocalDateTime ahora = LocalDateTime.now(clock);
        LocalDateTime fechaIngreso =
                fechaHora == null
                        ? ahora
                        : fechaHora;

        fechaHoraEntregaEstimada = resolverEstimacion(orden, fechaIngreso,
                fechaHoraEntregaEstimada, serviciosGestionados, modoEstimacion);

        if (fechaHoraEntregaEstimada != null
                && fechaHoraEntregaEstimada.isBefore(fechaIngreso)) {
            throw new IllegalArgumentException(
                    "La entrega estimada no puede ser anterior al ingreso."
            );
        }

        Cliente cliente = resolverCliente(
                orden, nombreCliente.trim(), tipoDocumento, nroDocumento.trim(),
                telefono == null ? null : telefono.trim(), correo == null ? null : correo.trim());
        Vehiculo vehiculo = resolverVehiculo(
                orden, cliente, placa.trim().toUpperCase(), descripcionVehiculo.trim(),
                modelo == null ? null : modelo.trim(), color == null ? null : color.trim(),
                tipoVehiculo == null ? null : tipoVehiculo.trim());
        orden.setCliente(cliente);
        orden.setVehiculo(vehiculo);
        orden.setRecepcionista(recepcionista);
        orden.setOperario(operarioGestionado);

        orden.setFechaHoraIngreso(fechaIngreso);
        orden.setFechaHoraEntregaEstimada(fechaHoraEntregaEstimada);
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

        OrdenAtencion ordenGuardada = ordenAtencionRepository.saveAndFlush(orden);

        if (editando != null && editando.getIdOrden() != null) {
            detalleOrdenRepository.deleteByOrdenAtencion_IdOrden(ordenGuardada.getIdOrden());
            detalleOrdenRepository.flush();
        }

        List<DetalleOrden> detalles = new ArrayList<>();

        for (Servicio servicio : serviciosGestionados) {
            DetalleOrden detalle = DetalleOrden.builder()
                    .id(new DetalleOrdenId(ordenGuardada.getIdOrden(), servicio.getIdServicio()))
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
        if (ordenAtencion == null || ordenAtencion.getIdOrden() == null) {
            throw new IllegalArgumentException("Selecciona una orden válida.");
        }

        OrdenAtencion orden = ordenAtencionRepository.findById(ordenAtencion.getIdOrden())
                .orElseThrow(() -> new IllegalArgumentException("La orden ya no existe."));

        if (orden.getEstado() == EstadoOrden.FINALIZADA
                || orden.getEstado() == EstadoOrden.PAGADA
                || orden.getEstado() == EstadoOrden.ENTREGADA) {
            throw new IllegalArgumentException("La orden ya fue finalizada.");
        }

        LocalDateTime finalizacion = LocalDateTime.now();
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
            OrdenAtencion orden,
            String nombreCliente,
            TipoDocumento tipoDocumento,
            String nroDocumento,
            String telefono,
            String correo
    ) {
        Cliente cliente = clienteRepository
                .findByTipoDocumentoAndNroDocumento(tipoDocumento, nroDocumento)
                .orElseGet(() -> {
                    if (orden.getCliente() != null) {
                        return orden.getCliente();
                    }
                    return new Cliente();
                });

        cliente.setNombreRazon(nombreCliente);
        cliente.setTipoDocumento(tipoDocumento);
        cliente.setNroDocumento(nroDocumento);
        cliente.setTelefono(telefono == null || telefono.isBlank() ? null : telefono);
        cliente.setCorreo(correo == null || correo.isBlank() ? null : correo);

        return clienteRepository.save(cliente);
    }

    private Vehiculo resolverVehiculo(
            OrdenAtencion orden,
            Cliente cliente,
            String placa,
            String descripcionVehiculo,
            String modelo,
            String color,
            String tipoVehiculo
    ) {
        Vehiculo vehiculo = vehiculoRepository.findByPlacaIgnoreCase(placa)
                .orElseGet(() -> {
                    if (orden.getVehiculo() != null) {
                        return orden.getVehiculo();
                    }
                    return new Vehiculo();
                });

        vehiculo.setCliente(cliente);
        vehiculo.setPlaca(placa);
        vehiculo.setMarca(descripcionVehiculo);
        vehiculo.setModelo(modelo == null || modelo.isBlank() ? null : modelo);
        vehiculo.setColor(color == null || color.isBlank() ? null : color);
        vehiculo.setTipoVehiculo(tipoVehiculo == null || tipoVehiculo.isBlank() ? null : tipoVehiculo);

        return vehiculoRepository.save(vehiculo);
    }

    private Empleado resolverRecepcionista(OrdenAtencion orden) {
        if (orden.getRecepcionista() != null) {
            return orden.getRecepcionista();
        }

        if (sesionManager.getUsuarioActual() == null
                || sesionManager.getUsuarioActual().getEmpleado() == null) {
            throw new IllegalStateException("No hay un empleado asociado a la sesión actual.");
        }

        Integer idEmpleado = sesionManager.getUsuarioActual().getEmpleado().getIdEmpleado();

        return empleadoRepository.findById(idEmpleado)
                .orElseThrow(() -> new IllegalStateException("El empleado de la sesión ya no existe."));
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
            throw new IllegalArgumentException("Ingresa el nombre del cliente.");
        }
        if (nombreCliente.trim().length() > 150) {
            throw new IllegalArgumentException("El nombre del cliente no debe superar 150 caracteres.");
        }
        if (tipoDocumento == null || nroDocumento == null || nroDocumento.isBlank()) {
            throw new IllegalArgumentException("Completa el documento del cliente.");
        }

        if (!ValidationUtils.isValidDocumento(tipoDocumento.name(), nroDocumento.trim())) {
            throw new IllegalArgumentException("El número de documento no corresponde al tipo seleccionado.");
        }

        if (ValidationUtils.notEmpty(telefono) && !ValidationUtils.isValidTelefono(telefono.trim())) {
            throw new IllegalArgumentException("El teléfono debe contener 9 dígitos y empezar con 9.");
        }
        if (!ValidationUtils.notEmpty(placa)) {
            throw new IllegalArgumentException("Ingresa la placa del vehículo.");
        }
        if (placa.trim().length() > 10) {
            throw new IllegalArgumentException("La placa no debe superar 10 caracteres.");
        }
        if (!ValidationUtils.notEmpty(descripcionVehiculo)) {
            throw new IllegalArgumentException("Ingresa la marca o descripción del vehículo.");
        }
        if (descripcionVehiculo.trim().length() > 50) {
            throw new IllegalArgumentException("La descripción del vehículo no debe superar 50 caracteres.");
        }
        if (operario == null || operario.getIdEmpleado() == null) {
            throw new IllegalArgumentException("Selecciona un operario.");
        }
        if (servicios == null || servicios.isEmpty()) {
            throw new IllegalArgumentException("Selecciona al menos un servicio.");
        }
        if (observaciones != null && observaciones.trim().length() > 250) {
            throw new IllegalArgumentException("Las observaciones no deben superar 250 caracteres.");
        }
    }

    private boolean esDeHoy(LocalDateTime fechaHora, LocalDate hoy) {
        return fechaHora != null && fechaHora.toLocalDate().equals(hoy);
    }
}
