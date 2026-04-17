package com.noba.model;

import java.util.ArrayList;
import java.util.List;

/**
 * MÉTODO NOBA — Lógica central
 * Traducción fiel del algoritmo Python/MATLAB con las mismas correcciones:
 *  1. Índice negativo protegido con Math.max(0, 82 - SS)
 *  2. Extracción de fracción por máscara lógica
 *  3. inv() reemplazado por pseudoinversa con validación de rango
 */
public class NobaAlgorithm {

    // ─── fullfact ────────────────────────────────────────────────────────────

    /**
     * Genera el diseño factorial completo (equivalente a fullfact de MATLAB).
     * Los niveles de cada factor van de 1..n en la misma secuencia que MATLAB.
     */
    public static int[][] fullfact(int[] levels) {
        int nbRuns = 1;
        for (int l : levels) nbRuns *= l;

        int[][] H = new int[nbRuns][levels.length];
        int levelRepeat = 1;
        int rangeRepeat = nbRuns;

        for (int i = 0; i < levels.length; i++) {
            int lv = levels[i];
            rangeRepeat /= lv;

            // Equivale a np.tile(np.repeat(np.arange(1, lv+1), levelRepeat), rangeRepeat)
            int idx = 0;
            for (int r = 0; r < rangeRepeat; r++) {
                for (int val = 1; val <= lv; val++) {
                    for (int rep = 0; rep < levelRepeat; rep++) {
                        H[idx++][i] = val;
                    }
                }
            }
            levelRepeat *= lv;
        }
        return H;
    }

    // ─── calcularParametros ──────────────────────────────────────────────────

    /**
     * Calcula SS, NS y n* para cada factor.
     * Retorna matrizparametros (4 x factores) igual que el código MATLAB/Python.
     * [0][i] = SS, [1][i] = NS, [2][i] = n*, [3][i] = 1 si n* entero
     */
    public static double[][] calcularParametros(int[] diseno) {
        int factores = diseno.length;
        int TR = 1;
        for (int d : diseno) TR *= d;

        double[][] mp = new double[4][factores];

        // Fila 0 → SS
        mp[0][0] = 1;
        for (int i = 1; i < factores; i++) {
            mp[0][i] = mp[0][i - 1] * diseno[i - 1];
        }

        // Fila 1 → NS = TR / SS
        for (int i = 0; i < factores; i++) {
            mp[1][i] = TR / mp[0][i];
        }

        // Fila 2 → n* = NS / SS
        for (int i = 0; i < factores; i++) {
            mp[2][i] = mp[1][i] / mp[0][i];
        }

        // Fila 3 → 1 si n* es entero exacto
        for (int i = 0; i < factores; i++) {
            mp[3][i] = (mp[2][i] % 1.0 == 0.0) ? 1.0 : 0.0;
        }

        return mp;
    }

    public static int calcularTR(int[] diseno) {
        int TR = 1;
        for (int d : diseno) TR *= d;
        return TR;
    }

    // ─── tamanhosPosibles ────────────────────────────────────────────────────

    /**
     * Determina los tamaños de fracción posibles por el método NOBA.
     */
    public static List<Integer> tamanhosPosibles(int[] diseno) {
        int factores = diseno.length;
        int TR = calcularTR(diseno);
        double[][] mp = calcularParametros(diseno);

        int GL = 0;
        for (int d : diseno) GL += d;
        GL = GL - factores + 2;

        List<Integer> sizes = new ArrayList<>();
        for (int i = 0; i < factores; i++) {
            double NS = mp[1][i];
            double nstar = mp[2][i];
            if (nstar % 1.0 == 0.0 && NS < TR && NS >= GL) {
                int val = (int) NS;
                if (!sizes.contains(val)) {
                    sizes.add(val);
                }
            }
        }
        sizes.sort(Integer::compareTo);
        return sizes;
    }

    // ─── generarFraccion ─────────────────────────────────────────────────────

    /**
     * Genera la fracción NOBA para un diseño y tamaño de fracción dados.
     */
    public static int[][] generarFraccion(int[] diseno, int NSfactordivisor, int[][] MATRIZ) {
        int factores = diseno.length;
        int TR = calcularTR(diseno);
        double[][] mp = calcularParametros(diseno);

        // Buscar SSfactordivisor
        int SSfactordivisor = -1;
        for (int i = 0; i < factores; i++) {
            if ((int) mp[1][i] == NSfactordivisor) {
                SSfactordivisor = (int) mp[0][i];
                break;
            }
        }
        if (SSfactordivisor == -1) {
            throw new IllegalArgumentException("No existe factor divisor para NS=" + NSfactordivisor);
        }

        // ── Generar matrizbloquesposiciones ──────────────────────────────────
        int[][] matrizBP = new int[TR][3];
        for (int iiiii = 1; iiiii <= NSfactordivisor; iiiii++) {
            int ini = (iiiii - 1) * SSfactordivisor;
            int fin = iiiii * SSfactordivisor;
            for (int k = ini; k < fin; k++) {
                matrizBP[k][0] = iiiii;
                matrizBP[k][1] = k - ini + 1;
            }
        }

        // ── Seleccionar sección de MATRIZ (igual que Python) ─────────────────
        int[][] matprev;
        int filaInicio;
        int colsFin;

        if (SSfactordivisor == 2) {
            filaInicio = 80;
            colsFin = 2;
        } else if (SSfactordivisor == 3) {
            filaInicio = 79;
            colsFin = 6;
        } else {
            filaInicio = Math.max(0, 82 - SSfactordivisor); // CORRECCIÓN índice negativo
            colsFin = MATRIZ[0].length;
        }

        int filas = MATRIZ.length - filaInicio;
        if (filas <= 0) filas = 1;
        matprev = new int[filas][colsFin];
        for (int r = 0; r < filas; r++) {
            int srcRow = filaInicio + r;
            if (srcRow >= MATRIZ.length) break;
            for (int c = 0; c < colsFin && c < MATRIZ[srcRow].length; c++) {
                matprev[r][c] = MATRIZ[srcRow][c];
            }
        }

        int totalPerms = matprev.length * matprev[0].length;

        // Replicar si hace falta
        int[][] matperm;
        if (TR <= totalPerms) {
            matperm = matprev;
        } else {
            int cociente = (int) Math.ceil((double) TR / totalPerms);
            matperm = new int[matprev.length][matprev[0].length * cociente];
            for (int r = 0; r < matprev.length; r++) {
                for (int rep = 0; rep < cociente; rep++) {
                    for (int c = 0; c < matprev[0].length; c++) {
                        matperm[r][rep * matprev[0].length + c] = matprev[r][c];
                    }
                }
            }
        }

        // Aplanar column-major (equivalente a flatten(order='F') de numpy)
        int rows = matperm.length;
        int cols = matperm[0].length;
        int[] permFlat = new int[rows * cols];
        int idx = 0;
        for (int c = 0; c < cols; c++) {
            for (int r = 0; r < rows; r++) {
                permFlat[idx++] = matperm[r][c];
            }
        }

        // ── Filtrar posiciones ────────────────────────────────────────────────
        for (int j = 1; j <= NSfactordivisor; j++) {
            int ini = (j - 1) * SSfactordivisor;
            int fin = j * SSfactordivisor;
            int pval = (j - 1 < permFlat.length) ? permFlat[j - 1] : 0;

            for (int k = ini; k < fin; k++) {
                matrizBP[k][2] = (matrizBP[k][1] == pval) ? 1 : 0;
            }
        }

        // ── Diseño factorial completo + combinar ──────────────────────────────
        int[][] meandesing = fullfact(diseno);
        // combined: (TR, factores + 3)
        int[][] combined = new int[TR][factores + 3];
        for (int r = 0; r < TR; r++) {
            for (int c = 0; c < factores; c++) combined[r][c] = meandesing[r][c];
            combined[r][factores]     = matrizBP[r][0];
            combined[r][factores + 1] = matrizBP[r][1];
            combined[r][factores + 2] = matrizBP[r][2];
        }

        // CORRECCIÓN 2: máscara lógica
        List<int[]> fraccionList = new ArrayList<>();
        for (int r = 0; r < TR; r++) {
            if (combined[r][factores + 2] == 1) {
                int[] row = new int[factores];
                for (int c = 0; c < factores; c++) row[c] = combined[r][c];
                fraccionList.add(row);
            }
        }

        return fraccionList.toArray(new int[0][]);
    }

    // ─── orthogonalJ2 ────────────────────────────────────────────────────────

    /**
     * Criterio J2: suma de cuadrados de elementos fuera de la diagonal de la
     * matriz de correlación.
     */
    public static double orthogonalJ2(int[][] fraccion) {
        int k = fraccion[0].length;
        if (k < 2) return 0.0;

        double[][] R = corrcoef(fraccion);
        double sum = 0.0;
        for (int i = 0; i < k; i++) {
            for (int j = 0; j < k; j++) {
                if (i != j) sum += R[i][j] * R[i][j];
            }
        }
        return sum;
    }

    // ─── balancedGbm ─────────────────────────────────────────────────────────

    /**
     * Métrica GBM de balance: promedio del desequilibrio relativo por factor.
     */
    public static double balancedGbm(int[][] fraccion, int[] diseno) {
        int nRuns = fraccion.length;
        int nFactors = fraccion[0].length;
        double total = 0.0;

        for (int i = 0; i < nFactors; i++) {
            int lv = diseno[i];
            double[] counts = new double[lv];
            for (int[] row : fraccion) {
                int nivel = row[i] - 1; // niveles 1-based → 0-based
                if (nivel >= 0 && nivel < lv) counts[nivel]++;
            }
            double esperado = (double) nRuns / lv;
            if (esperado > 0) {
                double innerSum = 0.0;
                for (double cnt : counts) innerSum += (cnt - esperado) * (cnt - esperado);
                total += innerSum / (nRuns * esperado);
            }
        }
        return total / nFactors;
    }

    // ─── computeVif ──────────────────────────────────────────────────────────

    /**
     * VIF medio. CORRECCIÓN 3: usa rango y pseudoinversa para matrices singulares.
     */
    public static double computeVif(int[][] fraccion) {
        int k = fraccion[0].length;
        if (k < 2) return 1.0;

        double[][] R = corrcoef(fraccion);
        if (matrixRank(R) < k) return Double.POSITIVE_INFINITY;

        try {
            double[][] inv = invertMatrix(R);
            double sum = 0.0;
            for (int i = 0; i < k; i++) sum += inv[i][i];
            return sum / k;
        } catch (Exception e) {
            return Double.POSITIVE_INFINITY;
        }
    }

    // ─── Utilidades matriciales ───────────────────────────────────────────────

    /** Matriz de correlación de Pearson entre columnas (equivalente a np.corrcoef(fraccion.T)) */
    public static double[][] corrcoef(int[][] data) {
        int n = data.length;
        int k = data[0].length;
        double[][] R = new double[k][k];

        double[] means = new double[k];
        for (int j = 0; j < k; j++) {
            double s = 0;
            for (int[] row : data) s += row[j];
            means[j] = s / n;
        }

        double[] stds = new double[k];
        for (int j = 0; j < k; j++) {
            double s = 0;
            for (int[] row : data) s += (row[j] - means[j]) * (row[j] - means[j]);
            stds[j] = Math.sqrt(s / n);
        }

        for (int i = 0; i < k; i++) {
            for (int j = 0; j < k; j++) {
                if (i == j) {
                    R[i][j] = 1.0;
                } else {
                    double cov = 0;
                    for (int r = 0; r < n; r++) {
                        cov += (data[r][i] - means[i]) * (data[r][j] - means[j]);
                    }
                    cov /= n;
                    double denom = stds[i] * stds[j];
                    R[i][j] = (denom == 0) ? 0.0 : cov / denom;
                }
            }
        }
        return R;
    }

    /** Rango matricial por eliminación gaussiana */
    private static int matrixRank(double[][] M) {
        int n = M.length;
        double[][] A = new double[n][n];
        for (int i = 0; i < n; i++) A[i] = M[i].clone();

        int rank = 0;
        boolean[] rowUsed = new boolean[n];
        for (int col = 0; col < n; col++) {
            int pivot = -1;
            for (int row = 0; row < n; row++) {
                if (!rowUsed[row] && Math.abs(A[row][col]) > 1e-9) {
                    pivot = row;
                    break;
                }
            }
            if (pivot == -1) continue;
            rowUsed[pivot] = true;
            rank++;
            double pval = A[pivot][col];
            for (int row = 0; row < n; row++) {
                if (row != pivot) {
                    double factor = A[row][col] / pval;
                    for (int c = 0; c < n; c++) A[row][c] -= factor * A[pivot][c];
                }
            }
        }
        return rank;
    }

    /** Inversión de matriz cuadrada por eliminación Gauss-Jordan */
    public static double[][] invertMatrix(double[][] M) {
        int n = M.length;
        double[][] A = new double[n][2 * n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) A[i][j] = M[i][j];
            A[i][n + i] = 1.0;
        }
        for (int col = 0; col < n; col++) {
            int pivotRow = col;
            for (int row = col + 1; row < n; row++) {
                if (Math.abs(A[row][col]) > Math.abs(A[pivotRow][col])) pivotRow = row;
            }
            double[] tmp = A[col]; A[col] = A[pivotRow]; A[pivotRow] = tmp;

            double piv = A[col][col];
            if (Math.abs(piv) < 1e-12) throw new ArithmeticException("Matriz singular");
            for (int j = 0; j < 2 * n; j++) A[col][j] /= piv;

            for (int row = 0; row < n; row++) {
                if (row != col) {
                    double f = A[row][col];
                    for (int j = 0; j < 2 * n; j++) A[row][j] -= f * A[col][j];
                }
            }
        }
        double[][] inv = new double[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                inv[i][j] = A[i][n + j];
        return inv;
    }
}
