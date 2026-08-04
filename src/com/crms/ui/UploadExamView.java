package com.crms.ui;

import com.crms.config.DB;
import com.crms.session.Session;
import com.crms.utils.AlertUtil;
import javafx.animation.FadeTransition;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Text;
import javafx.stage.FileChooser;
import javafx.util.Duration;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class UploadExamView extends VBox {

    private final ComboBox<CourseItem> courseComboBox = new ComboBox<>();
    private final TextField titleField = new TextField();
    private final Label semesterLabel = new Label();
    private final Label selectedFileNameLabel = new Label();
    private final Label selectedFileSizeLabel = new Label();
    private final Button removeFileButton = new Button("✖");
    private final HBox fileInfoBox = new HBox(10, selectedFileNameLabel, selectedFileSizeLabel, removeFileButton);
    private final Button uploadButton = new Button("⬆ Upload Exam");
    private final ProgressBar uploadProgressBar = new ProgressBar();
    private final Label successMessage = new Label();

    private File selectedFile;
    private Integer assignedSemesterId;

    public UploadExamView() {
        setPadding(new Insets(30));
        setAlignment(Pos.TOP_CENTER);
        setStyle("-fx-background-color: #F4F6F8;");

        VBox card = new VBox(25);
        card.setPadding(new Insets(30));
        card.setMaxWidth(600);
        card.setStyle("-fx-background-color: white; -fx-border-color: #E0E0E0; -fx-border-radius: 8; -fx-background-radius: 8; -fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 10, 0, 0, 5);");

        Text title = new Text("Upload Exam Question");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-fill: #2C3E50;");

        GridPane formGrid = createFormGrid();

        successMessage.setVisible(false);
        successMessage.setStyle("-fx-background-color: #D4EDDA; -fx-text-fill: #155724; -fx-padding: 10; -fx-background-radius: 5;");

        card.getChildren().addAll(title, new Separator(), formGrid, successMessage);
        getChildren().add(card);

        loadDataForCR();
    }

    private GridPane createFormGrid() {
        GridPane formGrid = new GridPane();
        formGrid.setVgap(15);
        formGrid.setHgap(15);

        semesterLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #333;");
        courseComboBox.setPromptText("Select a course for this semester");
        titleField.setPromptText("e.g., Midterm Exam Question");

        Button chooseFileButton = new Button("Choose File...");
        chooseFileButton.setOnAction(e -> handleChooseFile());

        selectedFileSizeLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #777;");
        removeFileButton.setStyle("-fx-background-color: transparent; -fx-text-fill: red; -fx-font-weight: bold; -fx-cursor: hand;");
        removeFileButton.setOnAction(e -> removeSelectedFile());
        fileInfoBox.setAlignment(Pos.CENTER_LEFT);
        fileInfoBox.setVisible(false);

        StackPane fileSelectorPane = new StackPane(chooseFileButton, fileInfoBox);
        fileSelectorPane.setAlignment(Pos.CENTER_LEFT);

        formGrid.add(new Label("Semester:"), 0, 0);
        formGrid.add(semesterLabel, 1, 0);
        formGrid.add(new Label("Course:"), 0, 1);
        formGrid.add(courseComboBox, 1, 1);
        formGrid.add(new Label("Exam Title:"), 0, 2);
        formGrid.add(titleField, 1, 2);
        formGrid.add(new Label("Exam File:"), 0, 3);
        formGrid.add(fileSelectorPane, 1, 3);

        uploadButton.setStyle("-fx-background-color: #007BFF; -fx-text-fill: white; -fx-font-weight: bold;");
        uploadButton.setOnAction(e -> handleUpload());

        uploadProgressBar.setVisible(false);
        uploadProgressBar.setMaxWidth(Double.MAX_VALUE);

        HBox buttonContainer = new HBox(uploadButton);
        buttonContainer.setAlignment(Pos.CENTER_RIGHT);

        VBox progressContainer = new VBox(5, uploadProgressBar);

        formGrid.add(buttonContainer, 1, 4);
        formGrid.add(progressContainer, 1, 5);

        return formGrid;
    }

    private void loadDataForCR() {
        assignedSemesterId = Session.assignedSemesterId;
        if (assignedSemesterId == null) {
            AlertUtil.error("No assigned semester found for this CR account.");
            this.setDisable(true);
            return;
        }

        Task<LoadDataResult> loadDataTask = new Task<>() {
            @Override
            protected LoadDataResult call() throws Exception {
                String semesterName = "";
                ObservableList<CourseItem> courses = FXCollections.observableArrayList();

                String semesterSql = "SELECT level, semester_part FROM semesters WHERE id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(semesterSql)) {
                    ps.setInt(1, assignedSemesterId);
                    ResultSet rs = ps.executeQuery();
                    if (rs.next()) {
                        semesterName = "Level-" + rs.getInt("level") + ", Semester-" + rs.getString("semester_part");
                    }
                }

                String coursesSql = "SELECT id, code, title FROM courses WHERE semester_id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(coursesSql)) {
                    ps.setInt(1, assignedSemesterId);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        courses.add(new CourseItem(rs.getInt("id"), rs.getString("code"), rs.getString("title")));
                    }
                }
                return new LoadDataResult(semesterName, courses);
            }
        };

        loadDataTask.setOnSucceeded(e -> {
            LoadDataResult result = loadDataTask.getValue();
            semesterLabel.setText(result.getSemesterName());
            courseComboBox.setItems(result.getCourses());
        });

        loadDataTask.setOnFailed(e -> {
            AlertUtil.error("Failed to load data for your semester.");
            loadDataTask.getException().printStackTrace();
        });

        new Thread(loadDataTask).start();
    }

    private void handleChooseFile() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select Exam File");
        File file = fileChooser.showOpenDialog(getScene().getWindow());

        if (file != null) {
            selectedFile = file;
            selectedFileNameLabel.setText(file.getName());
            selectedFileSizeLabel.setText(String.format("(%.2f MB)", (double) file.length() / (1024 * 1024)));
            fileInfoBox.setVisible(true);
        }
    }

    private void removeSelectedFile() {
        selectedFile = null;
        fileInfoBox.setVisible(false);
    }

    private void handleUpload() {
        if (selectedFile == null || titleField.getText().trim().isEmpty() || courseComboBox.getValue() == null) {
            AlertUtil.error("Please select a course, enter a title, and choose a file.");
            return;
        }

        Task<Void> uploadTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                Path storageDir = Path.of("storage", "exams", "semester_" + assignedSemesterId, "course_" + courseComboBox.getValue().getId());
                Files.createDirectories(storageDir);
                String uniqueFileName = System.currentTimeMillis() + "_" + selectedFile.getName();
                Path destinationPath = storageDir.resolve(uniqueFileName);

                try (FileChannel sourceChannel = new FileInputStream(selectedFile).getChannel();
                     FileChannel destChannel = new FileOutputStream(destinationPath.toFile()).getChannel()) {
                    long totalSize = sourceChannel.size();
                    long transferred = 0;
                    while (transferred < totalSize) {
                        transferred += destChannel.transferFrom(sourceChannel, transferred, sourceChannel.size() - transferred);
                        updateProgress(transferred, totalSize);
                    }
                }

                String sql = "INSERT INTO exam_questions (course_id, semester_id, uploaded_by, title, file_path, original_file_name) VALUES (?, ?, ?, ?, ?, ?)";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, courseComboBox.getValue().getId());
                    ps.setInt(2, assignedSemesterId);
                    ps.setInt(3, Session.userId);
                    ps.setString(4, titleField.getText().trim());
                    ps.setString(5, destinationPath.toString());
                    ps.setString(6, selectedFile.getName());
                    ps.executeUpdate();
                }
                return null;
            }
        };

        uploadTask.setOnSucceeded(e -> {
            showSuccessMessage("Exam question uploaded successfully!");
            resetForm();
        });
        uploadTask.setOnFailed(e -> {
            AlertUtil.error("Upload failed: " + e.getSource().getException().getMessage());
            uploadTask.getException().printStackTrace();
        });

        uploadProgressBar.progressProperty().bind(uploadTask.progressProperty());
        uploadProgressBar.visibleProperty().bind(uploadTask.runningProperty());
        uploadButton.disableProperty().bind(uploadTask.runningProperty());

        new Thread(uploadTask).start();
    }

    private void showSuccessMessage(String message) {
        successMessage.setText("✅ " + message);
        successMessage.setVisible(true);
        FadeTransition ft = new FadeTransition(Duration.millis(5000), successMessage);
        ft.setFromValue(1.0);
        ft.setToValue(0.0);
        ft.play();
    }

    private void resetForm() {
        courseComboBox.setValue(null);
        titleField.clear();
        removeSelectedFile();
    }



    private static class CourseItem {
        private final int id;
        private final String name;
        public CourseItem(int id, String code, String title) { this.id = id; this.name = code + " - " + title; }
        public int getId() { return id; }
        @Override public String toString() { return name; }
    }


    private static class LoadDataResult {
        private final String semesterName;
        private final ObservableList<CourseItem> courses;
        public LoadDataResult(String semesterName, ObservableList<CourseItem> courses) {
            this.semesterName = semesterName;
            this.courses = courses;
        }
        public String getSemesterName() { return semesterName; }
        public ObservableList<CourseItem> getCourses() { return courses; }
    }
}