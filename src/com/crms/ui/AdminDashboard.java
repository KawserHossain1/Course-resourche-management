package com.crms.ui;

import com.crms.session.Session;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

public class AdminDashboard extends BorderPane {

    private final String IDLE_BUTTON_STYLE = "-fx-background-color: transparent; -fx-text-fill: white; -fx-font-size: 14px;";
    private final String HOVER_BUTTON_STYLE = "-fx-background-color: #4A55A2; -fx-text-fill: white; -fx-font-size: 14px;";
    private final String ACTIVE_BUTTON_STYLE = "-fx-background-color: #7895CB; -fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold;";

    private VBox menu;
    private StackPane centerContent;

    public AdminDashboard() {

        Label header = new Label("Admin Dashboard");
        header.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #111827;");

        Label welcomeLabel = new Label("Welcome, " + Session.userName);
        welcomeLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #555;");

        VBox headerBox = new VBox(5, header, welcomeLabel);

        Button logoutBtn = new Button("Logout");
        logoutBtn.setStyle("-fx-background-color: #D32F2F; -fx-text-fill: white; -fx-font-weight: bold;");
        logoutBtn.setOnAction(e -> {
            Session.destroy();
            Stage stage = (Stage) this.getScene().getWindow();
            stage.setScene(new Scene(new LoginView(stage), 400, 400));
            stage.setTitle("CRMS Login");
        });

        HBox topLayout = new HBox();
        topLayout.setPadding(new Insets(10, 20, 10, 20));
        topLayout.setAlignment(Pos.CENTER_LEFT);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        topLayout.getChildren().addAll(headerBox, spacer, logoutBtn);
        setTop(topLayout);


        menu = new VBox();
        menu.setPadding(new Insets(10, 0, 10, 0));
        menu.setSpacing(8);
        menu.setStyle("-fx-background-color: #2C3E50;");
        menu.setPrefWidth(200);


        Button manageUsersBtn = createMenuButton("👤 Manage Users"); // <-- নতুন বাটন
        Button addUserBtn = createMenuButton("➕ Add User");
        Button addCourseBtn = createMenuButton("📘 Add Course");
        Button assignBtn = createMenuButton("🔗 Assign Teacher");
        Button enrollBtn = createMenuButton("🎓 Enroll Student");

        menu.getChildren().addAll(manageUsersBtn, addUserBtn, addCourseBtn, assignBtn, enrollBtn); // <-- মেনুতে যোগ করা হয়েছে
        setLeft(menu);


        centerContent = new StackPane(new Label("Welcome! Select an option from the menu."));
        centerContent.setPadding(new Insets(20));
        setCenter(centerContent);


        manageUsersBtn.setOnAction(e -> {
            centerContent.getChildren().setAll(new ManageUsersView());
            setActiveButton((Button) e.getSource());
        });

        addUserBtn.setOnAction(e -> {
            centerContent.getChildren().setAll(new AddUserView());
            setActiveButton((Button) e.getSource());
        });

        addCourseBtn.setOnAction(e -> {
            centerContent.getChildren().setAll(new AddCourseView());
            setActiveButton((Button) e.getSource());
        });

        assignBtn.setOnAction(e -> {
            centerContent.getChildren().setAll(new AssignTeacherCourseView());
            setActiveButton((Button) e.getSource());
        });

        enrollBtn.setOnAction(e -> {
            centerContent.getChildren().setAll(new EnrollStudentView());
            setActiveButton((Button) e.getSource());
        });


        manageUsersBtn.fire();
    }

    private Button createMenuButton(String text) {
        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setPadding(new Insets(10, 15, 10, 15));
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
                node.setStyle(IDLE_BUTTON_STYLE);
            }
        }
        activeButton.setStyle(ACTIVE_BUTTON_STYLE);
    }
}