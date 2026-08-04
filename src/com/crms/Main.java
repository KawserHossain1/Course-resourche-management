package com.crms;

import com.crms.ui.LoginView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {

    private static Stage stage;

    @Override
    public void start(Stage primaryStage) {
        primaryStage.setTitle("CRMS Login");
        
        primaryStage.setScene(new Scene(new LoginView(primaryStage), 400, 400));
        primaryStage.show();
    }

    public static void setScene(Scene scene) {
        stage.setScene(scene);
    }

    public static void main(String[] args) {
        launch(args);
    }
}