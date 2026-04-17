# Método NOBA — JavaFX

Traducción completa de `noba_app.py` (PyQt5 + NumPy/SciPy) a Java 17 + JavaFX 21.

## Requisitos

- Java 17 o superior
- Maven 3.8+

No se requieren dependencias externas adicionales.  
El lector del archivo `.mat` está implementado directamente en Java sin librerías de terceros.

## Estructura del proyecto

```
noba_javafx/
├── pom.xml
└── src/main/java/
    ├── module-info.java
    └── com/noba/
        ├── NobaApp.java              ← Punto de entrada (main)
        ├── model/
        │   ├── NobaAlgorithm.java    ← Lógica NOBA (fullfact, generarFraccion, VIF, GBM, J2)
        │   ├── FraccionResultado.java← Modelo de resultado
        │   └── NobaTask.java         ← Hilo de cálculo (Task<>)
        ├── ui/
        │   └── NobaWindow.java       ← Interfaz gráfica completa
        └── util/
            └── MatFileReader.java    ← Lector de archivos .mat (MATLAB v5)
```

## Compilar y ejecutar

```bash
# Desde el directorio noba_javafx/
mvn javafx:run
```

O bien, para generar un JAR ejecutable:

```bash
mvn package
java -jar target/noba-javafx-1.0.0-shaded.jar
```

## Uso

1. Ejecutar la aplicación.
2. Cargar el archivo `MATRIZ24POR24.mat` con el botón **📂 Cargar .mat**  
   (si el archivo está en el mismo directorio que el JAR, se carga automáticamente).
3. Ingresar el diseño factorial en el campo de texto, por ejemplo: `4 3 2 2`
4. Presionar **⚙ Calcular Fracciones**.
5. Seleccionar una fila de la tabla y presionar **👁 Ver Fracción Seleccionada**.

## Equivalencias Python → Java

| Python (PyQt5 / NumPy)            | Java (JavaFX)                        |
|-----------------------------------|--------------------------------------|
| `QThread` + `pyqtSignal`          | `javafx.concurrent.Task<>`           |
| `np.corrcoef`                     | `NobaAlgorithm.corrcoef()`           |
| `np.linalg.inv`                   | `NobaAlgorithm.invertMatrix()`       |
| `np.linalg.matrix_rank`           | `NobaAlgorithm.matrixRank()`         |
| `scipy.io.loadmat`                | `MatFileReader.read()`               |
| `np.tile / np.repeat`             | Loops equivalentes en `fullfact()`   |
| `flatten(order='F')`              | Aplanado column-major manual         |
| `QTableWidget`                    | `TableView<FraccionResultado>`       |
| `QTextEdit` (read-only)           | `TextArea` (editable=false)          |
| `QFileDialog`                     | `FileChooser`                        |
| `QMessageBox`                     | `Alert`                              |
| `QStatusBar`                      | `Label` en `HBox` inferior           |
| `QSplitter`                       | `SplitPane`                          |

## Correcciones heredadas del código Python

Las mismas tres correcciones aplicadas en la traducción MATLAB→Python se mantienen:

1. **Índice negativo** — `Math.max(0, 82 - SSfactordivisor)` en `generarFraccion()`
2. **Máscara lógica** — extracción de fracción por filtro en lugar de loop con índice fuera de rango
3. **Matriz singular** — `matrixRank()` antes de `invertMatrix()`, devuelve `∞` en caso singular
