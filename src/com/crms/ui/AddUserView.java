package com.crms.ui;

import com.crms.config.DB;
import com.crms.utils.HashUtil;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.sql.*;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;
import java.util.List;

public class AddUserView extends VBox {

    private final TextField nameField = new TextField();
    private final TextField emailField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final ComboBox<String> roleComboBox = new ComboBox<>();
    private final ComboBox<SemesterItem> semesterComboBox = new ComboBox<>();
    private final Label msgLabel = new Label();
    private final Button saveButton = new Button("💾 Save User");
    private final ProgressIndicator loadingIndicator = new ProgressIndicator();

    public AddUserView() {
        setPadding(new Insets(30));
        setAlignment(Pos.TOP_CENTER);
        setStyle("-fx-background-color: #F4F6F8;");

        VBox card = new VBox(25);
        card.setPadding(new Insets(30));
        card.setMaxWidth(600);
        card.setStyle("-fx-background-color: white; -fx-border-color: #E0E0E0; -fx-border-radius: 8; -fx-background-radius: 8; -fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 10, 0, 0, 5);");

        Text title = new Text("Add New User");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-fill: #2C3E50;");
        Text subtitle = new Text("Create a new account for an Admin, Teacher, Student, or CR.");
        subtitle.setStyle("-fx-font-size: 14px; -fx-fill: #555;");
        VBox titleBox = new VBox(5, title, subtitle);

        GridPane formGrid = createFormGrid();
        msgLabel.setWrapText(true);

        card.getChildren().addAll(titleBox, new Separator(), formGrid, msgLabel);
        getChildren().add(card);

        saveButton.setOnAction(e -> saveUser());
    }

    private GridPane createFormGrid() {
        GridPane formGrid = new GridPane();
        formGrid.setVgap(15);
        formGrid.setHgap(15);

        nameField.setPromptText("Enter user's full name");
        emailField.setPromptText("Enter a valid email address");
        passwordField.setPromptText("Enter a strong password");

        roleComboBox.getItems().addAll("ADMIN", "TEACHER", "STUDENT", "CR");
        roleComboBox.setPromptText("Select a role");

        semesterComboBox.setPromptText("Select a semester for the user");
        loadSemesters(semesterComboBox);

        Label semesterLabel = new Label("Semester:");
        semesterLabel.setVisible(false);
        semesterComboBox.setVisible(false);


        roleComboBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            boolean isStudentOrCr = "STUDENT".equals(newVal) || "CR".equals(newVal);
            semesterLabel.setVisible(isStudentOrCr);
            semesterComboBox.setVisible(isStudentOrCr);
        });

        formGrid.add(createRequiredLabel("Full Name"), 0, 0);
        formGrid.add(nameField, 1, 0);
        formGrid.add(createRequiredLabel("Email"), 0, 1);
        formGrid.add(emailField, 1, 1);
        formGrid.add(createRequiredLabel("Password"), 0, 2);
        formGrid.add(passwordField, 1, 2);
        formGrid.add(createRequiredLabel("Role"), 0, 3);
        formGrid.add(roleComboBox, 1, 3);
        formGrid.add(semesterLabel, 0, 4);
        formGrid.add(semesterComboBox, 1, 4);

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
        formGrid.add(buttonContainer, 1, 5);

        ColumnConstraints col1 = new ColumnConstraints(); col1.setPrefWidth(120);
        ColumnConstraints col2 = new ColumnConstraints(); col2.setHgrow(Priority.ALWAYS);
        formGrid.getColumnConstraints().addAll(col1, col2);

        return formGrid;
    }

    private TextFlow createRequiredLabel(String text) {
        Text labelText = new Text(text);
        Text requiredMark = new Text(" *");
        requiredMark.setFill(Color.RED);
        return new TextFlow(labelText, requiredMark);
    }

    private void saveUser() {
        String name = nameField.getText().trim();
        String email = emailField.getText().trim();
        String password = passwordField.getText();
        String role = roleComboBox.getValue();
        SemesterItem semester = semesterComboBox.getValue();

        if (name.isEmpty() || email.isEmpty() || password.isEmpty() || role == null) {
            showMessage(false, "Please fill all required fields.");
            return;
        }
        if (("STUDENT".equals(role) || "CR".equals(role)) && semester == null) {
            showMessage(false, "Please select a semester for the Student or CR.");
            return;
        }

        Task<Void> saveTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                try (Connection con = DB.getConnection()) {
                    con.setAutoCommit(false);

                    long newUserId = -1;

                    String userSql = "INSERT INTO users (name, email, password_hash, role, assigned_semester_id) VALUES (?, ?, ?, ?, ?)";
                    try (PreparedStatement psUser = con.prepareStatement(userSql, Statement.RETURN_GENERATED_KEYS)) {
                        psUser.setString(1, name);
                        psUser.setString(2, email);
                        psUser.setString(3, HashUtil.sha256(password));
                        psUser.setString(4, role);
                        if (("STUDENT".equals(role) || "CR".equals(role)) && semester != null) {
                            psUser.setInt(5, semester.getId());
                        } else {
                            psUser.setNull(5, Types.INTEGER);
                        }
                        psUser.executeUpdate();

                        ResultSet keys = psUser.getGeneratedKeys();
                        if (keys.next()) {
                            newUserId = keys.getLong(1);
                        } else {
                            throw new SQLException("Creating user failed, no ID obtained.");
                        }
                    }


                    if (newUserId != -1 && ("STUDENT".equals(role) || "CR".equals(role))) {
                        List<Integer> courseIds = getCourseIdsForSemester(con, semester.getId());

                        if (!courseIds.isEmpty()) {
                            String enrollSql = "INSERT INTO enrollments (student_id, course_id) VALUES (?, ?)";
                            try (PreparedStatement psEnroll = con.prepareStatement(enrollSql)) {
                                for (Integer courseId : courseIds) {
                                    psEnroll.setLong(1, newUserId);
                                    psEnroll.setInt(2, courseId);
                                    psEnroll.addBatch();
                                }
                                psEnroll.executeBatch();
                            }
                        }
                    }

                    con.commit();
                } catch (SQLException e) {

                    throw e;
                }
                return null;
            }
        };

        saveTask.setOnSucceeded(e -> {
            showMessage(true, "User '" + name + "' created and auto-enrolled successfully!");
            resetForm();
        });

        saveTask.setOnFailed(e -> {
            Throwable ex = saveTask.getException();
            if (ex.getCause() instanceof SQLIntegrityConstraintViolationException) {
                showMessage(false, "Duplicate Email. A user with this email already exists.");
            } else {
                showMessage(false, "Database Error: " + ex.getMessage());
            }
            ex.printStackTrace();
        });

        runTask(saveTask);
    }


    private List<Integer> getCourseIdsForSemester(Connection con, int semesterId) throws SQLException {
        List<Integer> courseIds = new ArrayList<>();
        String sql = "SELECT id FROM courses WHERE semester_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, semesterId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                courseIds.add(rs.getInt("id"));
            }
        }
        return courseIds;
    }

    private void runTask(Task<?> task) {
        loadingIndicator.visibleProperty().bind(task.runningProperty());
        saveButton.disableProperty().bind(task.runningProperty());
        new Thread(task).start();
    }

    private void resetForm() {
        nameField.clear(); emailField.clear(); passwordField.clear();
        roleComboBox.setValue(null); semesterComboBox.setValue(null);
    }

    private void showMessage(boolean success, String text) {
        msgLabel.setText((success ? "✅ " : "❌ ") + text);
        msgLabel.setStyle(success ? "-fx-text-fill: #28A745; -fx-font-weight: bold;" : "-fx-text-fill: #DC3545; -fx-font-weight: bold;");
    }

    private void loadSemesters(ComboBox<SemesterItem> comboBox) {
        String sql = "SELECT id, level, semester_part FROM semesters ORDER BY level, semester_part";
        try (Connection con = DB.getConnection(); Statement st = con.createStatement(); ResultSet rs = st.executeQuery(sql)) {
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

        public SemesterItem(int id, int level, String part) {
            this.id = id;
            this.name = "Level-" + level + ", Semester-" + part;
        }
        public int getId() { return id; }
        @Override public String toString() { return name; }
    }
}