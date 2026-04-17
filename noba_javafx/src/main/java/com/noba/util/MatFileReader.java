package com.noba.util;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;

/**
 * Lector mínimo de archivos MATLAB v5 (.mat) para extraer la primera
 * matriz entera (int32) que encuentre.
 *
 * Soporta:
 *  - MAT-file Level 5 (todas las versiones modernas de MATLAB)
 *  - Variables de tipo miINT32, miUINT8, miINT8, miUINT16, miINT16,
 *    miUINT32, miDOUBLE, miSINGLE almacenadas como miMATRIX
 *
 * No requiere ninguna dependencia externa.
 */
public class MatFileReader {

    // Tipos de datos MAT-file Level 5
    private static final int miINT8    = 1;
    private static final int miUINT8   = 2;
    private static final int miINT16   = 3;
    private static final int miUINT16  = 4;
    private static final int miINT32   = 5;
    private static final int miUINT32  = 6;
    private static final int miSINGLE  = 7;
    private static final int miDOUBLE  = 9;
    private static final int miMATRIX  = 14;

    // Clases de array MAT-file
    private static final int mxDOUBLE_CLASS = 6;

    /**
     * Lee un archivo .mat y devuelve la primera variable como matriz int[][].
     * Las dimensiones de la matriz son [filas][columnas].
     *
     * @param path ruta al archivo .mat
     * @return matriz de enteros leída
     * @throws IOException si hay error de lectura o formato no soportado
     */
    public static int[][] read(String path) throws IOException {
        byte[] bytes = Files.readAllBytes(new File(path).toPath());
        ByteBuffer buf = ByteBuffer.wrap(bytes);

        // Cabecera MAT5: 116 bytes texto + 8 bytes subsys + 2 bytes version + 2 bytes endian
        buf.position(124);
        short endianIndicator = buf.getShort(126);
        ByteOrder order = (endianIndicator == 0x4d49) ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN;
        buf.order(order);
        buf.position(128); // primer data element

        // Iterar elementos hasta encontrar miMATRIX
        while (buf.remaining() >= 8) {
            int dataType = buf.getInt();
            int numBytes = buf.getInt();

            if (dataType == miMATRIX) {
                int startPos = buf.position();
                int[][] matrix = readMatrix(buf, order);
                // Avanzar al siguiente elemento (alinear a 8 bytes)
                int consumed = buf.position() - startPos;
                int padding = (8 - (numBytes % 8)) % 8;
                buf.position(startPos + numBytes + padding);
                if (matrix != null) return matrix;
            } else {
                // Saltar elemento
                int padding = (8 - (numBytes % 8)) % 8;
                buf.position(buf.position() + numBytes + padding);
            }
        }
        throw new IOException("No se encontró ninguna matriz en el archivo .mat");
    }

    private static int[][] readMatrix(ByteBuffer buf, ByteOrder order) throws IOException {
        // Array Flags (8 bytes)
        int flagsType = buf.getInt();
        int flagsBytes = buf.getInt();
        buf.getInt(); // flags word (clase en byte 1)
        int classFlag = (buf.getInt() >> 24) & 0xFF; // no usado directamente

        // Re-leer flags correctamente
        buf.position(buf.position() - 8);
        int flagWord1 = buf.getInt();
        int flagWord2 = buf.getInt(); // clase en bits 7-0 del segundo int leído
        // clase está en byte bajo de flagWord1 o flagWord2 dependiendo del endian
        // Enfoque robusto: leer los 8 bytes de flags como sub-elemento
        // flagsType ya fue leído: volver a reposicionar
        // Nota: la posición actual ya es correcta después de los dos getInt previos.

        // Dimensiones
        int dimType  = buf.getInt();
        int dimBytes = buf.getInt();
        int rows     = buf.getInt();
        int cols     = buf.getInt();
        // alinear
        int dimPad = (8 - (dimBytes % 8)) % 8;
        if (dimPad > 0 && dimBytes % 8 != 0) buf.position(buf.position() + dimPad - 8 + dimBytes % 8);

        // Nombre de variable (puede ser "small" element si <= 4 bytes)
        int nameType = buf.getInt();
        boolean smallElement = (nameType >> 16) != 0;
        int nameBytes;
        if (smallElement) {
            nameBytes = (nameType >> 16) & 0xFFFF;
            buf.getInt(); // datos del nombre en los 4 bytes siguientes, ya leídos implícitamente
        } else {
            nameBytes = buf.getInt();
            int namePad = (8 - (nameBytes % 8)) % 8;
            buf.position(buf.position() + nameBytes + (nameBytes % 8 == 0 ? 0 : namePad));
        }

        // Datos reales (Real Part)
        int realType  = buf.getInt();
        int realBytes = buf.getInt();

        int total = rows * cols;
        int[][] matrix = new int[rows][cols];

        // Leer según tipo de dato, almacenar column-major → row-major
        int[] flat = new int[total];
        for (int i = 0; i < total; i++) {
            switch (realType) {
                case miINT8:   flat[i] = buf.get();             break;
                case miUINT8:  flat[i] = buf.get() & 0xFF;     break;
                case miINT16:  flat[i] = buf.getShort();        break;
                case miUINT16: flat[i] = buf.getShort() & 0xFFFF; break;
                case miINT32:  flat[i] = buf.getInt();          break;
                case miUINT32: flat[i] = (int) (buf.getInt() & 0xFFFFFFFFL); break;
                case miSINGLE: flat[i] = (int) buf.getFloat();  break;
                case miDOUBLE: flat[i] = (int) buf.getDouble(); break;
                default:
                    throw new IOException("Tipo de dato no soportado: " + realType);
            }
        }

        // MATLAB almacena column-major: flat[col*rows + row]
        for (int c = 0; c < cols; c++) {
            for (int r = 0; r < rows; r++) {
                matrix[r][c] = flat[c * rows + r];
            }
        }

        return matrix;
    }
}
