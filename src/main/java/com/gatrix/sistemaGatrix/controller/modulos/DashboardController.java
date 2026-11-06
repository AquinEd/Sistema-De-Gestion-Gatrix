package com.gatrix.sistemaGatrix.controller.modulos;

import com.gatrix.sistemaGatrix.model.service.AtencionService;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.security.AccesoDenegadoException;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DashboardController {
    private final AtencionService atencionService;
    private final ProductoService productoService;
    private final PagoService pagoService;
    private final AlertManager alertManager;

    @FXML private Label servicios,productos,ingresos, programadas;

    @FXML public void initialize(){
        actualizar();
    }

    public void actualizar() {
        limpiarIndicadores();
        try {
            long serviciosHoy = atencionService.contarServiciosHoy();
            long bajoStock = productoService.contarProductosBajoStock();
            var ingresosHoy = pagoService.totalIngresosHoy();
            long programadasHoy = atencionService.contarOrdenesProgramadasHoy();
            servicios.setText(String.valueOf(serviciosHoy));
            productos.setText(String.valueOf(bajoStock));
            ingresos.setText(String.format("S/ %.2f", ingresosHoy));
            programadas.setText(String.valueOf(programadasHoy));
        } catch (AccesoDenegadoException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            alertManager.advertencia(Navigator.stage(), "Acceso restringido", e.getMessage());
        } catch (RuntimeException e) {
            limpiarIndicadores();
            if (Navigator.tratarAutorizacion(e)) return;
            log.error("No se pudieron consultar los indicadores de Dashboard", e);
            alertManager.error(Navigator.stage(), "No se pudo actualizar Dashboard",
                    "No fue posible consultar los indicadores. Inténtalo de nuevo.");
        }
    }

    private void limpiarIndicadores() {
        servicios.setText("—");
        productos.setText("—");
        ingresos.setText("—");
        programadas.setText("—");
    }

    @FXML private void abrirAtencion(){
        Navigator.showModule("/views/modulos/atencion.fxml");
    }

    @FXML private void abrirAlmacen(){
        Navigator.showModule("/views/modulos/almacen.fxml");
    }

    @FXML private void abrirFinanzas(){
        Navigator.showModule("/views/modulos/finanzas.fxml");
    }
}
