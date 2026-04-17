package com.noba;

import com.noba.ui.NobaWindow;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Punto de entrada — equivalente a main() de noba_app.py
 */
public class NobaApp extends Application {

    private NobaWindow window;

    @Override
    public void start(Stage primaryStage) {
        window = new NobaWindow();

        Scene scene = new Scene(window.buildRoot(primaryStage), 980, 720);
        scene.setFill(javafx.scene.paint.Color.web("#1a1d23"));

        primaryStage.setTitle("Método NOBA — Fracciones Factoriales Mixtas");
        primaryStage.setMinWidth(980);
        primaryStage.setMinHeight(720);
        primaryStage.setScene(scene);
        primaryStage.setOnCloseRequest(e -> window.shutdown());
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
