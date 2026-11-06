package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import javafx.fxml.FXML;

/** Controlador exclusivo de pruebas: provoca la consulta protegida durante la carga del FXML. */
public class FalloInitializeController {
    private final ProductoService productos;

    public FalloInitializeController(ProductoService productos) {
        this.productos = productos;
    }

    @FXML
    public void initialize() {
        productos.listarMovimientos(Producto.builder().idProducto(7).build());
    }
}
