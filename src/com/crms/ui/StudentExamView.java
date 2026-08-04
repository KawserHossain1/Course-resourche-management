package com.crms.ui;

import com.crms.config.DB;
import com.crms.utils.AlertUtil;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class StudentExamView extends VBox {

    private final TableView<StudentExamRow> table = new TableView<>();
    private final ObservableList<StudentExamRow> data = FXCollections.observableArrayList();
    private final ComboBox<SemesterItem> semesterComboBox = new ComboBox<>();
    private final ComboBox<CourseItem> courseComboBox = new ComboBox<>();
    private final ProgressIndicator loadingIndicator = new ProgressIndicator();

    public StudentExamView() {
        setPadding(new Insets(20));
        setStyle("-fx-background-color: #F4F6F8;");

        VBox card = new VBox(15);
        card.setPadding(new Insets(20));
        card.setStyle("-fx-background-color: white; -fx-border-radius: 8; -fx-background-radius: 8; -fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.08), 10, 0, 0, 4);");

        Label title = new Label("View Exam Questions");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #333;");

        HBox filterBox = new HBox(10, new Label("Semester:"), semesterComboBox, new Label("Course:"), courseComboBox);
        filterBox.setAlignment(Pos.CENTER_LEFT);
        semesterComboBox.setPromptText("Select Semester");
        courseComboBox.setPromptText("All Courses");
        courseComboBox.setDisable(true);

        StackPane tableContainer = new StackPane(table, loadingIndicator);
        loadingIndicator.setVisible(false);
        setupTable();

        card.getChildren().addAll(title, new Separator(), filterBox, tableContainer);
        VBox.setVgrow(tableContainer, Priority.ALWAYS);
        getChildren().add(card);

        setupActionListeners();
        loadSemesters();
    }

    private void setupTable() {
        table.setItems(data);
        table.setPlaceholder(new Label("Select a semester to load exam questions."));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        TableColumn<StudentExamRow, String> examTitleCol = new TableColumn<>("Exam Title");
        examTitleCol.setCellValueFactory(new PropertyValueFactory<>("examTitle"));
        TableColumn<StudentExamRow, String> courseTitleCol = new TableColumn<>("Course");
        courseTitleCol.setCellValueFactory(new PropertyValueFactory<>("courseTitle"));
        TableColumn<StudentExamRow, String> fileCol = new TableColumn<>("File Name");
        fileCol.setCellValueFactory(new PropertyValueFactory<>("fileName"));
        TableColumn<StudentExamRow, Void> downloadCol = new TableColumn<>("Download");
        downloadCol.setCellFactory(param -> new TableCell<>() {
            private final Button btn = new Button("⬇ Download");
            {
                btn.setStyle("-fx-background-color: #007BFF; -fx-text-fill: white; -fx-font-weight: bold;");
                btn.setOnAction(event -> downloadSelected(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : btn);
                setAlignment(Pos.CENTER);
            }
        });

        table.getColumns().setAll(examTitleCol, courseTitleCol, fileCol, downloadCol);
    }

    private void setupActionListeners() {
        semesterComboBox.setOnAction(e -> {
            SemesterItem selected = semesterComboBox.getValue();
            if (selected != null) {
                loadCoursesForSemester(selected.getId());
                loadExams(selected.getId(), null);
                courseComboBox.setDisable(false);
            } else {
                courseComboBox.setDisable(true);
                courseComboBox.getItems().clear();
                data.clear();
            }
        });

        courseComboBox.setOnAction(e -> {
            SemesterItem selectedSemester = semesterComboBox.getValue();
            if (selectedSemester != null) {
                CourseItem selectedCourse = courseComboBox.getValue();
                Integer courseId = (selectedCourse != null && selectedCourse.getId() != 0) ? selectedCourse.getId() : null;
                loadExams(selectedSemester.getId(), courseId);
            }
        });
    }

    private void runTask(Task<?> task) {
        loadingIndicator.visibleProperty().bind(task.runningProperty());
        table.disableProperty().bind(task.runningProperty());
        new Thread(task).start();
    }

    private void loadSemesters() {
        Task<ObservableList<SemesterItem>> task = new Task<>() {
            @Override
            protected ObservableList<SemesterItem> call() throws Exception {
                ObservableList<SemesterItem> list = FXCollections.observableArrayList();
                String sql = "SELECT id, level, semester_part FROM semesters ORDER BY level, semester_part";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        list.add(new SemesterItem(rs.getInt("id"), rs.getInt("level"), rs.getString("semester_part")));
                    }
                }
                return list;
            }
        };
        task.setOnSucceeded(e -> semesterComboBox.setItems(task.getValue()));
        task.setOnFailed(e -> e.getSource().getException().printStackTrace());
        new Thread(task).start();
    }

    private void loadCoursesForSemester(int semesterId) {
        Task<ObservableList<CourseItem>> task = new Task<>() {
            @Override
            protected ObservableList<CourseItem> call() throws Exception {
                ObservableList<CourseItem> list = FXCollections.observableArrayList();
                list.add(new CourseItem(0, "All Courses"));
                String sql = "SELECT id, code, title FROM courses WHERE semester_id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, semesterId);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        list.add(new CourseItem(rs.getInt("id"), rs.getString("code") + " - " + rs.getString("title")));
                    }
                }
                return list;
            }
        };
        task.setOnSucceeded(e -> {
            courseComboBox.setItems(task.getValue());
            if (!task.getValue().isEmpty()) {
                courseComboBox.setValue(task.getValue().getFirst());
            }
        });
        task.setOnFailed(e -> e.getSource().getException().printStackTrace());
        new Thread(task).start();
    }

    private void loadExams(int semesterId, Integer courseId) {
        Task<ObservableList<StudentExamRow>> task = new Task<>() {
            @Override
            protected ObservableList<StudentExamRow> call() throws Exception {
                ObservableList<StudentExamRow> list = FXCollections.observableArrayList();
                StringBuilder sql = new StringBuilder("SELECT eq.title AS exam_title, eq.original_file_name, eq.file_path, CONCAT(c.code, ' - ', c.title) AS course_full_title FROM exam_questions eq JOIN courses c ON eq.course_id = c.id WHERE eq.semester_id = ?");
                if (courseId != null) {
                    sql.append(" AND eq.course_id = ?");
                }
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql.toString())) {
                    ps.setInt(1, semesterId);
                    if (courseId != null) ps.setInt(2, courseId);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        list.add(new StudentExamRow(rs.getString("exam_title"), rs.getString("course_full_title"), rs.getString("original_file_name"), rs.getString("file_path")));
                    }
                }
                return list;
            }
        };
        task.setOnSucceeded(e -> {
            data.setAll(task.getValue());
            table.setPlaceholder(new Label("No exam questions found for the selected criteria."));
        });
        task.setOnFailed(e -> {
            AlertUtil.error("Failed to load exam questions.");
            e.getSource().getException().printStackTrace();
        });
        runTask(task);
    }

    private void downloadSelected(StudentExamRow row) {
        if (row == null) return;
        FileChooser fc = new FileChooser();
        fc.setInitialFileName(row.getFileName());
        File saveTo = fc.showSaveDialog(getScene().getWindow());
        if (saveTo == null) return;

        Task<Void> downloadTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                Files.copy(Path.of(row.getPath()), saveTo.toPath(), StandardCopyOption.REPLACE_EXISTING);
                return null;
            }
        };
        downloadTask.setOnSucceeded(e -> AlertUtil.info("Download successful!"));
        downloadTask.setOnFailed(e -> {
            AlertUtil.error("Download failed: " + e.getSource().getException().getMessage());
            e.getSource().getException().printStackTrace();
        });
        new Thread(downloadTask).start();
    }


    public static class StudentExamRow {
        private final String examTitle, courseTitle, fileName, path;
        public StudentExamRow(String examTitle, String courseTitle, String fileName, String path) {
            this.examTitle = examTitle; this.courseTitle = courseTitle; this.fileName = fileName; this.path = path;
        }
        public String getExamTitle() { return examTitle; }
        public String getCourseTitle() { return courseTitle; }
        public String getFileName() { return fileName; }
        public String getPath() { return path; }
    }

    private static class SemesterItem {
        private final int id; private final String name;
        public SemesterItem(int id, int level, String part) {
            this.id = id; this.name = "Level-" + level + ", Semester-" + part;
        }
        public int getId() { return id; }
        @Override public String toString() { return name; }
    }

    private static class CourseItem {
        private final int id; private final String name;
        public CourseItem(int id, String name) {
            this.id = id; this.name = name;
        }
        public int getId() { return id; }
        @Override public String toString() { return name; }
    }
}