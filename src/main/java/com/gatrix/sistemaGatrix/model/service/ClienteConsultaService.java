package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.repository.ClienteRepository;
import com.gatrix.sistemaGatrix.model.repository.VehiculoRepository;
import com.gatrix.sistemaGatrix.security.AccesoService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ClienteConsultaService {
    public static final int TAMANO = 15;
    private final AccesoService acceso;
    private final ClienteRepository clientes;
    private final VehiculoRepository vehiculos;

    public record Ficha(ClienteDetalle cliente, List<VehiculoResumen> vehiculos) {
        public Ficha { vehiculos = List.copyOf(vehiculos); }
    }

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Page<ClienteResumen> buscar(String texto, int pagina) {
        acceso.verificarAcceso(AccesoService.Modulo.CLIENTES_VEHICULOS);
        String documento = texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
        String nombre = documento.replaceAll("\\s+", " ");
        var resultado = clientes.consultarPagina(patron(nombre), patron(documento), PageRequest.of(Math.max(0, pagina), TAMANO));
        int ultima = Math.max(0, resultado.getTotalPages() - 1);
        if (resultado.getNumber() > ultima)
            return clientes.consultarPagina(patron(nombre), patron(documento), PageRequest.of(ultima, TAMANO));
        return resultado;
    }

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Ficha detalle(Integer id) {
        acceso.verificarAcceso(AccesoService.Modulo.CLIENTES_VEHICULOS);
        if (id == null || id <= 0) throw new IllegalArgumentException("Selecciona un cliente válido.");
        var cliente = clientes.consultarDetalle(id)
                .orElseThrow(() -> new NoSuchElementException("El cliente ya no está disponible."));
        return new Ficha(cliente, vehiculos.consultarPorCliente(id));
    }

    private static String patron(String texto) {
        if (texto.isEmpty()) return "%";
        return "%" + texto.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
