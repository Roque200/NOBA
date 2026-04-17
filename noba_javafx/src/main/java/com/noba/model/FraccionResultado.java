package com.noba.model;

/**
 * Contiene los resultados calculados para una fracción NOBA.
 */
public class FraccionResultado {
    public final int tamano;
    public final double vif;
    public final double gbm;
    public final double j2;

    public FraccionResultado(int tamano, double vif, double gbm, double j2) {
        this.tamano = tamano;
        this.vif    = vif;
        this.gbm    = gbm;
        this.j2     = j2;
    }

    public boolean esValida() {
        return Double.isFinite(vif) && vif <= 5.0;
    }
}
