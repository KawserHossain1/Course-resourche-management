package com.crms.ui;

import com.crms.config.DB;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLIntegrityConstraintViolationException;

public class AssignTeacherCourseView extends VBox {

    private final TextField teacherIdField = new TextField();
    private final TextField courseIdField = new TextField();
    private final Label msgLabel = new Label();
    private final Button assignButton = new Button("🔗 Assign");
    private final ProgressIndicator loadingIndicator = new ProgressIndicator();

    public AssignTeacherCourseView() {
        setPadding(new Insets(30));
        setAlignment(Pos.TOP_CENTER);
        setStyle("-fx-background-color: #F4F6F8;");

        VBox card = new VBox(25);
        card.setPadding(new Insets(30));
        card.setMaxWidth(500);
        card.setStyle("-fx-background-color: white; -fx-border-color: #E0E0E0; -fx-border-radius: 8; -fx-background-radius: 8; -fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 10, 0, 0, 5);");

        Label title = new Label("Assign Teacher to Course");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #2C3E50;");

        GridPane formGrid = createFormGrid();
        msgLabel.setWrapText(true);

        card.getChildren().addAll(title, new Separator(), formGrid, msgLabel);
        getChildren().add(card);

        assignButton.setOnAction(e -> assignTeacherToCourse());
    }

    private GridPane createFormGrid() {
        GridPane formGrid = new GridPane();
        formGrid.setVgap(15);
        formGrid.setHgap(15);

        teacherIdField.setPromptText("Enter Teacher's numeric ID");
        courseIdField.setPromptText("Enter Course's numeric ID");

        formGrid.add(new Label("Teacher ID:"), 0, 0);
        formGrid.add(teacherIdField, 1, 0);
        formGrid.add(new Label("Course ID:"), 0, 1);
        formGrid.add(courseIdField, 1, 1);

        String idleStyle = "-fx-background-color: #007BFF; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 8 15;";
        String hoverStyle = "-fx-background-color: #0056b3; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 8 15;";
        assignButton.setStyle(idleStyle);
        assignButton.setOnMouseEntered(e -> assignButton.setStyle(hoverStyle));
        assignButton.setOnMouseExited(e -> assignButton.setStyle(idleStyle));

        loadingIndicator.setPrefSize(20, 20);
        loadingIndicator.setVisible(false);
        StackPane buttonStack = new StackPane(assignButton, loadingIndicator);

        HBox buttonContainer = new HBox(buttonStack);
        buttonContainer.setAlignment(Pos.CENTER_RIGHT);
        formGrid.add(buttonContainer, 1, 2);

        return formGrid;
    }

    private void assignTeacherToCourse() {
        if (teacherIdField.getText().trim().isEmpty() || courseIdField.getText().trim().isEmpty()) {
            showMessage(false, "Please provide both Teacher ID and Course ID.");
            return;
        }

        Task<Void> assignTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                // NumberFormatException চেক করার জন্য
                int teacherId = Integer.parseInt(teacherIdField.getText().trim());
                int courseId = Integer.parseInt(courseIdField.getText().trim());

                String sql = "INSERT INTO teacher_course (teacher_id, course_id) VALUES (?, ?)";
                try (Connection con = DB.getConnection();
                     PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, teacherId);
                    ps.setInt(2, courseId);
                    ps.executeUpdate();
                }
                return null;
            }
        };

        assignTask.setOnSucceeded(e -> {
            showMessage(true, "Teacher assigned to course successfully!");
            resetForm();
        });

        assignTask.setOnFailed(e -> {
            Throwable ex = assignTask.getException();
            if (ex instanceof NumberFormatException) {
                showMessage(false, "Invalid ID. Please enter numeric values only.");
            } else if (ex.getCause() instanceof SQLIntegrityConstraintViolationException) {
                showMessage(false, "Error: This assignment may already exist, or one of the IDs is invalid.");
            } else {
                showMessage(false, "An unexpected error occurred: " + ex.getMessage());
            }
            ex.printStackTrace();
        });

        runTask(assignTask);
    }

    private void runTask(Task<?> task) {
        loadingIndicator.visibleProperty().bind(task.runningProperty());
        assignButton.disableProperty().bind(task.runningProperty());
        new Thread(task).start();
    }

    private void resetForm() {
        teacherIdField.clear();
        courseIdField.clear();
    }

    private void showMessage(boolean success, String text) {
        msgLabel.setText((success ? "✅ " : "❌ ") + text);
        msgLabel.setStyle(success ? "-fx-text-fill: #28A745; -fx-font-weight: bold;" : "-fx-text-fill: #DC3545; -fx-font-weight: bold;");
    }
}