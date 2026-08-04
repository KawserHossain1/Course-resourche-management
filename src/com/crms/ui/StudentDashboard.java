package com.crms.ui;

import com.crms.session.Session;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.layout.*;
import javafx.stage.Stage;

public class StudentDashboard extends BorderPane {

    private final String IDLE_BUTTON_STYLE = "-fx-background-color: transparent; -fx-text-fill: white; -fx-font-size: 14px; -fx-padding: 10 15;";
    private final String HOVER_BUTTON_STYLE = "-fx-background-color: #4A55A2; -fx-text-fill: white; -fx-font-size: 14px; -fx-padding: 10 15;";
    private final String ACTIVE_BUTTON_STYLE = "-fx-background-color: #7895CB; -fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold; -fx-padding: 10 15;";

    private final VBox menu = new VBox();
    private final StackPane centerContent = new StackPane();

    public StudentDashboard() {

        Label header = new Label("Student & CR Dashboard");
        header.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #111827;");
        Label welcomeLabel = new Label("Welcome, " + Session.userName + " (Role: " + Session.userRole + ")");
        welcomeLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #555;");
        VBox headerBox = new VBox(5, header, welcomeLabel);

        Button logoutBtn = new Button("Logout");
        logoutBtn.setStyle("-fx-background-color: #D32F2F; -fx-text-fill: white; -fx-font-weight: bold;");
        logoutBtn.setOnAction(e -> {
            Session.destroy();
            Stage stage = (Stage) this.getScene().getWindow();
            stage.setScene(new Scene(new LoginView(stage), 400, 400));
            stage.setTitle("CRMS Login");
            stage.centerOnScreen();
        });

        HBox topLayout = new HBox(10);
        topLayout.setPadding(new Insets(10, 20, 10, 20));
        topLayout.setAlignment(Pos.CENTER_LEFT);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        topLayout.getChildren().addAll(headerBox, spacer, logoutBtn);
        setTop(topLayout);


        menu.setPadding(new Insets(10, 0, 10, 0));
        menu.setSpacing(8);
        menu.setStyle("-fx-background-color: #2C3E50;");
        menu.setPrefWidth(220);

        Button viewMaterialsBtn = createMenuButton("📚 View Materials");
        Button viewAssignmentsBtn = createMenuButton("📝 View Assignments");
        Button viewExamsBtn = createMenuButton("📄 View Previous Exam Papers");
        menu.getChildren().addAll(viewMaterialsBtn, viewAssignmentsBtn, viewExamsBtn);


        if ("CR".equals(Session.userRole)) {
            Separator separator = new Separator();
            separator.setPadding(new Insets(10, 5, 5, 5));
            Label crMenuLabel = new Label("CR Responsibilities");
            crMenuLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #A0BFE0; -fx-padding: 5 15 5 15;");
            Button uploadExamBtn = createMenuButton("⬆️ Upload Previous Exam Paper");
            menu.getChildren().addAll(separator, crMenuLabel, uploadExamBtn);

            uploadExamBtn.setOnAction(e -> {
                centerContent.getChildren().setAll(new UploadExamView());
                setActiveButton((Button) e.getSource());
            });
        }
        setLeft(menu);


        centerContent.setPadding(new Insets(20));
        centerContent.setStyle("-fx-background-color: #F4F6F8;");
        centerContent.getChildren().add(new Label("Welcome! Select an option from the menu."));
        setCenter(centerContent);


        viewMaterialsBtn.setOnAction(e -> {
            centerContent.getChildren().setAll(new StudentMaterialsView());
            setActiveButton((Button) e.getSource());
        });
        viewAssignmentsBtn.setOnAction(e -> {
            centerContent.getChildren().setAll(new ViewAssignmentsView());
            setActiveButton((Button) e.getSource());
        });
        viewExamsBtn.setOnAction(e -> {
            centerContent.getChildren().setAll(new StudentExamView());
            setActiveButton((Button) e.getSource());
        });


        viewMaterialsBtn.fire();
    }


    private Button createMenuButton(String text) {
        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setStyle(IDLE_BUTTON_STYLE);

        button.setOnMouseEntered(e -> {
            if (!button.getStyle().equals(ACTIVE_BUTTON_STYLE)) {
                button.setStyle(HOVER_BUTTON_STYLE);
            }
        });
        button.setOnMouseExited(e -> {
            if (!button.getStyle().equals(ACTIVE_BUTTON_STYLE)) {
                button.setStyle(IDLE_BUTTON_STYLE);
            }
        });

        return button;
    }


    private void setActiveButton(Button activeButton) {
        for (Node node : menu.getChildren()) {
            if (node instanceof Button) {
                ((Button) node).setStyle(IDLE_BUTTON_STYLE);
            }
        }
        activeButton.setStyle(ACTIVE_BUTTON_STYLE);
    }
}