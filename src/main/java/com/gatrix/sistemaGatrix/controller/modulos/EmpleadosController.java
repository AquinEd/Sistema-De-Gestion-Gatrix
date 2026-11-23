package com.gatrix.sistemaGatrix.controller.modulos;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.concurrent.FxExecutor;
import com.gatrix.sistemaGatrix.util.concurrent.FxRequest;
import com.gatrix.sistemaGatrix.util.WindowUtil;

import com.gatrix.sistemaGatrix.controller.formularios.EmpleadoFormController;
import com.gatrix.sistemaGatrix.empleados.export.EmpleadosCsv;

import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.AtencionVista;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista;
import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Scope;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.HashSet;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
@Slf4j
public class EmpleadosController {

    private static final int TAMANO_PAGINA = 8;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", new Locale("es", "PE"));

    private final EmpleadoGestionService empleadoGestionService;
    private final AlertManager alertManager;
    private final FxExecutor executor;
    private FxRequest consulta, detalle, exportacion;
    private com.gatrix.sistemaGatrix.model.entity.Usuario identidadLista;
    private final java.util.concurrent.atomic.AtomicBoolean vistaVigente = new java.util.concurrent.atomic.AtomicBoolean(true);
    @FXML private Button btnExcel;
    @FXML private Button btnRefrescar;

    @FXML private TextField buscar;
    @FXML private ComboBox<String> filtroEstado;
    @FXML private TableView<EmpleadoVista> tabla;
    @FXML private TableColumn<EmpleadoVista, EmpleadoVista> colEmpleado, colAcciones;
    @FXML private TableColumn<EmpleadoVista, String> colCargo, colEstado, colAcceso;
    @FXML private Label mTotal, mActivos, mConCuenta, mSinCuenta;
    @FXML private Label lblResultados, lblRango, lblPagina;
    @FXML private Button btnAnterior, btnSiguiente, btnEditarSeleccionado;
    @FXML private Label detalleNombre, detalleCodigo, detalleCargo, detalleDni, detalleEstado;
    @FXML private Label detalleUsuario, detalleEstadoCuenta, detalleAcceso;
    @FXML private VBox listaAtenciones;
    @FXML private GridPane empMain;
    @FXML private VBox empTableCard, empDetailCard;

    private List<EmpleadoVista> todos = List.of();
    private List<EmpleadoVista> filtrados = List.of();
    private int pagina = 0;

    // Cada consulta de atenciones se reutiliza hasta que se refresquen los datos.
    private final Map<Integer, List<AtencionVista>> cacheAtenciones = new HashMap<>();
    // Estado de UI por apertura; no repetir un cambio de estado hasta consultar su resultado.
    private final Set<Integer> estadosPorVerificar = new HashSet<>();

    // Evita que TableView haga consultas JPA al reconstruirse por búsqueda o paginación.
    private boolean actualizandoTabla = false;
    private boolean restableciendoFiltros = false;

    @FXML
    public void initialize() {
        consulta = new FxRequest(executor);
        btnRefrescar.textProperty().bind(javafx.beans.binding.Bindings.when(consulta.busyProperty()).then("Cargando…").otherwise("Refrescar"));
        detalle = new FxRequest(executor);
        exportacion = new FxRequest(executor);
        btnExcel.disableProperty().bind(exportacion.busyProperty().or(consulta.busyProperty()));
        btnExcel.textProperty().bind(javafx.beans.binding.Bindings.when(exportacion.busyProperty()).then("Generando…").otherwise("Excel XLSX"));
        WindowUtil.onDiscard(empMain, () -> { vistaVigente.set(false); consulta.close(); detalle.close(); exportacion.close(); });
        filtroEstado.getItems().setAll("Todos", "Activos", "Inactivos", "Con usuario", "Sin usuario");
        filtroEstado.setValue("Todos");
        empMain.widthProperty().addListener((o, anterior, actual) -> distribuirPaneles(actual.doubleValue()));

        colEmpleado.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue()));
        colCargo.setCellValueFactory(d -> new SimpleStringProperty(formatearCargo(d.getValue())));
        colEstado.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().activo() ? "Activo" : "Inactivo"));
        colAcceso.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().tieneCuenta() ? d.getValue().nombreUsuario() : "Sin usuario"));
        colAcciones.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue()));

        crearCeldas();
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tabla.getSelectionModel().selectedItemProperty().addListener((o, anterior, actual) -> {
            if (!actualizandoTabla) {
                mostrarDetalle(actual, true);
            }
        });
        buscar.textProperty().addListener((o, anterior, actual) -> aplicarFiltros());
        filtroEstado.valueProperty().addListener((o, anterior, actual) -> aplicarFiltros());

        actualizar();
    }

    private void distribuirPaneles(double ancho) {
        boolean apilados = ancho < 900;
        GridPane.setColumnSpan(empTableCard, apilados ? 2 : 1);
        GridPane.setColumnIndex(empDetailCard, apilados ? 0 : 1);
        GridPane.setRowIndex(empDetailCard, apilados ? 1 : 0);
        GridPane.setColumnSpan(empDetailCard, apilados ? 2 : 1);
    }

    private void crearCeldas() {
        colEmpleado.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(EmpleadoVista e, boolean empty) {
                super.updateItem(e, empty);
                if (empty || e == null) {
                    setGraphic(null);
                    return;
                }
                Label avatar = new Label(iniciales(e));
                avatar.getStyleClass().add("emp-avatar-sm");
                Label nombre = new Label(e.nombreCompleto());
                nombre.getStyleClass().add("emp-cell-name");
                Label codigo = new Label(e.codigo() + "  ·  " + e.dni());
                codigo.getStyleClass().add("emp-cell-caption");
                VBox textos = new VBox(2, nombre, codigo);
                setGraphic(new HBox(9, avatar, textos));
            }
        });
        colEstado.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String valor, boolean empty) {
                super.updateItem(valor, empty);
                if (empty || valor == null) {
                    setGraphic(null);
                    return;
                }
                Label etiqueta = new Label("● " + valor);
                etiqueta.getStyleClass().addAll("emp-pill", "Activo".equals(valor) ? "emp-pill-green" : "emp-pill-gray");
                setGraphic(etiqueta);
            }
        });
        colAcceso.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String valor, boolean empty) {
                super.updateItem(valor, empty);
                if (empty || valor == null) {
                    setGraphic(null);
                    return;
                }
                EmpleadoVista empleado = getTableRow() == null ? null : getTableRow().getItem();
                Label nombre = new Label(valor);
                nombre.getStyleClass().add(empleado != null && empleado.tieneCuenta()
                        ? "emp-account-name" : "emp-cell-caption");
                if (empleado != null && empleado.tieneCuenta()) {
                    Label estado = new Label(empleado.usuarioActivo() ? "Habilitado" : "Deshabilitado");
                    estado.getStyleClass().add("emp-cell-caption");
                    setGraphic(new VBox(2, nombre, estado));
                } else {
                    setGraphic(nombre);
                }
            }
        });
        colAcciones.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(EmpleadoVista empleado, boolean empty) {
                super.updateItem(empleado, empty);
                if (empty || empleado == null) {
                    setGraphic(null);
                    return;
                }
                Button editar = new Button("✎");
                editar.getStyleClass().add("emp-mini-btn");
                editar.setTooltip(new Tooltip("Editar empleado"));
                editar.setOnAction(ev -> editarEmpleado(empleado));

                Button ver = new Button("◉");
                ver.getStyleClass().add("emp-mini-btn");
                ver.setTooltip(new Tooltip("Ver detalles"));
                ver.setOnAction(ev -> tabla.getSelectionModel().select(empleado));

                MenuItem alternar = new MenuItem(empleado.activo() ? "Desactivar empleado" : "Activar empleado");
                alternar.setOnAction(ev -> cambiarEstado(empleado));
                MenuButton menu = new MenuButton("···", null, alternar);
                menu.getStyleClass().add("emp-mini-btn");
                HBox acciones = new HBox(3, editar, ver, menu);
                acciones.setAlignment(Pos.CENTER_LEFT);
                setGraphic(acciones);
            }
        });
    }

    public void actualizar() {
        lblResultados.setText("Cargando empleados…");
        detalle.discard();
        var servicio = empleadoGestionService;
        var identidadConsulta = executor.identidadActual();
        consulta.read(servicio::listarEmpleados, resultado -> { identidadLista = identidadConsulta; presentar(resultado); }, e -> {
            if (Navigator.tratarAutorizacion(e)) { presentar(List.of()); return; }
            lblResultados.setText("No se pudieron cargar los empleados. Usa Refrescar.");
            mostrarAlerta("No se pudo actualizar Empleados", ErroresSeguros.mensaje(e, "No se pudo consultar la información. Usa Refrescar para volver a cargarla."));
        });
    }

    private void presentar(List<EmpleadoVista> resultado) {
        Integer idSeleccionado = tabla.getSelectionModel().getSelectedItem() == null
                ? null : tabla.getSelectionModel().getSelectedItem().idEmpleado();

        // Único refresco de la lista al abrir, guardar, cambiar estado o pulsar Refrescar.
        todos = resultado;
        estadosPorVerificar.clear();
        cacheAtenciones.clear();

        mTotal.setText(String.valueOf(todos.size()));
        mActivos.setText(String.valueOf(todos.stream().filter(EmpleadoVista::activo).count()));
        mConCuenta.setText(String.valueOf(todos.stream().filter(EmpleadoVista::tieneCuenta).count()));
        mSinCuenta.setText(String.valueOf(todos.stream().filter(e -> !e.tieneCuenta()).count()));

        aplicarFiltros(idSeleccionado);

        if (idSeleccionado == null && !tabla.getItems().isEmpty()) {
            seleccionarSinConsulta(tabla.getItems().get(0));
        }
        // Se consulta una vez para la ficha activa, no durante el filtrado.
        mostrarDetalle(tabla.getSelectionModel().getSelectedItem(), true);
    }

    private void aplicarFiltros() {
        if (!restableciendoFiltros) aplicarFiltros(null);
    }

    private void aplicarFiltros(Integer idSeleccionado) {
        String texto = buscar.getText() == null ? "" : buscar.getText().trim().toLowerCase(Locale.ROOT);
        String estado = filtroEstado.getValue();
        filtrados = todos.stream().filter(e -> {
            String combinado = (e.nombreCompleto() + " " + e.dni() + " " + e.codigo() + " "
                    + (e.nombreUsuario() == null ? "" : e.nombreUsuario())).toLowerCase(Locale.ROOT);
            if (!combinado.contains(texto)) {
                return false;
            }
            return switch (estado == null ? "Todos" : estado) {
                case "Activos" -> e.activo();
                case "Inactivos" -> !e.activo();
                case "Con usuario" -> e.tieneCuenta();
                case "Sin usuario" -> !e.tieneCuenta();
                default -> true;
            };
        }).toList();
        pagina = 0;
        // Recupera la página antes de reconstruir la tabla una única vez.
        if (idSeleccionado != null) {
            for (int i = 0; i < filtrados.size(); i++) {
                if (idSeleccionado.equals(filtrados.get(i).idEmpleado())) {
                    pagina = i / TAMANO_PAGINA;
                    break;
                }
            }
        }
        lblResultados.setText(filtrados.size() + " registros");
        mostrarPagina();
    }

    private void mostrarPagina() {
        int paginas = Math.max(1, (filtrados.size() + TAMANO_PAGINA - 1) / TAMANO_PAGINA);
        pagina = Math.min(Math.max(0, pagina), paginas - 1);
        int desde = pagina * TAMANO_PAGINA;
        int hasta = Math.min(filtrados.size(), desde + TAMANO_PAGINA);

        Integer idSeleccionado = tabla.getSelectionModel().getSelectedItem() == null
                ? null : tabla.getSelectionModel().getSelectedItem().idEmpleado();
        List<EmpleadoVista> itemsPagina = filtrados.subList(desde, hasta);

        actualizandoTabla = true;
        try {
            var orden = new ArrayList<>(tabla.getSortOrder());
            tabla.setItems(FXCollections.observableArrayList(itemsPagina));
            tabla.getSortOrder().setAll(orden);
            if (idSeleccionado != null) {
                itemsPagina.stream()
                        .filter(e -> idSeleccionado.equals(e.idEmpleado()))
                        .findFirst()
                        .ifPresent(e -> tabla.getSelectionModel().select(e));
            }
        } finally {
            actualizandoTabla = false;
        }

        lblPagina.setText((pagina + 1) + " / " + paginas);
        lblRango.setText(filtrados.isEmpty() ? "Sin empleados" :
                "Mostrando " + (desde + 1) + "–" + hasta + " de " + filtrados.size() + " empleados");
        btnAnterior.setDisable(pagina == 0);
        btnSiguiente.setDisable(pagina >= paginas - 1);

        // Solo presenta los datos ya cargados; no llama al repositorio.
        mostrarDetalle(tabla.getSelectionModel().getSelectedItem(), false);
    }

    private void seleccionarSinConsulta(EmpleadoVista empleado) {
        actualizandoTabla = true;
        try {
            tabla.getSelectionModel().select(empleado);
        } finally {
            actualizandoTabla = false;
        }
    }

    @FXML private void anterior() {
        if (pagina > 0) {
            pagina--;
            mostrarPagina();
        }
    }

    @FXML private void siguiente() {
        if ((pagina + 1) * TAMANO_PAGINA < filtrados.size()) {
            pagina++;
            mostrarPagina();
        }
    }

    @FXML private void limpiar() {
        restableciendoFiltros = true;
        try {
            buscar.clear();
            filtroEstado.setValue("Todos");
        } finally {
            restableciendoFiltros = false;
        }
        aplicarFiltros();
    }

    @FXML private void refrescar() {
        try {
            actualizar();
        } catch (RuntimeException ex) {
            if (Navigator.tratarAutorizacion(ex)) {
                todos = List.of();
                cacheAtenciones.clear();
                mTotal.setText("0");
                mActivos.setText("0");
                mConCuenta.setText("0");
                mSinCuenta.setText("0");
                aplicarFiltros();
                return;
            }
            mostrarAlerta("No se pudo refrescar empleados", "No se pudieron actualizar los datos. Inténtalo de nuevo.");
        }
    }

    @FXML private void nuevoEmpleado() {
        DialogManager.show("/views/formularios/empleado-form.fxml", c ->
                ((EmpleadoFormController) c).configure(null, this::actualizar));
    }

    @FXML private void editarSeleccionado() {
        EmpleadoVista seleccionado = tabla.getSelectionModel().getSelectedItem();
        if (seleccionado != null) {
            editarEmpleado(seleccionado);
        }
    }

    private void editarEmpleado(EmpleadoVista empleado) {
        DialogManager.show("/views/formularios/empleado-form.fxml", c ->
                ((EmpleadoFormController) c).configure(empleado, this::actualizar));
    }

    private void cambiarEstado(EmpleadoVista empleado) {
        if (estadosPorVerificar.contains(empleado.idEmpleado())) {
            mostrarAlerta("Cambio sin confirmar", "Usa Refrescar para verificar el estado del empleado antes de repetir la operación.");
            return;
        }
        String titulo = (empleado.activo() ? "Desactivar" : "Activar") + " empleado";
        String mensaje = (empleado.activo() ? "Desactivar" : "Activar") + " a "
                + empleado.nombreCompleto() + "?\n\n"
                + (empleado.activo()
                ? "Al desactivar a este empleado también se bloqueará su cuenta de acceso, si la tiene."
                : "El empleado se activará. Una cuenta deshabilitada debe habilitarse por separado.");

        if (!alertManager.confirmar(tabla.getScene().getWindow(), titulo, mensaje)) {
            return;
        }
        boolean confirmado = false;
        try {
            empleadoGestionService.cambiarEstado(empleado.idEmpleado());
            confirmado = true;
            actualizar();
        } catch (RuntimeException ex) {
            if (Navigator.tratarAutorizacion(ex)) return;
            ErroresSeguros.registrar("cambiar-estado-empleado", ex);
            if (confirmado) {
                alertManager.advertencia(tabla.getScene().getWindow(), "Estado guardado",
                        "El estado se guardó, pero no se pudo actualizar Empleados. Usa Refrescar.");
            } else {
                if (!ErroresSeguros.rechazoConfirmado(ex)) {
                    estadosPorVerificar.add(empleado.idEmpleado());
                    consulta.discard(); // Una lectura iniciada antes del fallo no verifica su resultado.
                }
                mostrarAlerta("No se pudo cambiar el estado", ErroresSeguros.escritura(ex, "el cambio de estado"));
            }
        }
    }

    private void mostrarDetalle(EmpleadoVista empleado, boolean permitirConsulta) {
        detalle.discard();
        boolean vacio = empleado == null;
        btnEditarSeleccionado.setDisable(vacio);
        detalleNombre.setText(vacio ? "Selecciona un empleado" : empleado.nombreCompleto());
        detalleCodigo.setText(vacio ? "" : empleado.codigo());
        detalleCargo.setText(vacio ? "—" : formatearCargo(empleado));
        detalleDni.setText(vacio ? "—" : empleado.dni());
        detalleEstado.setText(vacio ? "—" : empleado.activo() ? "● Activo" : "● Inactivo");
        detalleUsuario.setText(vacio ? "—" : empleado.tieneCuenta() ? empleado.nombreUsuario() : "Sin usuario");
        detalleEstadoCuenta.setText(vacio ? "—" : !empleado.tieneCuenta() ? "Sin cuenta"
                : empleado.usuarioActivo() ? "● Habilitada" : "● Deshabilitada");
        detalleAcceso.setText(vacio ? "—" : empleado.ultimoAcceso() == null
                ? "Sin accesos registrados" : empleado.ultimoAcceso().format(FECHA));
        listaAtenciones.getChildren().clear();
        if (vacio) {
            listaAtenciones.getChildren().add(etiquetaInfo("Selecciona un empleado para ver sus atenciones."));
            return;
        }
        List<AtencionVista> atenciones = cacheAtenciones.get(empleado.idEmpleado());
        if (atenciones == null && permitirConsulta) {
            listaAtenciones.getChildren().add(etiquetaInfo("Cargando atenciones…"));
            var servicio = empleadoGestionService;
            int id = empleado.idEmpleado();
            detalle.read(() -> servicio.ultimasAtenciones(id), resultado -> {
                var seleccionado = tabla.getSelectionModel().getSelectedItem();
                if (seleccionado == null || seleccionado.idEmpleado() != id) return;
                cacheAtenciones.put(id, resultado);
                listaAtenciones.getChildren().clear();
                pintarAtenciones(resultado);
            }, e -> {
                listaAtenciones.getChildren().clear();
                if (!Navigator.tratarAutorizacion(e))
                    listaAtenciones.getChildren().add(etiquetaInfo("No se pudieron consultar las atenciones."));
            });
            return;
        }
        if (atenciones == null) {
            listaAtenciones.getChildren().add(etiquetaInfo(
                    "Selecciona este empleado para consultar sus atenciones."));
            return;
        }
        pintarAtenciones(atenciones);
    }

    private void pintarAtenciones(List<AtencionVista> atenciones) {
        if (atenciones.isEmpty()) {
            listaAtenciones.getChildren().add(etiquetaInfo("No hay atenciones registradas."));
            return;
        }
        for (AtencionVista atencion : atenciones) {
            Label nombre = new Label(atencion.cliente());
            nombre.getStyleClass().add("emp-detail-client-name");
            String momento = atencion.fecha() == null ? "" : atencion.fecha().format(FECHA);
            Label subtitulo = new Label("Orden #" + atencion.idOrden() + " · " + momento);
            subtitulo.getStyleClass().add("emp-cell-caption");
            VBox textos = new VBox(3, nombre, subtitulo);
            textos.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(textos, Priority.ALWAYS);
            Label estado = new Label(atencion.estado().replace('_', ' '));
            estado.getStyleClass().add("emp-client-state");
            HBox fila = new HBox(8, textos, estado);
            fila.setAlignment(Pos.CENTER_LEFT);
            fila.getStyleClass().add("emp-client-row");
            listaAtenciones.getChildren().add(fila);
        }
    }

    @FXML private void exportarExcel() {
        if (exportacion.isBusy() || consulta.isBusy() || !vistaVigente.get()) return;
        var datos = List.copyOf(filtrados);
        var actor = identidadLista;
        FileChooser selector = new FileChooser();
        selector.setTitle("Exportar empleados a Excel");
        selector.setInitialFileName("gatrix-empleados.xlsx");
        selector.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel XLSX", "*.xlsx"));
        File archivo = selector.showSaveDialog(tabla.getScene().getWindow());
        if (archivo == null) return;
        var destino = archivo.toPath();
        boolean reemplazar = Files.exists(destino);
        if (reemplazar && !alertManager.confirmar(tabla.getScene().getWindow(), "Reemplazar archivo",
                "El archivo ya existe. ¿Deseas reemplazarlo por la exportación terminada?")) return;
        var servicio = empleadoGestionService;
        var vigente = vistaVigente;
        exportacion.read(() -> { servicio.exportarXlsx(datos, destino, reemplazar, actor, vigente::get); return true; },
                ok -> alertManager.informacion(tabla.getScene().getWindow(), "Exportación terminada", "Se guardó el archivo Excel de empleados."),
                error -> {
                    if (Navigator.tratarAutorizacion(error) || error instanceof java.util.concurrent.CancellationException) return;
                    mostrarAlerta("Error al exportar", "No se pudo guardar el archivo Excel. Comprueba el destino y vuelve a intentarlo.");
                });
    }

    @FXML private void exportar() {
        FileChooser selector = new FileChooser();
        selector.setTitle("Exportar empleados");
        selector.setInitialFileName("gatrix-empleados.csv");
        selector.getExtensionFilters().add(new FileChooser.ExtensionFilter("Archivo CSV", "*.csv"));
        File archivo = selector.showSaveDialog(tabla.getScene().getWindow());
        if (archivo == null) {
            return;
        }
        try {
            Files.writeString(archivo.toPath(), EmpleadosCsv.serializar(filtrados), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            // No registrar ruta, mensaje de excepción ni contenido: pueden contener datos personales.
            ErroresSeguros.registrar("Fallo al exportar CSV de empleados", ex);
            mostrarAlerta("Error al exportar", "No se pudo guardar el archivo CSV.");
        }
    }

    private Label etiquetaInfo(String mensaje) {
        Label texto = new Label(mensaje);
        texto.getStyleClass().add("emp-cell-caption");
        texto.setWrapText(true);
        return texto;
    }

    private String iniciales(EmpleadoVista e) {
        String n = e.nombres().substring(0, 1);
        String a = e.apellidos().substring(0, 1);
        return (n + a).toUpperCase(Locale.ROOT);
    }

    private String formatearCargo(EmpleadoVista e) {
        return switch (e.cargo()) {
            case ADMINISTRADOR -> "Administración";
            case RECEPCIONISTA -> "Recepción";
            case OPERARIO -> "Operaciones";
        };
    }

    private void mostrarAlerta(String titulo, String mensaje) {
        alertManager.error(tabla.getScene().getWindow(), titulo, mensaje);
    }
}
