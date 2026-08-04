package com.crms.ui;

import com.crms.config.DB;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*; // <-- এই লাইনটি ColumnConstraints, Priority, ইত্যাদি import করবে
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.SQLIntegrityConstraintViolationException;

public class AddCourseView extends VBox {

    private final TextField codeField = new TextField();
    private final TextField nameField = new TextField();
    private final TextField creditField = new TextField();
    private final ComboBox<SemesterItem> semesterComboBox = new ComboBox<>();
    private final Label msgLabel = new Label();
    private final Button saveButton = new Button("💾 Save Course");
    private final ProgressIndicator loadingIndicator = new ProgressIndicator();

    public AddCourseView() {
        setPadding(new Insets(30));
        setAlignment(Pos.TOP_CENTER);
        setStyle("-fx-background-color: #F4F6F8;");

        VBox card = new VBox(25);
        card.setPadding(new Insets(30));
        card.setMaxWidth(600);
        card.setStyle("-fx-background-color: white; -fx-border-color: #E0E0E0; -fx-border-radius: 8; -fx-background-radius: 8; -fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 10, 0, 0, 5);");

        Text title = new Text("Add New Course");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-fill: #2C3E50;");
        Text subtitle = new Text("Fill in the details below to add a new course to the curriculum.");
        subtitle.setStyle("-fx-font-size: 14px; -fx-fill: #555;");
        VBox titleBox = new VBox(5, title, subtitle);

        GridPane formGrid = createFormGrid();
        msgLabel.setWrapText(true);

        card.getChildren().addAll(titleBox, new Separator(), formGrid, msgLabel);
        getChildren().add(card);

        saveButton.setOnAction(e -> saveCourse());
    }

    private GridPane createFormGrid() {
        GridPane formGrid = new GridPane();
        formGrid.setVgap(15);
        formGrid.setHgap(15);

        codeField.setPromptText("e.g., CSE101");
        nameField.setPromptText("e.g., Introduction to Programming");
        creditField.setPromptText("e.g., 3.0 or 3");
        semesterComboBox.setPromptText("Select a semester");

        codeField.setMaxWidth(Double.MAX_VALUE);
        nameField.setMaxWidth(Double.MAX_VALUE);
        creditField.setMaxWidth(Double.MAX_VALUE);
        semesterComboBox.setMaxWidth(Double.MAX_VALUE);

        loadSemesters(semesterComboBox);

        formGrid.add(createRequiredLabel("Course Code"), 0, 0);
        formGrid.add(codeField, 1, 0);
        formGrid.add(createRequiredLabel("Course Title"), 0, 1);
        formGrid.add(nameField, 1, 1);
        formGrid.add(createRequiredLabel("Credit"), 0, 2);
        formGrid.add(creditField, 1, 2);
        formGrid.add(createRequiredLabel("Semester"), 0, 3);
        formGrid.add(semesterComboBox, 1, 3);

        String idleStyle = "-fx-background-color: #28A745; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 8 15;";
        String hoverStyle = "-fx-background-color: #218838; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 8 15;";
        saveButton.setStyle(idleStyle);
        saveButton.setOnMouseEntered(e -> saveButton.setStyle(hoverStyle));
        saveButton.setOnMouseExited(e -> saveButton.setStyle(idleStyle));

        loadingIndicator.setPrefSize(20, 20);
        loadingIndicator.setVisible(false);
        StackPane buttonStack = new StackPane(saveButton, loadingIndicator);

        HBox buttonContainer = new HBox(buttonStack);
        buttonContainer.setAlignment(Pos.CENTER_RIGHT);
        formGrid.add(buttonContainer, 1, 4);

        ColumnConstraints col1 = new ColumnConstraints();
        col1.setPrefWidth(120);
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setHgrow(Priority.ALWAYS);
        formGrid.getColumnConstraints().addAll(col1, col2);

        return formGrid;
    }

    private TextFlow createRequiredLabel(String text) {
        Text labelText = new Text(text);
        Text requiredMark = new Text(" *");
        requiredMark.setFill(Color.RED);
        return new TextFlow(labelText, requiredMark);
    }

    private void saveCourse() {
        if (codeField.getText().trim().isEmpty() || nameField.getText().trim().isEmpty() || creditField.getText().trim().isEmpty() || semesterComboBox.getValue() == null) {
            showMessage(false, "Please fill all required fields.");
            return;
        }

        Task<Void> saveTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                Double.parseDouble(creditField.getText().trim());
                String sql = "INSERT INTO courses (code, title, credit, semester_id) VALUES (?, ?, ?, ?)";
                try (Connection con = DB.getConnection();
                     PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setString(1, codeField.getText().trim().toUpperCase());
                    ps.setString(2, nameField.getText().trim());
                    ps.setDouble(3, Double.parseDouble(creditField.getText().trim()));
                    ps.setInt(4, semesterComboBox.getValue().getId());
                    ps.executeUpdate();
                }
                return null;
            }
        };

        saveTask.setOnSucceeded(e -> {
            showMessage(true, "Course '" + codeField.getText().trim().toUpperCase() + "' added successfully!");
            resetForm();
        });

        saveTask.setOnFailed(e -> {
            Throwable ex = saveTask.getException();
            if (ex instanceof NumberFormatException) {
                showMessage(false, "Invalid Credit. Please enter a numeric value (e.g., 3 or 1.5).");
            } else if (ex.getCause() instanceof SQLIntegrityConstraintViolationException) {
                showMessage(false, "Duplicate Entry. A course with this code already exists.");
            } else {
                showMessage(false, "Database Error: " + ex.getMessage());
            }
            ex.printStackTrace();
        });

        runTask(saveTask);
    }

    private void runTask(Task<?> task) {
        loadingIndicator.visibleProperty().bind(task.runningProperty());
        saveButton.disableProperty().bind(task.runningProperty());
        new Thread(task).start();
    }

    private void resetForm() {
        codeField.clear(); nameField.clear(); creditField.clear();
        semesterComboBox.setValue(null);
    }

    private void showMessage(boolean success, String text) {
        msgLabel.setText((success ? "✅ " : "❌ ") + text);
        msgLabel.setStyle(success ? "-fx-text-fill: #28A745; -fx-font-weight: bold;" : "-fx-text-fill: #DC3545; -fx-font-weight: bold;");
    }

    private void loadSemesters(ComboBox<SemesterItem> comboBox) {
        String sql = "SELECT id, level, semester_part FROM semesters ORDER BY level, semester_part";
        try (Connection con = DB.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                comboBox.getItems().add(new SemesterItem(rs.getInt("id"), rs.getInt("level"), rs.getString("semester_part")));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    private static class SemesterItem {
        private final int id;
        private final String name;

        public SemesterItem(int id, int level, String semesterPart) {
            this.id = id;
            this.name = "Level-" + level + ", Semester-" + semesterPart;
        }

        public int getId() {
            return id;
        }

        @Override
        public String toString() {
            return name;
        }
    }
}