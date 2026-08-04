package com.crms.ui;

import com.crms.config.DB;
import com.crms.session.Session;
import com.crms.utils.AlertUtil;
import javafx.animation.FadeTransition;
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

public class UploadMaterialView extends VBox {


    private final ComboBox<CourseItem> courseComboBox = new ComboBox<>();
    private final TextField titleField = new TextField();
    private final Label selectedFileNameLabel = new Label();
    private final Label selectedFileSizeLabel = new Label();
    private final Button removeFileButton = new Button("✖");
    private final HBox fileInfoBox = new HBox(10, selectedFileNameLabel, selectedFileSizeLabel, removeFileButton);
    private final Button uploadButton = new Button("⬆ Upload Material");
    private final ProgressBar uploadProgressBar = new ProgressBar();
    private final Label successMessage = new Label();

    private File selectedFile;

    public UploadMaterialView() {
        setPadding(new Insets(30));
        setAlignment(Pos.TOP_CENTER);
        setStyle("-fx-background-color: #F4F6F8;");

        VBox card = new VBox(25);
        card.setPadding(new Insets(30));
        card.setMaxWidth(600);
        card.setStyle("-fx-background-color: white; -fx-border-color: #E0E0E0; -fx-border-radius: 8; -fx-background-radius: 8; -fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 10, 0, 0, 5);");

        Text title = new Text("Upload Course Material");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-fill: #2C3E50;");

        GridPane formGrid = createFormGrid();

        successMessage.setVisible(false);
        successMessage.setStyle("-fx-background-color: #D4EDDA; -fx-text-fill: #155724; -fx-padding: 10; -fx-background-radius: 5;");

        card.getChildren().addAll(title, new Separator(), formGrid, successMessage);
        getChildren().add(card);
    }

    private GridPane createFormGrid() {
        GridPane formGrid = new GridPane();
        formGrid.setVgap(15);
        formGrid.setHgap(15);

        courseComboBox.setPromptText("Select an assigned course");
        loadAssignedCourses();

        titleField.setPromptText("e.g., Lecture 1: Introduction to OOP");

        Button chooseFileButton = new Button("Choose File...");
        chooseFileButton.setOnAction(e -> handleChooseFile());

        selectedFileSizeLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #777;");
        removeFileButton.setStyle("-fx-background-color: transparent; -fx-text-fill: red; -fx-font-weight: bold; -fx-cursor: hand;");
        removeFileButton.setOnAction(e -> removeSelectedFile());
        fileInfoBox.setAlignment(Pos.CENTER_LEFT);
        fileInfoBox.setVisible(false);

        StackPane fileSelectorPane = new StackPane(chooseFileButton, fileInfoBox);
        fileSelectorPane.setAlignment(Pos.CENTER_LEFT);

        formGrid.add(new Label("Course:"), 0, 0);
        formGrid.add(courseComboBox, 1, 0);
        formGrid.add(new Label("Material Title:"), 0, 1);
        formGrid.add(titleField, 1, 1);
        formGrid.add(new Label("File:"), 0, 2);
        formGrid.add(fileSelectorPane, 1, 2);

        uploadButton.setStyle("-fx-background-color: #007BFF; -fx-text-fill: white; -fx-font-weight: bold;");
        uploadButton.setOnAction(e -> handleUpload());

        uploadProgressBar.setVisible(false);
        uploadProgressBar.setMaxWidth(Double.MAX_VALUE);

        HBox buttonContainer = new HBox(uploadButton);
        buttonContainer.setAlignment(Pos.CENTER_RIGHT);

        VBox progressContainer = new VBox(5, uploadProgressBar);

        formGrid.add(buttonContainer, 1, 3);
        formGrid.add(progressContainer, 1, 4);

        return formGrid;
    }

    private void handleChooseFile() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select Material File");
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
                Path storageDir = Path.of("storage", "materials", "course_" + courseComboBox.getValue().getId());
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

                String sql = "INSERT INTO materials (course_id, teacher_id, title, file_path, original_file_name) VALUES (?, ?, ?, ?, ?)";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, courseComboBox.getValue().getId());
                    ps.setInt(2, Session.userId);
                    ps.setString(3, titleField.getText().trim());
                    ps.setString(4, destinationPath.toString());
                    ps.setString(5, selectedFile.getName());
                    ps.executeUpdate();
                }
                return null;
            }
        };

        uploadTask.setOnSucceeded(e -> {
            showSuccessMessage("Material uploaded successfully!");
            resetForm();
        });
        uploadTask.setOnFailed(e -> {
            AlertUtil.error("Upload failed: " + e.getSource().getException().getMessage());
            e.getSource().getException().printStackTrace();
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

    private void loadAssignedCourses() {
        String sql = "SELECT c.id, c.code, c.title " +
                "FROM courses c " +
                "JOIN teacher_course tc ON c.id = tc.course_id " +
                "WHERE tc.teacher_id = ?";
        try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, Session.userId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                courseComboBox.getItems().add(new CourseItem(rs.getInt("id"), rs.getString("code"), rs.getString("title")));
            }
        } catch (Exception e) {
            e.printStackTrace();
            AlertUtil.error("Could not load assigned courses.");
        }
    }

    private static class CourseItem {
        private final int id;
        private final String name;
        public CourseItem(int id, String code, String title) { this.id = id; this.name = code + " - " + title; }
        public int getId() { return id; }
        @Override public String toString() { return name; }
    }
}