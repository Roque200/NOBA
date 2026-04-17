package com.noba.ui;

import com.noba.model.FraccionResultado;
import com.noba.model.NobaAlgorithm;
import com.noba.model.NobaTask;
import com.noba.util.MatFileReader;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Ventana principal del Método NOBA — traducción de NOBAWindow (PyQt5) a JavaFX.
 */
public class NobaWindow {

    // ─── Estado ──────────────────────────────────────────────────────────────
    private int[][] matriz24 = null;
    private int[]   disenoActual = null;
    private List<FraccionResultado> resultadosCompletos = List.of();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "noba-worker");
        t.setDaemon(true);
        return t;
    });

    // ─── Controles de UI ─────────────────────────────────────────────────────
    private Stage primaryStage;
    private TextField entryDiseno;
    private Button   btnCalcular;
    private Button   btnVer;
    private Label    lblMatriz;
    private TableView<FraccionResultado> tabla;
    private TextArea txtFraccion;
    private Label    statusBar;

    // ─── Construcción ─────────────────────────────────────────────────────────

    public VBox buildRoot(Stage stage) {
        this.primaryStage = stage;

        VBox root = new VBox(10);
        root.setPadding(new Insets(16, 16, 4, 16));
        root.setStyle("-fx-background-color: #1a1d23;");

        root.getChildren().addAll(
            buildHeader(),
            buildSeparator(),
            buildTopPanel(),
            buildSplitter(),
            buildStatusBar()
        );

        intentarCargaAuto();
        return root;
    }

    // ─── Cabecera ─────────────────────────────────────────────────────────────

    private VBox buildHeader() {
        Label title = new Label("MÉTODO NOBA");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 20));
        title.setTextFill(Color.web("#5b8dee"));
        title.setStyle("-fx-letter-spacing: 3px;");

        Label sub = new Label("Generador de fracciones balanceadas semi-ortogonales para diseños factoriales de niveles mixtos");
        sub.setTextFill(Color.web("#6a7290"));
        sub.setFont(Font.font(11));

        VBox box = new VBox(2, title, sub);
        return box;
    }

    private Separator buildSeparator() {
        Separator sep = new Separator();
        sep.setStyle("-fx-background-color: #2e3447;");
        return sep;
    }

    // ─── Panel superior ───────────────────────────────────────────────────────

    private HBox buildTopPanel() {
        HBox top = new HBox(10);
        top.getChildren().addAll(buildGrupoDiseno(), buildGrupoMatriz());
        HBox.setHgrow(buildGrupoDiseno(), Priority.ALWAYS);
        return top;
    }

    private VBox buildGrupoDiseno() {
        VBox grp = styledGroupBox("DISEÑO FACTORIAL");

        entryDiseno = new TextField();
        entryDiseno.setPromptText("Ej: 4 3 2 2");
        entryDiseno.setStyle(
            "-fx-background-color: #242835;" +
            "-fx-border-color: #3a4060;" +
            "-fx-border-radius: 5;" +
            "-fx-background-radius: 5;" +
            "-fx-text-fill: #e0e4ef;" +
            "-fx-font-size: 14px;" +
            "-fx-font-family: 'Courier New';" +
            "-fx-padding: 8 12 8 12;"
        );
        entryDiseno.setOnAction(e -> calcular());

        btnCalcular = styledButton("⚙  Calcular Fracciones", "#2e5de4", "#4070f5", "#1e4bc5");
        btnCalcular.setMinWidth(200);
        btnCalcular.setOnAction(e -> calcular());

        HBox row = new HBox(8, entryDiseno, btnCalcular);
        HBox.setHgrow(entryDiseno, Priority.ALWAYS);

        Label hint = new Label("Ingrese los niveles de mayor a menor separados por espacios. Ej: 4 3 2 2");
        hint.setTextFill(Color.web("#6a7290"));
        hint.setFont(Font.font(10));
        hint.setStyle("-fx-font-style: italic;");

        grp.getChildren().addAll(row, hint);
        HBox.setHgrow(grp, Priority.ALWAYS);
        return grp;
    }

    private VBox buildGrupoMatriz() {
        VBox grp = styledGroupBox("MATRIZ24POR24");

        lblMatriz = new Label("⚠  No cargada");
        lblMatriz.setStyle(
            "-fx-background-color: #3a2010;" +
            "-fx-text-fill: #f09050;" +
            "-fx-padding: 3 8 3 8;" +
            "-fx-background-radius: 3;" +
            "-fx-font-size: 10px;"
        );

        Button btnCargar = styledButton("📂  Cargar .mat", "#1e3a6e", "#254a88", "#1e3a6e");
        btnCargar.setFont(Font.font(11));
        btnCargar.setOnAction(e -> cargarMatriz());

        grp.getChildren().addAll(lblMatriz, btnCargar);
        grp.setMinWidth(200);
        return grp;
    }

    // ─── Splitter (tabla + fracción) ──────────────────────────────────────────

    private SplitPane buildSplitter() {
        SplitPane split = new SplitPane();
        split.setOrientation(javafx.geometry.Orientation.VERTICAL);
        split.getItems().addAll(buildPanelTabla(), buildPanelFraccion());
        split.setDividerPositions(0.55);
        split.setStyle("-fx-background-color: #1a1d23; -fx-padding: 0;");
        VBox.setVgrow(split, Priority.ALWAYS);
        return split;
    }

    @SuppressWarnings("unchecked")
    private VBox buildPanelTabla() {
        VBox grp = styledGroupBox("FRACCIONES VÁLIDAS  (VIF ≤ 5)");
        VBox.setVgrow(grp, Priority.ALWAYS);

        tabla = new TableView<>();
        tabla.setStyle(
            "-fx-background-color: #1e2130;" +
            "-fx-table-cell-border-color: #2a2f40;" +
            "-fx-border-color: #2e3447;" +
            "-fx-border-radius: 4;" +
            "-fx-font-size: 12px;"
        );
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tabla.setSelectionModel(tabla.getSelectionModel());
        tabla.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);

        // Columna: Tamaño
        TableColumn<FraccionResultado, String> colTam = new TableColumn<>("Tamaño");
        colTam.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().tamano)));
        styleColumn(colTam);

        // Columna: VIF
        TableColumn<FraccionResultado, String> colVif = new TableColumn<>("VIF promedio");
        colVif.setCellValueFactory(d -> {
            double v = d.getValue().vif;
            return new SimpleStringProperty(Double.isInfinite(v) ? "∞" : String.format("%.4f", v));
        });
        styleColumn(colVif);

        // Columna: GBM
        TableColumn<FraccionResultado, String> colGbm = new TableColumn<>("GBM balance");
        colGbm.setCellValueFactory(d -> new SimpleStringProperty(String.format("%.4f", d.getValue().gbm)));
        styleColumn(colGbm);

        // Columna: J2
        TableColumn<FraccionResultado, String> colJ2 = new TableColumn<>("J2 ortogonalidad");
        colJ2.setCellValueFactory(d -> new SimpleStringProperty(String.format("%.4f", d.getValue().j2)));
        styleColumn(colJ2);

        // Columna: Estado
        TableColumn<FraccionResultado, String> colEst = new TableColumn<>("Estado");
        colEst.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().esValida() ? "✔ Válida" : "✗ VIF > 5"));
        colEst.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    setAlignment(Pos.CENTER);
                    boolean ok = item.startsWith("✔");
                    setStyle("-fx-text-fill: " + (ok ? "#a8e6a8" : "#e87070") + ";");
                }
            }
        });

        tabla.getColumns().addAll(colTam, colVif, colGbm, colJ2, colEst);

        // Filas con coloreado alterno
        tabla.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(FraccionResultado item, boolean empty) {
                super.updateItem(item, empty);
                if (item == null || empty) {
                    setStyle("-fx-background-color: transparent;");
                } else if (isSelected()) {
                    setStyle("-fx-background-color: #2e5de4;");
                } else {
                    boolean alt = getIndex() % 2 == 1;
                    setStyle("-fx-background-color: " + (alt ? "#1c1f2a" : "#1e2130") + ";");
                    if (!item.esValida()) setOpacity(0.55);
                    else setOpacity(1.0);
                }
            }
        });

        VBox.setVgrow(tabla, Priority.ALWAYS);

        btnVer = styledButton("👁  Ver Fracción Seleccionada", "#1a5e3a", "#23794b", "#1a5e3a");
        btnVer.setDisable(true);
        btnVer.setOnAction(e -> verFraccion());

        HBox rowBtn = new HBox(btnVer);
        grp.getChildren().addAll(tabla, rowBtn);
        VBox.setVgrow(tabla, Priority.ALWAYS);
        return grp;
    }

    private VBox buildPanelFraccion() {
        VBox grp = styledGroupBox("FRACCIÓN GENERADA");
        VBox.setVgrow(grp, Priority.ALWAYS);

        txtFraccion = new TextArea();
        txtFraccion.setEditable(false);
        txtFraccion.setPromptText("Seleccione una fila de la tabla y presione 'Ver Fracción Seleccionada'...");
        txtFraccion.setStyle(
            "-fx-background-color: #13151c;" +
            "-fx-border-color: #2e3447;" +
            "-fx-border-radius: 4;" +
            "-fx-text-fill: #a8d8a8;" +
            "-fx-font-family: 'Courier New';" +
            "-fx-font-size: 11px;" +
            "-fx-padding: 8;"
        );
        VBox.setVgrow(txtFraccion, Priority.ALWAYS);
        grp.getChildren().add(txtFraccion);
        return grp;
    }

    // ─── Status bar ───────────────────────────────────────────────────────────

    private HBox buildStatusBar() {
        statusBar = new Label("Listo.  Cargue MATRIZ24POR24.mat e ingrese un diseño factorial.");
        statusBar.setTextFill(Color.web("#6a7290"));
        statusBar.setFont(Font.font(10));
        statusBar.setPadding(new Insets(4, 0, 2, 0));
        HBox bar = new HBox(statusBar);
        bar.setStyle("-fx-background-color: #13151c; -fx-padding: 4 8 4 8;");
        return bar;
    }

    // ─── Carga de matriz ──────────────────────────────────────────────────────

    private void intentarCargaAuto() {
        String dir = System.getProperty("user.dir");
        String[] candidatos = {
            dir + File.separator + "MATRIZ24POR24.mat",
            "MATRIZ24POR24.mat"
        };
        for (String ruta : candidatos) {
            File f = new File(ruta);
            if (f.isFile() && f.length() > 0) {
                cargarDesde(ruta);
                return;
            }
        }
    }

    private void cargarMatriz() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Abrir MATRIZ24POR24.mat");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("MATLAB Files", "*.mat"));
        File file = fc.showOpenDialog(primaryStage);
        if (file != null) cargarDesde(file.getAbsolutePath());
    }

    private void cargarDesde(String ruta) {
        try {
            int[][] m = MatFileReader.read(ruta);
            this.matriz24 = m;
            int filas = m.length;
            int cols  = m[0].length;
            String nombre = new File(ruta).getName();
            lblMatriz.setText("✔  " + nombre + "  [" + filas + "×" + cols + "]");
            lblMatriz.setStyle(
                "-fx-background-color: #0d2a1a;" +
                "-fx-text-fill: #4ec94e;" +
                "-fx-padding: 3 8 3 8;" +
                "-fx-background-radius: 3;" +
                "-fx-font-size: 10px;"
            );
            setStatus("Matriz cargada: " + ruta + "  (" + filas + "×" + cols + ")");
        } catch (Exception e) {
            alert(Alert.AlertType.ERROR, "Error al cargar", e.getMessage());
        }
    }

    // ─── Cálculo ──────────────────────────────────────────────────────────────

    private void calcular() {
        if (matriz24 == null) {
            alert(Alert.AlertType.WARNING, "Matriz no cargada",
                "Primero cargue el archivo MATRIZ24POR24.mat usando el botón '📂 Cargar .mat'.");
            return;
        }

        String texto = entryDiseno.getText().trim();
        if (texto.isEmpty()) {
            alert(Alert.AlertType.WARNING, "Sin diseño", "Ingrese el diseño factorial.");
            return;
        }

        int[] diseno;
        try {
            String[] parts = texto.split("\\s+");
            if (parts.length < 2) throw new NumberFormatException("Se requieren al menos 2 factores.");
            diseno = new int[parts.length];
            for (int i = 0; i < parts.length; i++) diseno[i] = Integer.parseInt(parts[i]);
            // Orden descendente (como en Python)
            Arrays.sort(diseno);
            for (int i = 0, j = diseno.length - 1; i < j; i++, j--) {
                int tmp = diseno[i]; diseno[i] = diseno[j]; diseno[j] = tmp;
            }
        } catch (NumberFormatException e) {
            alert(Alert.AlertType.ERROR, "Formato inválido", e.getMessage());
            return;
        }

        disenoActual = diseno;
        btnCalcular.setDisable(true);
        btnVer.setDisable(true);
        tabla.getItems().clear();
        txtFraccion.clear();

        NobaTask task = new NobaTask(diseno, matriz24, msg -> Platform.runLater(() -> setStatus(msg)));

        task.setOnSucceeded(ev -> {
            @SuppressWarnings("unchecked")
            List<FraccionResultado> res = (List<FraccionResultado>) ev.getSource().getValue();
            mostrarResultados(res);
            btnCalcular.setDisable(false);
        });

        task.setOnFailed(ev -> {
            Throwable ex = ev.getSource().getException();
            Platform.runLater(() -> {
                btnCalcular.setDisable(false);
                alert(Alert.AlertType.ERROR, "Error en el cálculo",
                    ex != null ? ex.getMessage() : "Error desconocido.");
                setStatus("Error: " + (ex != null ? ex.getMessage() : "desconocido"));
            });
        });

        executor.submit(task);
    }

    private void mostrarResultados(List<FraccionResultado> resultados) {
        resultadosCompletos = resultados;
        ObservableList<FraccionResultado> items = FXCollections.observableArrayList(resultados);
        tabla.setItems(items);

        long validas = resultados.stream().filter(FraccionResultado::esValida).count();

        btnVer.setDisable(validas == 0);

        String disenoStr = Arrays.toString(disenoActual);
        setStatus("Diseño " + disenoStr + " → " + resultados.size() +
                  " fracciones calculadas, " + validas + " válidas (VIF ≤ 5).");

        if (validas == 0) {
            alert(Alert.AlertType.INFORMATION, "Sin fracciones válidas",
                "Ninguna fracción cumple VIF ≤ 5 para este diseño.");
        }
    }

    // ─── Visualización de fracción ────────────────────────────────────────────

    private void verFraccion() {
        FraccionResultado sel = tabla.getSelectionModel().getSelectedItem();
        if (sel == null) {
            alert(Alert.AlertType.INFORMATION, "Sin selección",
                "Haga clic en una fila de la tabla primero.");
            return;
        }

        setStatus("Generando fracción de tamaño " + sel.tamano + "...");
        try {
            int[][] frac = NobaAlgorithm.generarFraccion(disenoActual, sel.tamano, matriz24);
            renderizarFraccion(frac, sel.tamano);
        } catch (Exception e) {
            alert(Alert.AlertType.ERROR, "Error al generar fracción", e.getMessage());
        }
    }

    private void renderizarFraccion(int[][] frac, int sz) {
        int factores = disenoActual.length;
        int nRuns = frac.length;

        double vif = NobaAlgorithm.computeVif(frac);
        double gbm = NobaAlgorithm.balancedGbm(frac, disenoActual);
        double j2  = NobaAlgorithm.orthogonalJ2(frac);

        String sep = "─".repeat(56);
        int anchoCol = 6;

        StringBuilder sb = new StringBuilder();
        sb.append("╔══════════════════════════════════════════════════════╗\n");
        sb.append(String.format("║%54s║\n", center("FRACCIÓN NOBA", 54)));
        sb.append("╚══════════════════════════════════════════════════════╝\n\n");
        sb.append(String.format("  Diseño         : %s\n", Arrays.toString(disenoActual)));
        sb.append(String.format("  Corridas (n)   : %d\n", nRuns));
        sb.append(String.format("  Factores (k)   : %d\n\n", factores));
        sb.append(String.format("  VIF promedio   : %s%s\n",
            Double.isInfinite(vif) ? "∞" : String.format("%.4f", vif),
            vif <= 5 ? "  ✔ OK" : "  ✗ Alto"));
        sb.append(String.format("  GBM balance    : %.4f\n", gbm));
        sb.append(String.format("  J2 ortogonal.  : %.4f\n\n", j2));
        sb.append(sep).append("\n");

        // Encabezado de columnas
        sb.append(String.format("%8s", "Corrida"));
        for (int i = 0; i < factores; i++)
            sb.append(String.format("%" + anchoCol + "s", "F" + (i + 1)));
        sb.append("\n").append(sep).append("\n");

        // Filas
        for (int i = 0; i < nRuns; i++) {
            sb.append(String.format("%8d", i + 1));
            for (int v : frac[i]) sb.append(String.format("%" + anchoCol + "d", v));
            sb.append("\n");
        }
        sb.append(sep);

        txtFraccion.setText(sb.toString());
        setStatus(String.format(
            "Fracción de tamaño %d generada  ·  VIF=%.4f  GBM=%.4f  J2=%.4f",
            sz, vif, gbm, j2));
    }

    // ─── Utilidades ───────────────────────────────────────────────────────────

    private void setStatus(String msg) {
        Platform.runLater(() -> statusBar.setText(msg));
    }

    private void alert(Alert.AlertType type, String title, String msg) {
        Platform.runLater(() -> {
            Alert a = new Alert(type);
            a.setTitle(title);
            a.setHeaderText(null);
            a.setContentText(msg);
            a.initOwner(primaryStage);
            a.showAndWait();
        });
    }

    private String center(String s, int width) {
        int pad = (width - s.length()) / 2;
        return " ".repeat(Math.max(0, pad)) + s;
    }

    // ─── Estilos ──────────────────────────────────────────────────────────────

    private VBox styledGroupBox(String titulo) {
        VBox box = new VBox(8);
        box.setPadding(new Insets(12, 10, 10, 10));
        box.setStyle(
            "-fx-border-color: #2e3447;" +
            "-fx-border-radius: 6;" +
            "-fx-background-radius: 6;" +
            "-fx-background-color: #1a1d23;"
        );

        Label lbl = new Label(titulo);
        lbl.setTextFill(Color.web("#7eb8f7"));
        lbl.setFont(Font.font(null, FontWeight.BOLD, 11));
        lbl.setStyle("-fx-letter-spacing: 1px;");
        box.getChildren().add(lbl);

        return box;
    }

    private Button styledButton(String text, String bg, String hover, String pressed) {
        Button btn = new Button(text);
        btn.setStyle(
            "-fx-background-color: " + bg + ";" +
            "-fx-text-fill: white;" +
            "-fx-border-radius: 5;" +
            "-fx-background-radius: 5;" +
            "-fx-padding: 9 20 9 20;" +
            "-fx-font-size: 12px;" +
            "-fx-font-weight: bold;" +
            "-fx-cursor: hand;"
        );
        btn.setOnMouseEntered(e -> btn.setStyle(btn.getStyle().replace(bg, hover)));
        btn.setOnMouseExited(e  -> btn.setStyle(btn.getStyle().replace(hover, bg)));
        return btn;
    }

    private <T> void styleColumn(TableColumn<T, String> col) {
        col.setStyle("-fx-alignment: CENTER;");
        col.setSortable(false);
    }

    /** Cierra el executor al salir */
    public void shutdown() {
        executor.shutdownNow();
    }
}
