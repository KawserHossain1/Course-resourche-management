package com.crms.ui;

import com.crms.config.DB;
import com.crms.session.Session;
import com.crms.utils.AlertUtil;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;

public class MyMaterialsView extends VBox {

    private final TableView<MaterialRow> table = new TableView<>();
    private final ObservableList<MaterialRow> data = FXCollections.observableArrayList();
    private final ProgressIndicator loadingIndicator = new ProgressIndicator();

    private final ComboBox<SemesterItem> semesterComboBox = new ComboBox<>();
    private final ComboBox<CourseItem> courseComboBox = new ComboBox<>();

    public MyMaterialsView() {
        setPadding(new Insets(20));
        setSpacing(15);
        setStyle("-fx-background-color: #FFFFFF;");

        Label title = new Label("My Uploaded Materials");
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");

        HBox filterBox = new HBox(15, new Label("Filter by:"), semesterComboBox, courseComboBox);
        filterBox.setAlignment(Pos.CENTER_LEFT);
        semesterComboBox.setPromptText("Select a Semester");
        courseComboBox.setPromptText("Select a Course");
        courseComboBox.setDisable(true);

        loadingIndicator.setVisible(false);
        StackPane tableContainer = new StackPane(table, loadingIndicator);
        VBox.setVgrow(tableContainer, Priority.ALWAYS);

        setupTable();
        setupFilterActions();
        loadSemestersForTeacher();

        getChildren().addAll(title, filterBox, tableContainer);
    }

    private void setupTable() {
        table.setItems(data);
        table.setPlaceholder(new Label("Select a semester and course to view materials."));

        TableColumn<MaterialRow, String> titleCol = new TableColumn<>("Title");
        titleCol.setCellValueFactory(new PropertyValueFactory<>("title"));
        titleCol.setPrefWidth(400);

        TableColumn<MaterialRow, String> fileCol = new TableColumn<>("File Name");
        fileCol.setCellValueFactory(new PropertyValueFactory<>("file"));
        fileCol.setPrefWidth(300);

        TableColumn<MaterialRow, Void> actionCol = new TableColumn<>("Actions");
        actionCol.setPrefWidth(100);
        actionCol.setCellFactory(param -> new TableCell<>() {
            private final Button deleteButton = new Button("Delete");
            {
                deleteButton.setStyle("-fx-background-color: #E53935; -fx-text-fill: white;");
                deleteButton.setOnAction(event -> {
                    MaterialRow material = getTableView().getItems().get(getIndex());
                    Alert confirmationAlert = new Alert(Alert.AlertType.CONFIRMATION);
                    confirmationAlert.setTitle("Confirm Deletion");
                    confirmationAlert.setHeaderText("Delete Material: " + material.getTitle());
                    confirmationAlert.setContentText("Are you sure? This action cannot be undone.");
                    Optional<ButtonType> result = confirmationAlert.showAndWait();
                    if (result.isPresent() && result.get() == ButtonType.OK) {
                        deleteMaterialFromDB(material.getId());
                    }
                });
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) setGraphic(null);
                else { setGraphic(deleteButton); setAlignment(Pos.CENTER); }
            }
        });

        table.getColumns().addAll(titleCol, fileCol, actionCol);
    }

    private void setupFilterActions() {
        semesterComboBox.setOnAction(e -> {
            SemesterItem selectedSemester = semesterComboBox.getValue();
            if (selectedSemester != null) {
                loadCoursesForTeacher(selectedSemester.getId());
                courseComboBox.setDisable(false);
                data.clear();
            } else {
                courseComboBox.setDisable(true);
                courseComboBox.getItems().clear();
                data.clear();
            }
        });

        courseComboBox.setOnAction(e -> {
            CourseItem selectedCourse = courseComboBox.getValue();
            if (selectedCourse != null) {
                loadMaterials(selectedCourse.getId());
            }
        });
    }

    private void deleteMaterialFromDB(int materialId) {
        Task<Boolean> deleteTask = new Task<>() {
            @Override
            protected Boolean call() throws Exception {
                String sql = "DELETE FROM materials WHERE id = ? AND teacher_id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, materialId);
                    ps.setInt(2, Session.userId);
                    return ps.executeUpdate() > 0;
                }
            }
        };
        deleteTask.setOnSucceeded(e -> {
            if (deleteTask.getValue()) {
                AlertUtil.info("Material deleted successfully.");
                if (courseComboBox.getValue() != null) {
                    loadMaterials(courseComboBox.getValue().getId());
                }
            } else {
                AlertUtil.error("Could not delete the material.");
            }
        });
        deleteTask.setOnFailed(e -> {
            AlertUtil.error("Database error: " + e.getSource().getException().getMessage());
            e.getSource().getException().printStackTrace();
        });
        runTask(deleteTask);
    }

    private void loadMaterials(int courseId) {
        Task<ObservableList<MaterialRow>> loadTask = new Task<>() {
            @Override
            protected ObservableList<MaterialRow> call() throws Exception {
                ObservableList<MaterialRow> list = FXCollections.observableArrayList();
                String sql = "SELECT id, title, original_file_name FROM materials WHERE teacher_id = ? AND course_id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, Session.userId);
                    ps.setInt(2, courseId);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        list.add(new MaterialRow(rs.getInt("id"), rs.getString("title"), rs.getString("original_file_name")));
                    }
                }
                return list;
            }
        };
        loadTask.setOnSucceeded(e -> data.setAll(loadTask.getValue()));
        loadTask.setOnFailed(e -> {
            AlertUtil.error("Failed to load materials: " + e.getSource().getException().getMessage());
            e.getSource().getException().printStackTrace();
        });
        runTask(loadTask);
    }

    private void loadSemestersForTeacher() {
        Task<ObservableList<SemesterItem>> loadTask = new Task<>() {
            @Override
            protected ObservableList<SemesterItem> call() throws Exception {
                ObservableList<SemesterItem> list = FXCollections.observableArrayList();
                String sql = "SELECT DISTINCT s.id, s.level, s.semester_part FROM semesters s " +
                        "JOIN courses c ON s.id = c.semester_id " +
                        "JOIN teacher_course tc ON c.id = tc.course_id " +
                        "WHERE tc.teacher_id = ? ORDER BY s.level, s.semester_part";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, Session.userId);
                    ResultSet rs = ps.executeQuery();
                    while(rs.next()){
                        list.add(new SemesterItem(rs.getInt("id"), rs.getInt("level"), rs.getString("semester_part")));
                    }
                }
                return list;
            }
        };
        loadTask.setOnSucceeded(e -> semesterComboBox.setItems(loadTask.getValue()));
        loadTask.setOnFailed(e -> e.getSource().getException().printStackTrace());
        new Thread(loadTask).start();
    }

    private void loadCoursesForTeacher(int semesterId) {
        Task<ObservableList<CourseItem>> loadTask = new Task<>() {
            @Override
            protected ObservableList<CourseItem> call() throws Exception {
                ObservableList<CourseItem> list = FXCollections.observableArrayList();
                String sql = "SELECT c.id, c.code, c.title FROM courses c " +
                        "JOIN teacher_course tc ON c.id = tc.course_id " +
                        "WHERE tc.teacher_id = ? AND c.semester_id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, Session.userId);
                    ps.setInt(2, semesterId);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        list.add(new CourseItem(rs.getInt("id"), rs.getString("code"), rs.getString("title")));
                    }
                }
                return list;
            }
        };
        loadTask.setOnSucceeded(e -> courseComboBox.setItems(loadTask.getValue()));
        loadTask.setOnFailed(e -> e.getSource().getException().printStackTrace());
        new Thread(loadTask).start();
    }

    private void runTask(Task<?> task) {
        loadingIndicator.visibleProperty().bind(task.runningProperty());
        table.disableProperty().bind(task.runningProperty());
        new Thread(task).start();
    }


    public static class MaterialRow {
        private final int id;
        private final String title;
        private final String file;
        public MaterialRow(int id, String title, String file) {
            this.id = id; this.title = title; this.file = file;
        }
        public int getId() { return id; }
        public String getTitle() { return title; }
        public String getFile() { return file; }
    }

    private static class SemesterItem {
        private final int id;
        private final String name;
        public SemesterItem(int id, int level, String part) {
            this.id = id; this.name = "Level-" + level + ", Semester-" + part;
        }
        public int getId() { return id; }
        @Override public String toString() { return name; }
    }

    private static class CourseItem {
        private final int id;
        private final String name;
        public CourseItem(int id, String code, String title) {
            this.id = id; this.name = code + " - " + title;
        }
        public int getId() { return id; }
        @Override public String toString() { return name; }
    }
}