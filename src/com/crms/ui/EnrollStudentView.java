package com.crms.ui;

import com.crms.config.DB;
import com.crms.utils.AlertUtil;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class EnrollStudentView extends VBox {

    private final ComboBox<StudentItem> studentComboForSemester = new ComboBox<>();
    private final ComboBox<SemesterItem> semesterComboBox = new ComboBox<>();
    private final ComboBox<StudentItem> studentComboForCourse = new ComboBox<>();
    private final ComboBox<CourseItem> courseComboBox = new ComboBox<>();

    private final TableView<EnrollmentRow> enrollmentTable = new TableView<>();
    private final ObservableList<EnrollmentRow> enrollmentList = FXCollections.observableArrayList();
    private FilteredList<EnrollmentRow> filteredData;

    private final ProgressIndicator semesterProgress = new ProgressIndicator();
    private final ProgressIndicator courseProgress = new ProgressIndicator();
    private final ProgressIndicator tableProgress = new ProgressIndicator();

    public EnrollStudentView() {
        setPadding(new Insets(20));
        setSpacing(15);
        setStyle("-fx-background-color: #FFFFFF;");

        Label title = new Label("Student Enrollment Management");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #333;");

        TabPane tabPane = new TabPane();
        Tab semesterEnrollTab = new Tab("Enroll by Semester", createSemesterEnrollTab());
        Tab courseEnrollTab = new Tab("Enroll by Course", createCourseEnrollTab());
        semesterEnrollTab.setClosable(false);
        courseEnrollTab.setClosable(false);
        tabPane.getTabs().addAll(semesterEnrollTab, courseEnrollTab);

        loadInitialData();

        getChildren().addAll(title, tabPane);
        VBox.setVgrow(tabPane, Priority.ALWAYS);
    }


    private VBox createSemesterEnrollTab() {
        VBox container = new VBox(20);
        container.setPadding(new Insets(20));
        container.setAlignment(Pos.TOP_CENTER);

        GridPane formGrid = new GridPane();
        formGrid.setVgap(15); formGrid.setHgap(10); formGrid.setAlignment(Pos.CENTER); formGrid.setMaxWidth(600);
        studentComboForSemester.setPromptText("Choose a student"); studentComboForSemester.setPrefWidth(350);
        semesterComboBox.setPromptText("Choose a semester to enroll in"); semesterComboBox.setPrefWidth(350);
        formGrid.add(new Label("Select Student:"), 0, 0); formGrid.add(studentComboForSemester, 1, 0);
        formGrid.add(new Label("Select Semester:"), 0, 1); formGrid.add(semesterComboBox, 1, 1);

        Button enrollButton = new Button("Enroll in All Courses of Semester");
        enrollButton.setStyle("-fx-background-color: #28A745; -fx-text-fill: white; -fx-font-weight: bold;");

        semesterProgress.setVisible(false); semesterProgress.setPrefSize(25, 25);
        StackPane buttonStack = new StackPane(enrollButton, semesterProgress);
        HBox buttonContainer = new HBox(buttonStack);
        buttonContainer.setAlignment(Pos.CENTER_RIGHT);
        formGrid.add(buttonContainer, 1, 2);

        Label messageLabel = new Label(); messageLabel.setWrapText(true);
        enrollButton.setOnAction(e -> handleSemesterEnrollment(messageLabel, enrollButton));

        container.getChildren().addAll(formGrid, messageLabel);
        return container;
    }

    private void handleSemesterEnrollment(Label messageLabel, Button button) {
        StudentItem selectedStudent = studentComboForSemester.getValue();
        SemesterItem selectedSemester = semesterComboBox.getValue();
        if (selectedStudent == null || selectedSemester == null) {
            showMessage(messageLabel, Color.RED, "Please select both a student and a semester.");
            return;
        }

        Task<Integer> enrollTask = new Task<>() {
            @Override
            protected Integer call() throws Exception {
                int enrolledCount = 0;
                try (Connection con = DB.getConnection()) {
                    con.setAutoCommit(false);
                    List<Integer> courseIds = getCourseIdsForSemester(con, selectedSemester.getId());
                    if (courseIds.isEmpty()) {
                        con.rollback(); return -1;
                    }
                    String enrollSql = "INSERT IGNORE INTO enrollments (student_id, course_id) VALUES (?, ?)";
                    try (PreparedStatement ps = con.prepareStatement(enrollSql)) {
                        for (Integer courseId : courseIds) {
                            ps.setInt(1, selectedStudent.getId());
                            ps.setInt(2, courseId);
                            ps.addBatch();
                        }
                        int[] results = ps.executeBatch();
                        for (int result : results) if (result > 0) enrolledCount++;
                    }
                    con.commit();
                }
                return enrolledCount;
            }
        };

        enrollTask.setOnSucceeded(e -> {
            int count = enrollTask.getValue();
            if (count == -1) {
                showMessage(messageLabel, Color.ORANGE, "No courses found for this semester.");
            } else {
                showMessage(messageLabel, Color.GREEN, "Student successfully enrolled in " + count + " new courses for " + selectedSemester.getName() + ".");
                loadEnrollments();
            }
        });
        enrollTask.setOnFailed(e -> {
            Throwable ex = enrollTask.getException();
            showMessage(messageLabel, Color.RED, "Database error: " + ex.getMessage());
            ex.printStackTrace();
        });

        semesterProgress.visibleProperty().bind(enrollTask.runningProperty());
        button.disableProperty().bind(enrollTask.runningProperty());
        new Thread(enrollTask).start();
    }


    private BorderPane createCourseEnrollTab() {
        BorderPane container = new BorderPane(); container.setPadding(new Insets(20));
        GridPane formGrid = new GridPane(); formGrid.setHgap(10); formGrid.setVgap(10); formGrid.setPadding(new Insets(0, 0, 20, 0));
        studentComboForCourse.setPromptText("Select Student"); studentComboForCourse.setPrefWidth(250);
        courseComboBox.setPromptText("Select Course"); courseComboBox.setPrefWidth(250);

        Button enrollButton = new Button("Enroll Student");
        enrollButton.setStyle("-fx-background-color: #007BFF; -fx-text-fill: white; -fx-font-weight: bold;");
        courseProgress.setVisible(false); courseProgress.setPrefSize(25, 25);
        StackPane enrollStack = new StackPane(enrollButton, courseProgress);

        formGrid.add(new Label("Student:"), 0, 0); formGrid.add(studentComboForCourse, 1, 0);
        formGrid.add(new Label("Course:"), 2, 0); formGrid.add(courseComboBox, 3, 0);
        formGrid.add(enrollStack, 4, 0);
        container.setTop(formGrid);

        VBox tableSection = new VBox(10);
        tableProgress.setVisible(false);
        StackPane tableStack = new StackPane(enrollmentTable, tableProgress);
        VBox.setVgrow(tableStack, Priority.ALWAYS);

        Label tableTitle = new Label("Current Enrollments"); tableTitle.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        TextField searchField = new TextField(); searchField.setPromptText("Search by student or course..."); searchField.setPrefWidth(300);
        HBox searchBox = new HBox(searchField); HBox.setHgrow(searchBox, Priority.ALWAYS); searchBox.setAlignment(Pos.CENTER_RIGHT);
        HBox tableHeader = new HBox(10, tableTitle, searchBox);

        setupTable();
        tableSection.getChildren().addAll(tableHeader, tableStack);
        container.setCenter(tableSection);

        enrollButton.setOnAction(e -> handleCourseEnrollment(enrollButton));
        searchField.textProperty().addListener((obs, oldV, newV) -> filterTable(newV));

        return container;
    }

    private void handleCourseEnrollment(Button button) {
        StudentItem selectedStudent = studentComboForCourse.getValue();
        CourseItem selectedCourse = courseComboBox.getValue();
        if (selectedStudent == null || selectedCourse == null) {
            AlertUtil.error("Please select both a student and a course.");
            return;
        }

        Task<Boolean> enrollTask = new Task<>() {
            @Override
            protected Boolean call() throws Exception {
                String sql = "INSERT INTO enrollments (student_id, course_id) VALUES (?, ?)";
                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, selectedStudent.getId());
                    ps.setInt(2, selectedCourse.getId());
                    ps.executeUpdate();
                    return true;
                }
            }
        };

        enrollTask.setOnSucceeded(e -> {
            AlertUtil.info("Enrollment successful!");
            loadEnrollments();
        });
        enrollTask.setOnFailed(e -> {
            if (enrollTask.getException().getCause() instanceof SQLIntegrityConstraintViolationException) {
                AlertUtil.error("This student is already enrolled in this course.");
            } else {
                AlertUtil.error("Database error: " + enrollTask.getException().getMessage());
            }
            enrollTask.getException().printStackTrace();
        });

        courseProgress.visibleProperty().bind(enrollTask.runningProperty());
        button.disableProperty().bind(enrollTask.runningProperty());
        new Thread(enrollTask).start();
    }



    private void setupTable() {
        TableColumn<EnrollmentRow, String> studentCol = new TableColumn<>("Student Name");
        studentCol.setCellValueFactory(new PropertyValueFactory<>("studentName"));
        studentCol.setPrefWidth(250);

        TableColumn<EnrollmentRow, String> courseCol = new TableColumn<>("Enrolled Course");
        courseCol.setCellValueFactory(new PropertyValueFactory<>("courseName"));
        courseCol.setPrefWidth(450);

        enrollmentTable.getColumns().addAll(studentCol, courseCol);
        filteredData = new FilteredList<>(enrollmentList, p -> true);
        enrollmentTable.setItems(filteredData);
    }

    private void filterTable(String filterText) {
        filteredData.setPredicate(enrollment -> {
            if (filterText == null || filterText.isEmpty()) return true;
            String lowerCaseFilter = filterText.toLowerCase();
            return enrollment.getStudentName().toLowerCase().contains(lowerCaseFilter) ||
                    enrollment.getCourseName().toLowerCase().contains(lowerCaseFilter);
        });
    }

    private void loadInitialData() {
        loadDataIntoComboBox(studentComboForSemester, "SELECT id, name FROM users WHERE role = 'STUDENT' ORDER BY name", StudentItem.class);
        loadDataIntoComboBox(studentComboForCourse, "SELECT id, name FROM users WHERE role = 'STUDENT' ORDER BY name", StudentItem.class);
        loadDataIntoComboBox(courseComboBox, "SELECT id, code, title FROM courses ORDER BY code", CourseItem.class);
        loadDataIntoComboBox(semesterComboBox, "SELECT id, level, semester_part FROM semesters ORDER BY level, semester_part", SemesterItem.class);
        loadEnrollments();
    }

    private <T> void loadDataIntoComboBox(ComboBox<T> comboBox, String sql, Class<T> itemType) {
        Task<ObservableList<T>> loadTask = new Task<>() {
            @Override
            protected ObservableList<T> call() throws Exception {
                ObservableList<T> items = FXCollections.observableArrayList();
                try (Connection con = DB.getConnection(); Statement st = con.createStatement(); ResultSet rs = st.executeQuery(sql)) {
                    while (rs.next()) {
                        if (itemType == StudentItem.class) {
                            items.add(itemType.cast(new StudentItem(rs.getInt("id"), rs.getString("name"))));
                        } else if (itemType == CourseItem.class) {
                            items.add(itemType.cast(new CourseItem(rs.getInt("id"), rs.getString("code"), rs.getString("title"))));
                        } else if (itemType == SemesterItem.class) {
                            items.add(itemType.cast(new SemesterItem(rs.getInt("id"), rs.getInt("level"), rs.getString("semester_part"))));
                        }
                    }
                }
                return items;
            }
        };
        loadTask.setOnSucceeded(e -> comboBox.setItems(loadTask.getValue()));
        loadTask.setOnFailed(e -> e.getSource().getException().printStackTrace());
        new Thread(loadTask).start();
    }

    private void loadEnrollments() {
        Task<ObservableList<EnrollmentRow>> loadTask = new Task<>() {
            @Override
            protected ObservableList<EnrollmentRow> call() throws Exception {
                ObservableList<EnrollmentRow> items = FXCollections.observableArrayList();
                String sql = "SELECT u.name as student_name, CONCAT(c.code, ' - ', c.title) as course_name FROM enrollments e JOIN users u ON e.student_id = u.id JOIN courses c ON e.course_id = c.id ORDER BY u.name, c.code";
                try (Connection con = DB.getConnection(); Statement st = con.createStatement(); ResultSet rs = st.executeQuery(sql)) {
                    while (rs.next()) {
                        items.add(new EnrollmentRow(rs.getString("student_name"), rs.getString("course_name")));
                    }
                }
                return items;
            }
        };
        loadTask.setOnSucceeded(e -> enrollmentList.setAll(loadTask.getValue()));
        loadTask.setOnFailed(e -> e.getSource().getException().printStackTrace());
        tableProgress.visibleProperty().bind(loadTask.runningProperty());
        new Thread(loadTask).start();
    }

    private List<Integer> getCourseIdsForSemester(Connection con, int semesterId) throws SQLException {
        List<Integer> courseIds = new ArrayList<>();
        String sql = "SELECT id FROM courses WHERE semester_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, semesterId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) courseIds.add(rs.getInt("id"));
        }
        return courseIds;
    }

    private void showMessage(Label label, Color color, String message) {
        String icon = (color == Color.GREEN) ? "✅ " : (color == Color.RED ? "❌ " : "⚠️ ");
        label.setText(icon + message);
        label.setTextFill(color);
    }


    private static class StudentItem {
        private final int id; private final String name;
        public StudentItem(int id, String name) { this.id = id; this.name = name; }
        public int getId() { return id; }
        @Override public String toString() { return name; }
    }
    private static class CourseItem {
        private final int id; private final String name;
        public CourseItem(int id, String code, String title) { this.id = id; this.name = code + " - " + title; }
        public int getId() { return id; }
        @Override public String toString() { return name; }
    }
    private static class SemesterItem {
        private final int id; private final String name;
        public SemesterItem(int id, int level, String part) { this.id = id; this.name = "Level-" + level + ", Semester-" + part; }
        public int getId() { return id; }
        public String getName() { return name; }
        @Override public String toString() { return name; }
    }
    public static class EnrollmentRow {
        private final String studentName; private final String courseName;
        public EnrollmentRow(String studentName, String courseName) { this.studentName = studentName; this.courseName = courseName; }
        public String getStudentName() { return studentName; }
        public String getCourseName() { return courseName; }
    }
}