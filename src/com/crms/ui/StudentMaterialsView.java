package com.crms.ui;

import com.crms.config.DB;
import com.crms.session.Session;
import com.crms.utils.AlertUtil;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class StudentMaterialsView extends VBox {

    private final TableView<StudentMaterialRow> table = new TableView<>();
    private final ObservableList<StudentMaterialRow> data = FXCollections.observableArrayList();
    private FilteredList<StudentMaterialRow> filteredData = new FilteredList<>(data, p -> true);
    private final ComboBox<CourseItem> courseComboBox = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final ProgressIndicator loadingIndicator = new ProgressIndicator();

    public StudentMaterialsView() {
        setPadding(new Insets(20));
        setStyle("-fx-background-color: #F4F6F8;");

        VBox card = new VBox(15);
        card.setPadding(new Insets(20));
        card.setStyle("-fx-background-color: white; -fx-border-radius: 8; -fx-background-radius: 8; -fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.08), 10, 0, 0, 4);");

        Label titleLabel = new Label("Browse Course Materials");
        titleLabel.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #333;");

        courseComboBox.setPromptText("Select a Course from Your Semester");
        courseComboBox.setPrefWidth(350);

        searchField.setPromptText("🔍 Search materials...");
        searchField.setPrefWidth(300);

        HBox filterBox = new HBox(20, new Label("Course:"), courseComboBox, new Label("Search:"), searchField);
        filterBox.setAlignment(Pos.CENTER_LEFT);

        StackPane tableContainer = new StackPane(table, loadingIndicator);
        loadingIndicator.setVisible(false);
        setupTable();

        card.getChildren().addAll(titleLabel, new Separator(), filterBox, tableContainer);
        VBox.setVgrow(tableContainer, Priority.ALWAYS);
        getChildren().add(card);

        setupActionListeners();
        loadCoursesForSemester();
    }

    private void setupTable() {
        table.setItems(filteredData);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(new Label("Select a course to see available materials."));

        TableColumn<StudentMaterialRow, String> titleCol = new TableColumn<>("Title");
        titleCol.setCellValueFactory(new PropertyValueFactory<>("title"));
        titleCol.setPrefWidth(300);

        TableColumn<StudentMaterialRow, String> teacherCol = new TableColumn<>("Uploaded by");
        teacherCol.setCellValueFactory(new PropertyValueFactory<>("teacher"));
        teacherCol.setPrefWidth(150);

        TableColumn<StudentMaterialRow, String> fileCol = new TableColumn<>("File Name");
        fileCol.setCellValueFactory(new PropertyValueFactory<>("file"));
        fileCol.setPrefWidth(250);

        TableColumn<StudentMaterialRow, Void> actionCol = new TableColumn<>("Action");
        actionCol.setPrefWidth(120);
        actionCol.setCellFactory(param -> new TableCell<>() {
            private final Button downloadBtn = new Button("⬇ Download");
            {
                downloadBtn.setStyle("-fx-background-color: #007BFF; -fx-text-fill: white; -fx-font-weight: bold;");
                downloadBtn.setOnAction(event -> downloadFile(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : downloadBtn);
                setAlignment(Pos.CENTER);
            }
        });

        table.getColumns().setAll(titleCol, teacherCol, fileCol, actionCol);
    }

    private void setupActionListeners() {
        courseComboBox.setOnAction(e -> {
            CourseItem selectedCourse = courseComboBox.getValue();
            if (selectedCourse != null) {
                loadMaterials(selectedCourse.getId());
            } else {
                data.clear();
            }
        });

        searchField.textProperty().addListener((obs, oldVal, newVal) -> {
            filteredData.setPredicate(material -> {
                if (newVal == null || newVal.isEmpty()) return true;
                String lowerCaseFilter = newVal.toLowerCase();
                return material.getTitle().toLowerCase().contains(lowerCaseFilter) ||
                        material.getTeacher().toLowerCase().contains(lowerCaseFilter);
            });
        });
    }

    private void runTask(Task<?> task) {
        loadingIndicator.visibleProperty().bind(task.runningProperty());
        table.disableProperty().bind(task.runningProperty());
        new Thread(task).start();
    }

    private void loadCoursesForSemester() {
        Task<ObservableList<CourseItem>> task = new Task<>() {
            @Override
            protected ObservableList<CourseItem> call() throws Exception {
                ObservableList<CourseItem> courses = FXCollections.observableArrayList();
                Integer semesterId = Session.assignedSemesterId;
                if (semesterId == null) return courses;

                String sql = "SELECT id, code, title FROM courses WHERE semester_id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, semesterId);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        courses.add(new CourseItem(rs.getInt("id"), rs.getString("code"), rs.getString("title")));
                    }
                }
                return courses;
            }
        };

        task.setOnSucceeded(e -> courseComboBox.setItems(task.getValue()));
        task.setOnFailed(e -> {
            e.getSource().getException().printStackTrace();
            AlertUtil.error("Failed to load courses for your semester.");
        });
        new Thread(task).start();
    }

    private void loadMaterials(int courseId) {
        Task<ObservableList<StudentMaterialRow>> task = new Task<>() {
            @Override
            protected ObservableList<StudentMaterialRow> call() throws Exception {
                ObservableList<StudentMaterialRow> list = FXCollections.observableArrayList();
                String sql = "SELECT m.title, m.original_file_name, m.file_path, u.name as teacher_name FROM materials m JOIN users u ON m.teacher_id=u.id WHERE m.course_id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, courseId);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        list.add(new StudentMaterialRow(
                                rs.getString("title"),
                                rs.getString("teacher_name"),
                                rs.getString("original_file_name"),
                                rs.getString("file_path")
                        ));
                    }
                }
                return list;
            }
        };

        task.setOnSucceeded(e -> {
            data.setAll(task.getValue());
            table.setPlaceholder(new Label(data.isEmpty() ? "No materials found for this course." : ""));
        });
        task.setOnFailed(e -> {
            e.getSource().getException().printStackTrace();
            AlertUtil.error("Failed to load materials for the selected course.");
        });
        runTask(task);
    }

    private void downloadFile(StudentMaterialRow row) {
        if (row == null || row.getPath() == null) {
            AlertUtil.error("Invalid file selection.");
            return;
        }
        Path sourcePath = Path.of(row.getPath());
        if (!Files.exists(sourcePath)) {
            AlertUtil.error("The requested file was not found. It may have been removed.");
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setTitle("Save Material");
        fc.setInitialFileName(row.getFile());
        File saveTo = fc.showSaveDialog(getScene().getWindow());
        if (saveTo != null) {
            Task<Void> downloadTask = new Task<>() {
                @Override
                protected Void call() throws Exception {
                    Files.copy(sourcePath, saveTo.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    return null;
                }
            };
            downloadTask.setOnSucceeded(e -> AlertUtil.info("File downloaded successfully: " + saveTo.getName()));
            downloadTask.setOnFailed(e -> AlertUtil.error("An error occurred during download: " + e.getSource().getException().getMessage()));
            new Thread(downloadTask).start();
        }
    }



    public static class StudentMaterialRow {
        private final String title, teacher, file, path;
        public StudentMaterialRow(String title, String teacher, String file, String path) {
            this.title = title; this.teacher = teacher; this.file = file; this.path = path;
        }
        public String getTitle() { return title; }
        public String getTeacher() { return teacher; }
        public String getFile() { return file; }
        public String getPath() { return path; }
    }

    private static class CourseItem {
        private final int id; private final String name;
        public CourseItem(int id, String code, String title) {
            this.id = id; this.name = code + " - " + title;
        }
        public int getId() { return id; }
        @Override public String toString() { return name; }
    }
}