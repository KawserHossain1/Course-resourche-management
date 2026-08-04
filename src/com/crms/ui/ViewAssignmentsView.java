package com.crms.ui;

import com.crms.config.DB;
import com.crms.session.Session;
import com.crms.utils.AlertUtil;
import javafx.concurrent.Task;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.format.DateTimeFormatter;

public class ViewAssignmentsView extends BorderPane {

    private final TableView<AssignmentRow> table = new TableView<>();
    private final ObservableList<AssignmentRow> assignmentList = FXCollections.observableArrayList();
    private final ComboBox<CourseItem> courseFilterComboBox = new ComboBox<>();
    private final TextArea descriptionArea = new TextArea();
    private final Label gradeLabel = new Label("Not Graded");
    private final Label feedbackLabel = new Label("No feedback yet.");
    private final VBox submissionPanel = new VBox(15);
    private final Label selectedFileLabel = new Label("No file chosen");
    private File submissionFile;
    private final ProgressIndicator loadingIndicator = new ProgressIndicator();
    private final ProgressIndicator actionIndicator = new ProgressIndicator();

    public ViewAssignmentsView() {
        setPadding(new Insets(20));
        setStyle("-fx-background-color: #F4F6F8;");

        HBox mainContainer = new HBox(20);
        VBox leftPanel = createLeftPanel();
        VBox rightPanel = createRightPanel();

        mainContainer.getChildren().addAll(leftPanel, rightPanel);
        HBox.setHgrow(leftPanel, Priority.ALWAYS);
        setCenter(mainContainer);

        setupActionListeners();
        loadCoursesForSemester();
        loadAssignmentsForStudent(null);
    }

    private VBox createLeftPanel() {
        VBox leftPanel = new VBox(15);
        leftPanel.setPadding(new Insets(20));
        leftPanel.setStyle("-fx-background-color: white; -fx-border-radius: 8; -fx-background-radius: 8; -fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.08), 10, 0, 0, 4);");

        Label viewTitle = new Label("My Assignments");
        viewTitle.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");

        HBox filterBox = new HBox(10, new Label("Filter by Course:"), courseFilterComboBox);
        filterBox.setAlignment(Pos.CENTER_LEFT);
        courseFilterComboBox.setPromptText("All Courses");

        StackPane tableContainer = new StackPane(table, loadingIndicator);
        loadingIndicator.setVisible(false);
        setupTable();

        leftPanel.getChildren().addAll(viewTitle, filterBox, tableContainer);
        VBox.setVgrow(tableContainer, Priority.ALWAYS);
        return leftPanel;
    }

    private VBox createRightPanel() {
        VBox rightPanel = new VBox(15);
        rightPanel.setPadding(new Insets(20));
        rightPanel.setPrefWidth(350);
        rightPanel.setStyle("-fx-background-color: white; -fx-border-radius: 8; -fx-background-radius: 8; -fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.08), 10, 0, 0, 4);");

        descriptionArea.setEditable(false);
        descriptionArea.setWrapText(true);
        descriptionArea.setPromptText("Select an assignment to see details.");

        feedbackLabel.setWrapText(true);

        GridPane gradePane = new GridPane();
        gradePane.setHgap(10);
        gradePane.add(new Label("Grade: "), 0, 0);
        gradePane.add(gradeLabel, 1, 0);

        VBox feedbackPane = new VBox(5, new Label("Feedback:"), feedbackLabel);

        Button chooseFileBtn = new Button("Choose File...");
        chooseFileBtn.setOnAction(e -> chooseFileAction());

        Button submitBtn = new Button("⬆️ Submit Assignment");
        submitBtn.setStyle("-fx-background-color: #28A745; -fx-text-fill: white; -fx-font-weight: bold;");
        submitBtn.setOnAction(e -> submitAssignmentAction());

        actionIndicator.setVisible(false);
        StackPane submitButtonPane = new StackPane(submitBtn, actionIndicator);

        submissionPanel.getChildren().addAll(createSectionLabel("Submit Your Work"), new HBox(10, chooseFileBtn, selectedFileLabel), submitButtonPane);
        submissionPanel.setVisible(false);

        rightPanel.getChildren().addAll(
                createSectionLabel("Assignment Details"), descriptionArea, new Separator(),
                createSectionLabel("Grade & Feedback"), gradePane, feedbackPane, new Separator(),
                submissionPanel
        );

        return rightPanel;
    }

    private Label createSectionLabel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #333;");
        return label;
    }

    private void setupTable() {
        table.setItems(assignmentList);
        table.setPlaceholder(new Label("No assignments found."));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        TableColumn<AssignmentRow, String> courseCol = new TableColumn<>("Course");
        courseCol.setCellValueFactory(new PropertyValueFactory<>("courseCode"));
        TableColumn<AssignmentRow, String> titleCol = new TableColumn<>("Assignment");
        titleCol.setCellValueFactory(new PropertyValueFactory<>("title"));
        TableColumn<AssignmentRow, String> dueCol = new TableColumn<>("Due Date");
        dueCol.setCellValueFactory(new PropertyValueFactory<>("dueDate"));
        TableColumn<AssignmentRow, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(new PropertyValueFactory<>("submissionStatus"));
        statusCol.setCellFactory(this::createStatusCell);
        TableColumn<AssignmentRow, Void> downloadCol = new TableColumn<>("Download");
        downloadCol.setCellFactory(param -> new TableCell<>() {
            private final Button btn = new Button("⬇");
            { btn.setOnAction(event -> downloadAssignment(getTableView().getItems().get(getIndex()))); }
            @Override
            protected void updateItem(Void item, boolean empty) { super.updateItem(item, empty); setGraphic(empty ? null : btn); setAlignment(Pos.CENTER); }
        });
        table.getColumns().setAll(courseCol, titleCol, dueCol, statusCol, downloadCol);
    }

    private TableCell<AssignmentRow, String> createStatusCell(TableColumn<AssignmentRow, String> column) {
        return new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (item == null || empty) { setGraphic(null); }
                else {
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
        };
    }

    private void setupActionListeners() {
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, newSel) -> {
            if (newSel != null) updateDetailsPanel(newSel); else clearDetailsPanel();
        });
        courseFilterComboBox.setOnAction(e -> {
            CourseItem selected = courseFilterComboBox.getValue();
            loadAssignmentsForStudent(selected != null ? selected.getId() : null);
        });
    }

    private void updateDetailsPanel(AssignmentRow assignment) {
        descriptionArea.setText(assignment.getDescription());
        gradeLabel.setText(assignment.getGrade() != null ? assignment.getGrade() : "Not Graded");
        feedbackLabel.setText(assignment.getFeedback() != null ? assignment.getFeedback() : "No feedback yet.");
        submissionPanel.setVisible("Pending".equals(assignment.getSubmissionStatus()) || "Submitted".equals(assignment.getSubmissionStatus()));
    }

    private void clearDetailsPanel() {
        descriptionArea.clear();
        gradeLabel.setText("Not Graded");
        feedbackLabel.setText("No feedback yet.");
        submissionPanel.setVisible(false);
    }

    private void runTask(Task<?> task, ProgressIndicator indicator) {
        indicator.visibleProperty().bind(task.runningProperty());
        table.disableProperty().bind(task.runningProperty());
        new Thread(task).start();
    }

    private void loadCoursesForSemester() {
        Task<ObservableList<CourseItem>> task = new Task<>() {
            @Override
            protected ObservableList<CourseItem> call() throws Exception {
                Integer semesterId = Session.assignedSemesterId;
                if (semesterId == null) return FXCollections.observableArrayList();

                ObservableList<CourseItem> courses = FXCollections.observableArrayList();
                String sql = "SELECT id, code, title FROM courses WHERE semester_id = ?";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, semesterId);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        courses.add(new CourseItem(rs.getInt("id"), rs.getString("code") + " - " + rs.getString("title")));
                    }
                }
                return courses;
            }
        };
        task.setOnSucceeded(e -> {
            courseFilterComboBox.getItems().add(null);
            courseFilterComboBox.getItems().addAll(task.getValue());
        });
        task.setOnFailed(e -> e.getSource().getException().printStackTrace()); // <-- সমাধান করা হয়েছে
        new Thread(task).start();
    }

    private void loadAssignmentsForStudent(Integer courseId) {
        Task<ObservableList<AssignmentRow>> task = new Task<>() {
            @Override
            protected ObservableList<AssignmentRow> call() throws Exception {
                ObservableList<AssignmentRow> list = FXCollections.observableArrayList();
                Integer semesterId = Session.assignedSemesterId;
                if (semesterId == null) return list;

                String baseSql = "SELECT a.id, c.code, a.title, a.description, a.due_date, a.file_path, sub.submission_date, sub.grade, sub.feedback FROM assignments a JOIN courses c ON a.course_id = c.id LEFT JOIN assignment_submissions sub ON a.id = sub.assignment_id AND sub.student_id = ? WHERE c.semester_id = ?";
                String finalSql = (courseId != null) ? baseSql + " AND a.course_id = ?" : baseSql + " ORDER BY a.due_date DESC";

                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(finalSql)) {
                    ps.setInt(1, Session.userId);
                    ps.setInt(2, semesterId);
                    if (courseId != null) ps.setInt(3, courseId);

                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        String status = rs.getTimestamp("submission_date") != null ? (rs.getString("grade") != null ? "Graded" : "Submitted") : "Pending";
                        list.add(new AssignmentRow(rs.getInt("id"), rs.getString("code"), rs.getString("title"), rs.getString("description"), rs.getDate("due_date"), status, rs.getString("grade"), rs.getString("feedback"), rs.getString("file_path")));
                    }
                }
                return list;
            }
        };
        task.setOnSucceeded(e -> assignmentList.setAll(task.getValue()));
        task.setOnFailed(e -> e.getSource().getException().printStackTrace()); // <-- সমাধান করা হয়েছে
        runTask(task, loadingIndicator);
    }

    private void downloadAssignment(AssignmentRow assignment) {
        if (assignment == null || assignment.getAssignmentFilePath() == null) {
            AlertUtil.error("No file available for this assignment.");
            return;
        }
        Path sourcePath = Paths.get(assignment.getAssignmentFilePath());
        if (!Files.exists(sourcePath)) {
            AlertUtil.error("File not found on server.");
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setTitle("Save Assignment File");
        File saveTo = fc.showSaveDialog(getScene().getWindow());
        if (saveTo != null) {
            try {
                Files.copy(sourcePath, saveTo.toPath(), StandardCopyOption.REPLACE_EXISTING);
                AlertUtil.info("File downloaded successfully!");
            } catch (Exception e) { AlertUtil.error("Download failed: " + e.getMessage()); }
        }
    }

    private void chooseFileAction() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Select Your Submission File");
        submissionFile = fc.showOpenDialog(getScene().getWindow());
        if (submissionFile != null) {
            selectedFileLabel.setText(submissionFile.getName());
        }
    }

    private void submitAssignmentAction() {
        AssignmentRow selectedAssignment = table.getSelectionModel().getSelectedItem();
        if (selectedAssignment == null || submissionFile == null) {
            AlertUtil.error("Please select an assignment and choose a file to submit.");
            return;
        }

        Task<Void> submitTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                Path submissionDir = Paths.get("storage", "submissions", "assignment_" + selectedAssignment.getId());
                Files.createDirectories(submissionDir);
                String uniqueFileName = Session.userId + "_" + System.currentTimeMillis() + "_" + submissionFile.getName();
                Path destinationPath = submissionDir.resolve(uniqueFileName);
                Files.copy(submissionFile.toPath(), destinationPath, StandardCopyOption.REPLACE_EXISTING);

                String sql = "INSERT INTO assignment_submissions (assignment_id, student_id, file_path, original_file_name, submission_date) VALUES (?, ?, ?, ?, NOW()) ON DUPLICATE KEY UPDATE file_path = VALUES(file_path), original_file_name = VALUES(original_file_name), submission_date = NOW()";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, selectedAssignment.getId());
                    ps.setInt(2, Session.userId);
                    ps.setString(3, destinationPath.toString());
                    ps.setString(4, submissionFile.getName());
                    ps.executeUpdate();
                }
                return null;
            }
        };

        submitTask.setOnSucceeded(e -> {
            AlertUtil.info("Assignment submitted successfully!");
            Integer selectedCourseId = (courseFilterComboBox.getValue() != null) ? courseFilterComboBox.getValue().getId() : null;
            loadAssignmentsForStudent(selectedCourseId);
            submissionFile = null;
            selectedFileLabel.setText("No file chosen");
        });
        submitTask.setOnFailed(e -> AlertUtil.error("Submission failed: " + e.getSource().getException().getMessage()));

        runTask(submitTask, actionIndicator);
    }


    public static class AssignmentRow {
        private final int id; private final String courseCode; private final String title; private final String description; private final String dueDate; private final String submissionStatus; private final String grade; private final String feedback; private final String assignmentFilePath;
        public AssignmentRow(int id, String courseCode, String title, String desc, Date due, String status, String grade, String feedback, String path) {
            this.id = id; this.courseCode = courseCode; this.title = title; this.description = desc;
            this.dueDate = (due != null) ? due.toLocalDate().format(DateTimeFormatter.ofPattern("dd-MMM-yyyy")) : "N/A";
            this.submissionStatus = status; this.grade = grade; this.feedback = feedback; this.assignmentFilePath = path;
        }
        public int getId() { return id; }
        public String getCourseCode() { return courseCode; }
        public String getTitle() { return title; }
        public String getDescription() { return description; }
        public String getDueDate() { return dueDate; }
        public String getSubmissionStatus() { return submissionStatus; }
        public String getGrade() { return grade; }
        public String getFeedback() { return feedback; }
        public String getAssignmentFilePath() { return assignmentFilePath; }
    }

    public static class CourseItem {
        private final int id; private final String name;
        public CourseItem(int id, String name) { this.id = id; this.name = name; }
        public int getId() { return id; }
        @Override public String toString() { return name; }
    }
}