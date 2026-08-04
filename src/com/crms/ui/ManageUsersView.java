package com.crms.ui;

import com.crms.config.DB;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class ManageUsersView extends VBox {

    public ManageUsersView() {
        setPadding(new Insets(20));
        setSpacing(15);
        setStyle("-fx-background-color: #FFFFFF;");

        Label title = new Label("User Management");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #333;");

        TabPane tabPane = new TabPane();
        tabPane.setStyle("-fx-border-color: #E0E0E0; -fx-border-width: 1 0 0 0;");

        tabPane.getTabs().add(createTab("All Users", null, false));
        tabPane.getTabs().add(createTab("Teachers", new String[]{"TEACHER"}, false));
        tabPane.getTabs().add(createTab("Students & CRs", new String[]{"STUDENT", "CR"}, true));
        tabPane.getTabs().add(createTab("Admins", new String[]{"ADMIN"}, false));

        VBox.setVgrow(tabPane, Priority.ALWAYS);
        getChildren().addAll(title, tabPane);
    }

    private Tab createTab(String tabName, String[] roles, boolean addSemesterFilter) {
        Tab tab = new Tab(tabName);
        tab.setClosable(false);

        BorderPane content = new BorderPane();
        content.setPadding(new Insets(15));

        ObservableList<User> userList = FXCollections.observableArrayList();
        FilteredList<User> filteredData = new FilteredList<>(userList, p -> true);
        TableView<User> table = createTableForRole(userList);

        TextField searchField = new TextField();
        searchField.setPromptText("🔍 Search by name or email...");

        HBox filterContainer = new HBox(15, searchField);
        filterContainer.setAlignment(Pos.CENTER_LEFT);

        ComboBox<SemesterItem> semesterComboBox = new ComboBox<>();
        if (addSemesterFilter) {
            semesterComboBox.setPromptText("Filter by Semester");
            loadSemesters(semesterComboBox);
            filterContainer.getChildren().add(1, semesterComboBox);
        }

        searchField.textProperty().addListener((obs, oldV, newV) -> applyFilters(filteredData, newV, semesterComboBox.getValue()));
        if (addSemesterFilter) {
            semesterComboBox.valueProperty().addListener((obs, oldV, newV) -> applyFilters(filteredData, searchField.getText(), newV));
        }

        table.setItems(filteredData);

        ProgressIndicator loadingIndicator = new ProgressIndicator();
        loadingIndicator.setVisible(false);
        StackPane tableContainer = new StackPane(table, loadingIndicator);

        content.setTop(filterContainer);
        BorderPane.setMargin(content.getTop(), new Insets(0, 0, 15, 0));
        content.setCenter(tableContainer);

        tab.setOnSelectionChanged(event -> {
            if (tab.isSelected() && userList.isEmpty()) {
                loadUsersForRole(userList, loadingIndicator, table, roles);
            }
        });

        if (roles == null) {
            Platform.runLater(() -> loadUsersForRole(userList, loadingIndicator, table, null));
        }

        tab.setContent(content);
        return tab;
    }

    private void applyFilters(FilteredList<User> filteredData, String searchText, SemesterItem semester) {
        filteredData.setPredicate(user -> {
            boolean matchesSearch = true;
            if (searchText != null && !searchText.isEmpty()) {
                String lowerCaseFilter = searchText.toLowerCase();
                matchesSearch = user.getName().toLowerCase().contains(lowerCaseFilter) ||
                        user.getEmail().toLowerCase().contains(lowerCaseFilter);
            }

            boolean matchesSemester = true;
            if (semester != null && user.getAssignedSemesterId() != null) {
                matchesSemester = user.getAssignedSemesterId() == semester.getId();
            }

            return matchesSearch && matchesSemester;
        });
    }

    private TableView<User> createTableForRole(ObservableList<User> userList) {
        TableView<User> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        TableColumn<User, Integer> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(new PropertyValueFactory<>("id"));
        idCol.setMaxWidth(1000); idCol.setPrefWidth(50);

        TableColumn<User, String> nameCol = new TableColumn<>("Name");
        nameCol.setCellValueFactory(new PropertyValueFactory<>("name"));
        nameCol.setPrefWidth(200);

        TableColumn<User, String> emailCol = new TableColumn<>("Email");
        emailCol.setCellValueFactory(new PropertyValueFactory<>("email"));
        emailCol.setPrefWidth(250);

        TableColumn<User, String> roleCol = new TableColumn<>("Role");
        roleCol.setCellValueFactory(new PropertyValueFactory<>("role"));
        roleCol.setPrefWidth(100);

        TableColumn<User, String> statusCol = createStatusColumn();
        TableColumn<User, Void> actionCol = createActionColumn(userList);

        table.getColumns().setAll(idCol, nameCol, emailCol, roleCol, statusCol, actionCol);
        return table;
    }

    private TableColumn<User, String> createStatusColumn() {
        TableColumn<User, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(new PropertyValueFactory<>("status"));
        statusCol.setPrefWidth(120);
        statusCol.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setGraphic(null); }
                else {
                    Circle statusCircle = new Circle(6, item.equals("ACTIVE") ? Color.LIMEGREEN : Color.TOMATO);
                    Label statusLabel = new Label(item);
                    HBox statusBox = new HBox(5, statusCircle, statusLabel);
                    statusBox.setAlignment(Pos.CENTER_LEFT);
                    setGraphic(statusBox);
                }
            }
        });
        return statusCol;
    }

    private TableColumn<User, Void> createActionColumn(ObservableList<User> userList) {
        TableColumn<User, Void> actionCol = new TableColumn<>("Action");
        actionCol.setPrefWidth(120);
        actionCol.setCellFactory(param -> new TableCell<>() {
            private final Button actionButton = new Button();
            { actionButton.setPrefWidth(90); }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null); return;
                }
                User user = getTableRow().getItem();
                if ("ADMIN".equals(user.getRole())) { setGraphic(null); }
                else {
                    if ("ACTIVE".equals(user.getStatus())) {
                        actionButton.setText("Deactivate");
                        actionButton.setStyle("-fx-background-color: #E57373; -fx-text-fill: white;");
                        actionButton.setOnAction(e -> handleStatusChange(user, "INACTIVE", userList));
                    } else {
                        actionButton.setText("Activate");
                        actionButton.setStyle("-fx-background-color: #81C784; -fx-text-fill: white;");
                        actionButton.setOnAction(e -> handleStatusChange(user, "ACTIVE", userList));
                    }
                    setGraphic(actionButton);
                    setAlignment(Pos.CENTER);
                }
            }
        });
        return actionCol;
    }

    private void loadUsersForRole(ObservableList<User> userList, ProgressIndicator indicator, Node nodeToDisable, String[] roles) {
        Task<List<User>> loadTask = new Task<>() {
            @Override
            protected List<User> call() throws Exception {
                List<User> loadedUsers = new ArrayList<>();
                boolean loadAll = (roles == null);

                StringBuilder sql = new StringBuilder("SELECT id, name, email, role, status, assigned_semester_id FROM users");
                if (!loadAll) {
                    String placeholders = Arrays.stream(roles).map(r -> "?").collect(Collectors.joining(", "));
                    sql.append(" WHERE role IN (").append(placeholders).append(")");
                }
                sql.append(" ORDER BY name");

                try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql.toString())) {
                    if (!loadAll) {
                        for (int i = 0; i < roles.length; i++) {
                            ps.setString(i + 1, roles[i]);
                        }
                    }
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        loadedUsers.add(new User(
                                rs.getInt("id"), rs.getString("name"), rs.getString("email"),
                                rs.getString("role"), rs.getString("status"),
                                rs.getObject("assigned_semester_id", Integer.class)
                        ));
                    }
                }
                return loadedUsers;
            }
        };

        loadTask.setOnSucceeded(e -> userList.setAll(loadTask.getValue()));
        loadTask.setOnFailed(e -> e.getSource().getException().printStackTrace());

        indicator.visibleProperty().bind(loadTask.runningProperty());
        nodeToDisable.disableProperty().bind(loadTask.runningProperty());
        new Thread(loadTask).start();
    }

    private void handleStatusChange(User user, String newStatus, ObservableList<User> userListToUpdate) {
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Confirm Status Change");
        confirmation.setHeaderText("Change status for: " + user.getName());
        confirmation.setContentText("Are you sure you want to set status to " + newStatus + "?");

        Optional<ButtonType> result = confirmation.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            Task<Boolean> updateTask = new Task<>() {
                @Override
                protected Boolean call() throws Exception {
                    String sql = "UPDATE users SET status = ? WHERE id = ?";
                    try (Connection con = DB.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                        ps.setString(1, newStatus);
                        ps.setInt(2, user.getId());
                        return ps.executeUpdate() > 0;
                    }
                }
            };
            updateTask.setOnSucceeded(e -> {
                if (updateTask.getValue()) {
                    user.setStatus(newStatus);
                    int index = userListToUpdate.indexOf(user);
                    if (index != -1) {
                        userListToUpdate.set(index, user);
                    }
                }
            });
            updateTask.setOnFailed(e -> e.getSource().getException().printStackTrace());
            new Thread(updateTask).start();
        }
    }

    private void loadSemesters(ComboBox<SemesterItem> comboBox) {
        Task<List<SemesterItem>> loadTask = new Task<>() {
            @Override
            protected List<SemesterItem> call() throws Exception {
                List<SemesterItem> semesters = new ArrayList<>();
                String sql = "SELECT id, level, semester_part FROM semesters ORDER BY level, semester_part";
                try (Connection con = DB.getConnection(); Statement st = con.createStatement(); ResultSet rs = st.executeQuery(sql)) {
                    while (rs.next()) {
                        semesters.add(new SemesterItem(rs.getInt("id"), rs.getInt("level"), rs.getString("semester_part")));
                    }
                }
                return semesters;
            }
        };
        loadTask.setOnSucceeded(e -> {
            comboBox.getItems().add(null); // 'null' অপশনটি "All Semesters" হিসেবে কাজ করবে
            comboBox.getItems().addAll(loadTask.getValue());
        });
        loadTask.setOnFailed(e -> e.getSource().getException().printStackTrace());
        new Thread(loadTask).start();
    }



    public static class User {
        private final int id;
        private final String name;
        private final String email;
        private final String role;
        private String status;
        private final Integer assignedSemesterId; // Integer, কারণ এটি NULL হতে পারে

        public User(int id, String name, String email, String role, String status, Integer assignedSemesterId) {
            this.id = id;
            this.name = name;
            this.email = email;
            this.role = role;
            this.status = status;
            this.assignedSemesterId = assignedSemesterId;
        }

        public int getId() { return id; }
        public String getName() { return name; }
        public String getEmail() { return email; }
        public String getRole() { return role; }
        public String getStatus() { return status; }
        public Integer getAssignedSemesterId() { return assignedSemesterId; }
        public void setStatus(String status) { this.status = status; }
    }

    private static class SemesterItem {
        private final int id;
        private final String name;

        public SemesterItem(int id, int level, String semesterPart) {
            this.id = id;
            this.name = "Level-" + level + ", Sem-" + semesterPart;
        }

        public int getId() { return id; }
        @Override public String toString() { return name; }
    }
}