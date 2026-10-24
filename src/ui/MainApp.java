package ui;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class MainApp extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("/MainView.fxml"));
        Parent root = loader.load();

        stage.setTitle("Система зачисления в детский сад");
        stage.setScene(new Scene(root, 1000, 650));
        stage.setMinWidth(800);
        stage.setMinHeight(600);
        stage.getScene().getStylesheets().add(
                MainApp.class.getResource("/styles.css").toExternalForm()
        );
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
    
}