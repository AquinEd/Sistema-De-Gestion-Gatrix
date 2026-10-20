package com.gatrix.sistemaGatrix.controller.nuevos;

import com.gatrix.sistemaGatrix.model.service.AtencionService;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.Navigator;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DashboardController {
    private final AtencionService atencionService;
    private final ProductoService productoService;
    private final PagoService pagoService;

    @FXML private Label servicios,productos,ingresos, programadas;

    @FXML public void initialize(){
        servicios.setText(String.valueOf(atencionService.contarServiciosHoy()));
        productos.setText(String.valueOf(productoService.contarProductosBajoStock()));
        ingresos.setText(String.format("S/ %.2f",pagoService.totalIngresosHoy()));
        programadas.setText(String.valueOf(atencionService.contarOrdenesProgramadasHoy()));
    }

    @FXML private void abrirAtencion(){
        Navigator.showModule("/views/nuevas/modulos/atencion.fxml");
    }

    @FXML private void abrirAlmacen(){
        Navigator.showModule("/views/nuevas/modulos/almacen.fxml");
    }

    @FXML private void abrirFinanzas(){
        Navigator.showModule("/views/nuevas/modulos/finanzas.fxml");
    }
}
