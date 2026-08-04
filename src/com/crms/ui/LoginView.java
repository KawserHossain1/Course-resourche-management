package com.crms.ui;

import com.crms.config.DB;
import com.crms.session.Session;
import com.crms.utils.AlertUtil;
import com.crms.utils.HashUtil;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class LoginView extends VBox {

    public LoginView(Stage stage) {
        setSpacing(15);
        setAlignment(Pos.CENTER);
        setPrefSize(400, 400);
        setStyle("-fx-padding: 20px; -fx-background-color: #F4F6F8;");

        Label title = new Label("CRMS Login");
        title.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #2C3E50;");

        TextField emailField = new TextField();
        emailField.setPromptText("Email");
        emailField.setMaxWidth(250);
        emailField.setStyle("-fx-font-size: 14px;");

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");
        passwordField.setMaxWidth(250);
        passwordField.setStyle("-fx-font-size: 14px;");

        Button loginButton = new Button("Login");
        loginButton.setStyle("-fx-background-color: #007BFF; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px;");
        loginButton.setPrefWidth(250);

        getChildren().addAll(title, emailField, passwordField, loginButton);

        loginButton.setOnAction(e -> {
            String email = emailField.getText();
            String password = passwordField.getText();

            if (email.isEmpty() || password.isEmpty()) {
                AlertUtil.error("Email and password cannot be empty.");
                return;
            }

            try (Connection con = DB.getConnection();
                 PreparedStatement ps = con.prepareStatement("SELECT * FROM users WHERE email = ?")) {

                ps.setString(1, email);
                ResultSet rs = ps.executeQuery();

                if (rs.next()) {
                    String storedHash = rs.getString("password_hash");

                    if (HashUtil.sha256(password).equals(storedHash)) {

                        String userStatus = rs.getString("status");
                        if (!"ACTIVE".equals(userStatus)) {
                            AlertUtil.error("Access Denied.Your account is INACTIVE. Please contact the administrator.");
                            return;
                        }


                        int userId = rs.getInt("id");
                        String userName = rs.getString("name");
                        String userRole = rs.getString("role");
                        Integer assignedSemesterId = rs.getObject("assigned_semester_id", Integer.class);
                        Session.create(userId, userName, userRole, assignedSemesterId);


                        Scene scene = createDashboardScene(userRole);
                        if (scene != null) {
                            stage.setScene(scene);
                            stage.setTitle(userRole + " Dashboard - " + userName);
                        }

                    } else {
                        AlertUtil.error("Invalid Credentials.The email or password you entered is incorrect.");
                    }
                } else {
                    AlertUtil.error("Invalid Credentials.The email or password you entered is incorrect.");
                }

            } catch (Exception ex) {
                ex.printStackTrace();
                AlertUtil.error("Database Error.A database connection error occurred: " + ex.getMessage());
            }
        });
    }


    private Scene createDashboardScene(String userRole) {
        switch (userRole) {
            case "ADMIN":
                return new Scene(new AdminDashboard(), 1200, 800);
            case "TEACHER":
                return new Scene(new TeacherDashboard(), 1200, 800);

            // --- CR এবং STUDENT উভয়েই StudentDashboard পাবে ---
            case "STUDENT":
            case "CR":
                return new Scene(new StudentDashboard(), 1200, 800);

            default:
                return null;
        }
    }
}