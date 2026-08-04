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
import javafx.scene.text.Text;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.text.DecimalFormat;
import java.time.format.DateTimeFormatter;

public class ViewSubmissionsView extends BorderPane {

    private final TableView<SubmissionRow> submissionTable = new TableView<>();
    private final ObservableList<SubmissionRow> submissionList = FXCollections.observableArrayList();
    private final ComboBox<CourseItem> courseComboBox = new ComboBox<>();
    private final ComboBox<AssignmentItem> assignmentComboBox = new ComboBox<>();

    private final Label studentNameLabel = new Label("N/A");
    private final Label studentIdLabel = new Label("N/A");
    private final Label submissionDateLabel = new Label("N/A");
    private final TextField gradeField = new TextField();
    private final TextArea feedbackArea = new TextArea();
    private final Button viewSubmissionBtn = new Button("📄 View Submitted File");
    private final Button saveGradeBtn = new Button("💾 Save Grade");

    private final Label totalSubmissionsLabel = new Label("0");
    private final Label averageGradeLabel = new Label("0.00");

    private final ProgressIndicator tableLoadingIndicator = new ProgressIndicator();
    private final ProgressIndicator saveGradeIndicator = new ProgressIndicator();

    public ViewSubmissionsView() {
        setPadding(new Insets(20));
        setStyle("-fx-background-color: #F4F6F8;");

        HBox mainContainer = new HBox(20);
        VBox leftPanel = createLeftPanel();
        VBox rightPanel = createRightPanel();
        mainContainer.getChildren().addAll(leftPanel, rightPanel);
        HBox.setHgrow(leftPanel, Priority.ALWAYS);
        setCenter(mainContainer);

        setupActionHandlers();
        loadTeacherCourses();
    }

    private VBox createLeftPanel() {
        VBox leftPanel = new VBox(15);
        leftPanel.setPadding(new Insets(20));
        leftPanel.setStyle("-fx-background-color: white; -fx-border-radius: 8; -fx-background-radius: 8; -fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.08), 10, 0, 0, 4);");

        Text title = new Text("View Submissions");
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-fill: #2C3E50;");

        HBox filterBox = new HBox(10, new Label("Filter:"), courseComboBox, assignmentComboBox);
        filterBox.setAlignment(Pos.CENTER_LEFT);
        courseComboBox.setPromptText("Select Course");
        assignmentComboBox.setPromptText("Select Assignment");
        assignmentComboBox.setDisable(true);

        StackPane tableContainer = new StackPane(submissionTable, tableLoadingIndicator);
        tableLoadingIndicator.setVisible(false);
        setupTable();

        leftPanel.getChildren().addAll(title, new Separator(), filterBox, tableContainer);
        VBox.setVgrow(tableContainer, Priority.ALWAYS);
        return leftPanel;
    }

    private VBox createRightPanel() {
        VBox rightPanel = new VBox(15);
        rightPanel.setPadding(new Insets(20));
        rightPanel.setPrefWidth(350);
        rightPanel.setStyle("-fx-background-color: white; -fx-border-radius: 8; -fx-background-radius: 8; -fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.08), 10, 0, 0, 4);");

        Text analyticsTitle = createSectionTitle("Assignment Analytics");
        GridPane analyticsGrid = new GridPane();
        analyticsGrid.setHgap(10);
        analyticsGrid.setVgap(5);
        analyticsGrid.add(new Label("Total Submissions:"), 0, 0);
        analyticsGrid.add(totalSubmissionsLabel, 1, 0);
        analyticsGrid.add(new Label("Average Grade:"), 0, 1);
        analyticsGrid.add(averageGradeLabel, 1, 1);

        Text gradeTitle = createSectionTitle("Grade Submission");
        GridPane detailsGrid = new GridPane();
        detailsGrid.setVgap(10);
        detailsGrid.setHgap(10);
        detailsGrid.add(new Label("Student:"), 0, 0);
        detailsGrid.add(studentNameLabel, 1, 0);
        detailsGrid.add(new Label("Student ID:"), 0, 1);
        detailsGrid.add(studentIdLabel, 1, 1);
        detailsGrid.add(new Label("Submitted on:"), 0, 2);
        detailsGrid.add(submissionDateLabel, 1, 2);
        detailsGrid.add(new Label("Grade:"), 0, 3);
        gradeField.setPromptText("e.g., 85.5");
        detailsGrid.add(gradeField, 1, 3);
        detailsGrid.add(new Label("Feedback:"), 0, 4);
        feedbackArea.setPromptText("Provide constructive feedback...");
        detailsGrid.add(feedbackArea, 1, 4);
        GridPane.setRowSpan(feedbackArea, 2);
        feedbackArea.setPrefHeight(100);

        viewSubmissionBtn.setMaxWidth(Double.MAX_VALUE);
        saveGradeBtn.setMaxWidth(Double.MAX_VALUE);
        saveGradeBtn.setStyle("-fx-background-color: #28A745; -fx-text-fill: white; -fx-font-weight: bold;");

        saveGradeIndicator.setVisible(false);
        saveGradeIndicator.setPrefSize(20, 20);
        StackPane saveButtonStack = new StackPane(saveGradeBtn, saveGradeIndicator);

        rightPanel.getChildren().addAll(analyticsTitle, analyticsGrid, new Separator(), gradeTitle, detailsGrid, viewSubmissionBtn, saveButtonStack);
        return rightPanel;
    }

    private Text createSectionTitle(String title) {
        Text text = new Text(title);
        text.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-fill: #2C3E50;");
        return text;
    }

    private void setupTable() {
        submissionTable.setItems(submissionList);
        submissionTable.setPlaceholder(new Label("Select a course and assignment to view submissions."));
        submissionTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        TableColumn<SubmissionRow, String> studentCol = new TableColumn<>("Student Name");
        studentCol.setCellValueFactory(new PropertyValueFactory<>("studentName"));
        TableColumn<SubmissionRow, String> dateCol = new TableColumn<>("Submission Date");
        dateCol.setCellValueFactory(new PropertyValueFactory<>("submissionDate"));
        TableColumn<SubmissionRow, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(new PropertyValueFactory<>("status"));

        statusCol.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                } else {
                    Label statusLabel = new Label(item);
                    String style;
                    switch (item) {
                        case "Graded" -> style = "-fx-background-color: #D4EDDA; -fx-text-fill: #155724;";
                        case "Submitted" -> style = "-fx-background-color: #CDEEFE; -fx-text-fill: #0C5464;";
                        default -> style = "-fx-background-color: #FFF3CD; -fx-text-fill: #856404;";
                    }
                    statusLabel.setStyle(style + " -fx-padding: 3 8; -fx-background-radius: 10;");
                    setGraphic(statusLabel);
                    setAlignment(Pos.CENTER);
                }
            }
        });

        submissionTable.getColumns().setAll(studentCol, dateCol, statusCol);
    }

    private void setupActionHandlers() {
        courseComboBox.setOnAction(e -> {
            CourseItem selectedCourse = courseComboBox.getValue();
            if (selectedCourse != null) {
                assignmentComboBox.setDisable(false);
                loadAssignmentsForCourse(selectedCourse.getId());
            } else {
                assignmentComboBox.setDisable(true);
                assignmentComboBox.getItems().clear();
                submissionList.clear();
            }
        });

        assignmentComboBox.setOnAction(e -> {
            AssignmentItem selectedAssignment = assignmentComboBox.getValue();
            if (selectedAssignment != null) {
                loadSubmissions(selectedAssignment.getId());
            } else {
                submissionList.clear();
            }
        });

        submissionTable.getSelectionModel().selectedItemProperty().addListener((obs, old, submission) -> {
            boolean isSelected = (submission != null);
            viewSubmissionBtn.setDisable(!isSelected);
            saveGradeBtn.setDisable(!isSelected);
            gradeField.setDisable(!isSelected);
            feedbackArea.setDisable(!isSelected);

            if (isSelected) {
                studentNameLabel.setText(submission.getStudentName());
                studentIdLabel.setText(String.valueOf(submission.getStudentId()));
                submissionDateLabel.setText(submission.getSubmissionDate());
                gradeField.setText(submission.getGrade() != null ? submission.getGrade() : "");
                feedbackArea.setText(submission.getFeedback() != null ? submission.getFeedback() : "");
            } else {
                studentNameLabel.setText("N/A");
                studentIdLabel.setText("N/A");
                submissionDateLabel.setText("N/A");
                gradeField.clear();
                feedbackArea.clear();
            }
        });

        viewSubmissionBtn.setOnAction(e -> viewSelectedSubmission());
        saveGradeBtn.setOnAction(e -> saveGrade());
    }

    private void saveGrade() {
        SubmissionRow selected = submissionTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertUtil.error("Please select a submission to grade.");
            return;
        }
        String gradeText = gradeField.getText().trim();
        String feedback = feedbackArea.getText();
        try {
            if (!gradeText.isEmpty()) {
                double gradeValue = Double.parseDouble(gradeText);
                if (gradeValue < 0 || gradeValue > 100) {
                    AlertUtil.error("Invalid Grade.Grade must be between 0 and 100.");
                    return;
                }
            }
        } catch (NumberFormatException e) {
            AlertUtil.error("Invalid Grade.Please enter a numeric value for the grade (e.g., 85.5).");
            return;
        }

        Task<Boolean> saveTask = new Task<>() {
            @Override
            protected Boolean call() throws Exception {
                String sql = "UPDATE assignment_submissions SET grade = ?, feedback = ? WHERE id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setString(1, gradeText.isEmpty() ? null : gradeText);
                    ps.setString(2, feedback);
                    ps.setInt(3, selected.getId());
                    return ps.executeUpdate() > 0;
                }
            }
        };

        saveTask.setOnSucceeded(e -> {
            if (saveTask.getValue()) {
                AlertUtil.info("Grade saved successfully!");
                if (assignmentComboBox.getValue() != null) {
                    loadSubmissions(assignmentComboBox.getValue().getId());
                }
            } else {
                AlertUtil.error("Failed to save grade.");
            }
        });
        saveTask.setOnFailed(e -> {
            e.getSource().getException().printStackTrace();
            AlertUtil.error("Database error: " + e.getSource().getException().getMessage());
        });

        saveGradeIndicator.visibleProperty().bind(saveTask.runningProperty());
        saveGradeBtn.disableProperty().bind(saveTask.runningProperty());
        new Thread(saveTask).start();
    }

    private void viewSelectedSubmission() {
        SubmissionRow selected = submissionTable.getSelectionModel().getSelectedItem();
        if (selected == null || selected.getFilePath() == null || selected.getFilePath().isEmpty()) {
            AlertUtil.error("This submission has no file attached.");
            return;
        }
        File fileToOpen = new File(selected.getFilePath());
        if (!fileToOpen.exists()) {
            AlertUtil.error("File not found on the local system: " + selected.getFilePath());
            return;
        }

        Task<Void> openFileTask = new Task<>() {
            @Override
            protected Void call() throws IOException {
                Desktop.getDesktop().open(fileToOpen);
                return null;
            }
        };
        openFileTask.setOnFailed(e -> AlertUtil.error(e.getSource().getException().getMessage()));
        new Thread(openFileTask).start();
    }

    private void runTask(Task<?> task) {
        tableLoadingIndicator.visibleProperty().bind(task.runningProperty());
        submissionTable.disableProperty().bind(task.runningProperty());
        new Thread(task).start();
    }

    private void setControlsDisabled(boolean disabled) {
        courseComboBox.setDisable(disabled);
        assignmentComboBox.setDisable(disabled || assignmentComboBox.getItems().isEmpty());
    }

    private void loadTeacherCourses() {
        Task<ObservableList<CourseItem>> task = new Task<>() {
            @Override
            protected ObservableList<CourseItem> call() throws Exception {
                ObservableList<CourseItem> courses = FXCollections.observableArrayList();
                String sql = "SELECT c.id, c.code, c.title FROM courses c JOIN teacher_course tc ON c.id = tc.course_id WHERE tc.teacher_id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, Session.userId);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        courses.add(new CourseItem(rs.getInt("id"), rs.getString("code"), rs.getString("title")));
                    }
                }
                return courses;
            }
        };
        task.setOnRunning(e -> setControlsDisabled(true));
        task.setOnSucceeded(e -> {
            courseComboBox.setItems(task.getValue());
            setControlsDisabled(false);
        });
        task.setOnFailed(e -> {
            setControlsDisabled(false);
            e.getSource().getException().printStackTrace();
        });
        runTask(task);
    }

    private void loadAssignmentsForCourse(int courseId) {
        Task<ObservableList<AssignmentItem>> task = new Task<>() {
            @Override
            protected ObservableList<AssignmentItem> call() throws Exception {
                ObservableList<AssignmentItem> assignments = FXCollections.observableArrayList();
                String sql = "SELECT id, title FROM assignments WHERE course_id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, courseId);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        assignments.add(new AssignmentItem(rs.getInt("id"), rs.getString("title")));
                    }
                }
                return assignments;
            }
        };
        task.setOnRunning(e -> setControlsDisabled(true));
        task.setOnSucceeded(e -> {
            assignmentComboBox.setItems(task.getValue());
            submissionList.clear();
            setControlsDisabled(false);
        });
        task.setOnFailed(e -> {
            setControlsDisabled(false);
            e.getSource().getException().printStackTrace();
        });
        runTask(task);
    }

    private void loadSubmissions(int assignmentId) {
        Task<ObservableList<SubmissionRow>> task = new Task<>() {
            @Override
            protected ObservableList<SubmissionRow> call() throws Exception {
                ObservableList<SubmissionRow> submissions = FXCollections.observableArrayList();
                String sql = "SELECT s.id, u.id as student_id, u.name, s.submission_date, s.grade, s.feedback, s.file_path FROM assignment_submissions s JOIN users u ON s.student_id = u.id WHERE s.assignment_id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, assignmentId);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        submissions.add(new SubmissionRow(rs.getInt("id"), rs.getInt("student_id"), rs.getString("name"), rs.getTimestamp("submission_date"), rs.getString("grade"), rs.getString("feedback"), rs.getString("file_path")));
                    }
                }
                return submissions;
            }
        };
        task.setOnSucceeded(e -> {
            submissionList.setAll(task.getValue());
            updateAnalytics();
        });
        task.setOnFailed(e -> e.getSource().getException().printStackTrace());
        runTask(task);
    }

    private void updateAnalytics() {
        int totalSubmissions = submissionList.size();
        double totalGrade = 0;
        int gradedCount = 0;
        for (SubmissionRow row : submissionList) {
            if (row.getGrade() != null && !row.getGrade().isEmpty()) {
                try {
                    totalGrade += Double.parseDouble(row.getGrade());
                    gradedCount++;
                } catch (NumberFormatException ignored) {
                }
            }
        }
        double average = (gradedCount > 0) ? (totalGrade / gradedCount) : 0;
        totalSubmissionsLabel.setText(String.valueOf(totalSubmissions));
        averageGradeLabel.setText(new DecimalFormat("#.##").format(average));
    }

    public static class SubmissionRow {
        private final int id, studentId;
        private final String studentName, submissionDate, grade, status, feedback, filePath;

        public SubmissionRow(int id, int studentId, String studentName, Timestamp submissionDate, String grade, String feedback, String filePath) {
            this.id = id;
            this.studentId = studentId;
            this.studentName = studentName;
            this.submissionDate = (submissionDate != null) ? submissionDate.toLocalDateTime().format(DateTimeFormatter.ofPattern("dd-MMM-yyyy, hh:mm a")) : "Not Submitted";
            this.grade = grade;
            this.feedback = feedback;
            this.filePath = filePath;

            if (submissionDate == null) {
                this.status = "Pending";
            } else if (grade != null && !grade.trim().isEmpty()) {
                this.status = "Graded";
            } else {
                this.status = "Submitted";
            }
        }

        public int getId() { return id; }
        public int getStudentId() { return studentId; }
        public String getStudentName() { return studentName; }
        public String getSubmissionDate() { return submissionDate; }
        public String getGrade() { return grade; }
        public String getStatus() { return status; }
        public String getFeedback() { return feedback; }
        public String getFilePath() { return filePath; }
    }

    public static class CourseItem {
        private final int id;
        private final String name;

        public CourseItem(int id, String code, String title) {
            this.id = id;
            this.name = code + " - " + title;
        }

        public int getId() { return id; }
        @Override public String toString() { return name; }
    }

    public static class AssignmentItem {
        private final int id;
        private final String title;

        public AssignmentItem(int id, String title) {
            this.id = id;
            this.title = title;
        }

        public int getId() { return id; }
        @Override public String toString() { return title; }
    }
}