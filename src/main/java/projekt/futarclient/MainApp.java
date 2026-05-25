package projekt.futarclient;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;


import java.net.URL;

public class MainApp extends Application {
    @Override
    public void start(Stage stage) throws Exception {
        URL fxmlUrl = MainApp.class
                .getResource("/projekt/futarclient/main.fxml");

        FXMLLoader loader = new FXMLLoader(fxmlUrl); 
        Scene scene = new Scene(loader.load());
        stage.setTitle("BKK FUTÁR kliens");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch();
    }
}
