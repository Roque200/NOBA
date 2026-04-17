package com.noba.model;

import javafx.application.Platform;
import javafx.concurrent.Task;

import java.util.ArrayList;
import java.util.List;

/**
 * Tarea de cálculo en hilo de fondo (equivalente al WorkerThread de PyQt5).
 * Usa javafx.concurrent.Task para no bloquear el hilo de la UI.
 */
public class NobaTask extends Task<List<FraccionResultado>> {

    private final int[] diseno;
    private final int[][] matriz;
    private final ProgressCallback onProgreso;

    public interface ProgressCallback {
        void update(String mensaje);
    }

    public NobaTask(int[] diseno, int[][] matriz, ProgressCallback onProgreso) {
        this.diseno     = diseno;
        this.matriz     = matriz;
        this.onProgreso = onProgreso;
    }

    @Override
    protected List<FraccionResultado> call() throws Exception {
        List<Integer> sizes = NobaAlgorithm.tamanhosPosibles(diseno);

        if (sizes.isEmpty()) {
            throw new Exception("No se encontraron tamaños de fracción válidos para este diseño.");
        }

        List<FraccionResultado> resultados = new ArrayList<>();

        for (int sz : sizes) {
            if (isCancelled()) break;

            final String msg = "Calculando fracción de tamaño " + sz + "...";
            Platform.runLater(() -> onProgreso.update(msg));

            try {
                int[][] frac = NobaAlgorithm.generarFraccion(diseno, sz, matriz);
                if (frac.length == 0) continue;

                double vif = NobaAlgorithm.computeVif(frac);
                double gbm = NobaAlgorithm.balancedGbm(frac, diseno);
                double j2  = NobaAlgorithm.orthogonalJ2(frac);
                resultados.add(new FraccionResultado(sz, vif, gbm, j2));

            } catch (Exception e) {
                final String errMsg = "  ↳ Error en tamaño " + sz + ": " + e.getMessage();
                Platform.runLater(() -> onProgreso.update(errMsg));
            }
        }

        return resultados;
    }
}
