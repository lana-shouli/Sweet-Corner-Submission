package com.sweetcorner.controllers;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import java.io.IOException;
import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.models.Employee;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.layout.HBox;
import javafx.geometry.Pos;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.SimpleObjectProperty;
import com.sweetcorner.NavigationManager;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import java.math.BigDecimal;
import java.time.LocalDate;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import javafx.geometry.Insets;
import javafx.scene.layout.GridPane;
import javafx.scene.control.ButtonBar.ButtonData;

public class EmployeeController {

    private static final BigDecimal MINIMUM_SALARY = new BigDecimal("1880.00");

    @FXML
    private TableView<Employee> employeeTable;

    @FXML
    private TableColumn<Employee, Integer> idColumn;

    @FXML
    private TableColumn<Employee, String> nameColumn;

    @FXML
    private TableColumn<Employee, String> phoneColumn;

    @FXML
    private TableColumn<Employee, String> roleColumn;

    @FXML
    private TableColumn<Employee, BigDecimal> salaryColumn;

    @FXML
    private TableColumn<Employee, LocalDate> hireDateColumn;

    @FXML
    private TableColumn<Employee, String> statusColumn;

    @FXML
    private TableColumn<Employee, Void> actionsColumn;

    @FXML
    private TextField searchField;

    @FXML
    private Button addEmployeeButton;

    private final ObservableList<Employee> employees =
            FXCollections.observableArrayList();

    @FXML
    public void initialize() {

        idColumn.setCellValueFactory(data ->
                new SimpleIntegerProperty(
                        data.getValue().getEmployeeId()).asObject());

        nameColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getFullName()));

        phoneColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getPhone()));

        roleColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getRole()));

        salaryColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getSalary()));

        hireDateColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getHireDate()));

        statusColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getStatus()));

        loadEmployees();
        setupSearch();
        addEmployeeButton.setOnAction(event -> openAddEmployeeDialog());
        setupActionsColumn();
    }
    private void loadEmployees() {

        employees.clear();

        String sql = """
            SELECT e.employee_id,
                   e.first_name,
                   e.last_name,
                   e.phone,
                   e.salary,
                   e.hire_date,
                   e.username,
                   e.status,
                   CASE
                       WHEN m.employee_id IS NOT NULL THEN 'Manager'
                       WHEN c.employee_id IS NOT NULL THEN 'Cashier'
                       WHEN p.employee_id IS NOT NULL THEN 'Preparation'
                       ELSE 'Unassigned'
                   END AS role
            FROM employee e
            LEFT JOIN manager m
                ON e.employee_id = m.employee_id
            LEFT JOIN cashier c
                ON e.employee_id = c.employee_id
            LEFT JOIN preparation_employee p
                ON e.employee_id = p.employee_id
            ORDER BY e.employee_id
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                Employee employee = new Employee(
                        rs.getInt("employee_id"),
                        rs.getString("first_name"),
                        rs.getString("last_name"),
                        rs.getString("phone"),
                        rs.getBigDecimal("salary"),
                        rs.getObject("hire_date", LocalDate.class),
                        rs.getString("username"),
                        rs.getString("status"),
                        rs.getString("role")
                );

                employees.add(employee);
            }

        } catch (SQLException e) {

            Alert alert = new Alert(Alert.AlertType.ERROR);

            alert.setTitle("Database Error");
            alert.setHeaderText("Failed to load employees");
            alert.setContentText(e.getMessage());

            alert.showAndWait();
        }
    }
    private void setupSearch() {

        FilteredList<Employee> filteredEmployees =
                new FilteredList<>(employees, employee -> true);

        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> {

                    filteredEmployees.setPredicate(employee -> {

                        if (newValue == null || newValue.trim().isEmpty()) {
                            return true;
                        }

                        String keyword = newValue.trim().toLowerCase();

                        return employee.getFullName().toLowerCase().contains(keyword)
                                || String.valueOf(employee.getEmployeeId()).contains(keyword)
                                || employee.getRole().toLowerCase().contains(keyword)
                                || employee.getPhone().contains(keyword)
                                || employee.getStatus().toLowerCase().contains(keyword);
                    });
                });

        SortedList<Employee> sortedEmployees =
                new SortedList<>(filteredEmployees);

        sortedEmployees.comparatorProperty()
                .bind(employeeTable.comparatorProperty());

        employeeTable.setItems(sortedEmployees);
    }
    private void openAddEmployeeDialog() {

        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.setTitle("Sweet Corner - Add Employee");
        dialog.setHeaderText("Add a New Employee");

        ButtonType saveButtonType =
                new ButtonType("Save Employee", ButtonData.OK_DONE);

        dialog.getDialogPane().getButtonTypes().addAll(
                saveButtonType, ButtonType.CANCEL
        );

        TextField idField = new TextField("Automatically assigned");
        idField.setEditable(false);
        idField.setFocusTraversable(false);

        TextField firstNameField = new TextField();
        firstNameField.setPromptText("First name");

        TextField lastNameField = new TextField();
        lastNameField.setPromptText("Last name");

        TextField phoneField = new TextField();
        phoneField.setPromptText("10-digit phone number");

        TextField salaryField = new TextField();
        salaryField.setPromptText("Monthly salary (min. 1,880)");

        DatePicker hireDateField = new DatePicker(LocalDate.now());

        TextField usernameField = new TextField();
        usernameField.setPromptText("Username");

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");

        ComboBox<String> roleBox = new ComboBox<>();

        roleBox.getItems().addAll(
                "Manager",
                "Cashier",
                "Preparation"
        );

        roleBox.setPromptText("Select role");

        ComboBox<String> statusBox = new ComboBox<>();

        statusBox.getItems().addAll(
                "Active",
                "Inactive"
        );

        statusBox.setValue("Active");

        GridPane grid = new GridPane();

        grid.setHgap(15);
        grid.setVgap(14);
        grid.setPadding(new Insets(25));

        grid.add(new Label("Employee ID:"), 0, 0);
        grid.add(idField, 1, 0);

        grid.add(new Label("First Name:"), 0, 1);
        grid.add(firstNameField, 1, 1);

        grid.add(new Label("Last Name:"), 0, 2);
        grid.add(lastNameField, 1, 2);

        grid.add(new Label("Phone Number:"), 0, 3);
        grid.add(phoneField, 1, 3);

        grid.add(new Label("Salary:"), 0, 4);
        grid.add(salaryField, 1, 4);

        grid.add(new Label("Hire Date:"), 0, 5);
        grid.add(hireDateField, 1, 5);

        grid.add(new Label("Username:"), 0, 6);
        grid.add(usernameField, 1, 6);

        grid.add(new Label("Password:"), 0, 7);
        grid.add(passwordField, 1, 7);

        grid.add(new Label("Role:"), 0, 8);
        grid.add(roleBox, 1, 8);

        grid.add(new Label("Status:"), 0, 9);
        grid.add(statusBox, 1, 9);

        idField.setPrefWidth(250);
        firstNameField.setPrefWidth(250);
        lastNameField.setPrefWidth(250);
        phoneField.setPrefWidth(250);
        salaryField.setPrefWidth(250);
        hireDateField.setPrefWidth(250);
        usernameField.setPrefWidth(250);
        passwordField.setPrefWidth(250);
        roleBox.setPrefWidth(250);
        statusBox.setPrefWidth(250);

        dialog.getDialogPane().setContent(grid);

        dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/fxml/suppliers.css")
                        .toExternalForm()
        );

        dialog.getDialogPane().getStyleClass()
                .add("supplier-dialog");

        Button saveButton = (Button) dialog.getDialogPane()
                .lookupButton(saveButtonType);

        saveButton.getStyleClass().add("add-button");

        saveButton.addEventFilter(
                javafx.event.ActionEvent.ACTION, event -> {

                    String firstName = firstNameField.getText().trim();
                    String lastName = lastNameField.getText().trim();
                    String phone = phoneField.getText().trim();
                    String salary = salaryField.getText().trim();
                    String username = usernameField.getText().trim();
                    String password = passwordField.getText();

                    LocalDate hireDate = hireDateField.getValue();

                    String role = roleBox.getValue();
                    String status = statusBox.getValue();

                    if (firstName.isEmpty()
                            || lastName.isEmpty() || phone.isEmpty()
                            || salary.isEmpty() || username.isEmpty()
                            || password.isBlank() || hireDate == null
                            || role == null || status == null) {

                        showWarning("Please fill in all fields.");
                        event.consume();
                        return;
                    }

                    if (!PasswordPolicy.isValid(password)) {
                        showWarning(PasswordPolicy.requirements());
                        event.consume();
                        return;
                    }

                    if (!phone.matches("[0-9]{10}")) {

                        showWarning("Phone number must contain exactly 10 digits.");
                        event.consume();
                        return;
                    }

                    BigDecimal employeeSalary;

                    try {
                        employeeSalary = new BigDecimal(salary);

                        if (employeeSalary.signum() < 0
                                || employeeSalary.scale() > 2
                                || employeeSalary.compareTo(
                                new BigDecimal("99999999.99")) > 0) {

                            throw new NumberFormatException();
                        }

                    } catch (NumberFormatException e) {

                        showWarning("Enter a valid salary using no more than two decimal places.");
                        event.consume();
                        return;
                    }

                    if (employeeSalary.compareTo(MINIMUM_SALARY) < 0) {
                        showWarning("Salary must be at least 1,880.00.");
                        event.consume();
                        return;
                    }

                    if (hireDate.isAfter(LocalDate.now())) {

                        showWarning("Hire date cannot be in the future.");
                        event.consume();
                        return;
                    }

                    if (!addEmployee(
                            firstName,
                            lastName,
                            phone,
                            employeeSalary,
                            hireDate,
                            username,
                            password,
                            role,
                            status)) {

                        event.consume();
                    }
                });

        dialog.showAndWait();
    }
    private boolean addEmployee(
            String firstName,
            String lastName,
            String phone,
            BigDecimal salary,
            LocalDate hireDate,
            String username,
            String password,
            String role,
            String status) {

        String employeeSql = """
            INSERT INTO employee
            (employee_id, first_name, last_name, phone,
             salary, hire_date, username, password, status)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

        String roleSql;

        switch (role) {

            case "Manager":
                roleSql = "INSERT INTO manager (employee_id) VALUES (?)";
                break;

            case "Cashier":
                roleSql = "INSERT INTO cashier (employee_id) VALUES (?)";
                break;

            case "Preparation":
                roleSql = "INSERT INTO preparation_employee "
                        + "(employee_id) VALUES (?)";
                break;

            default:
                showWarning("Invalid employee role.");
                return false;
        }

        try (Connection conn = DatabaseConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {

                // Check whether a manager already exists

                if ("Manager".equals(role)) {

                    String checkSql = "SELECT COUNT(*) FROM manager";

                    try (PreparedStatement checkStmt =
                                 conn.prepareStatement(checkSql);
                         ResultSet rs = checkStmt.executeQuery()) {

                        if (rs.next() && rs.getInt(1) > 0) {

                            conn.rollback();

                            showWarning("Only one manager is allowed.");
                            return false;
                        }
                    }
                }

                int id = com.sweetcorner.AutomaticIds.nextEmployeeId(conn);

                // Insert employee information

                try (PreparedStatement stmt =
                             conn.prepareStatement(employeeSql)) {

                    stmt.setInt(1, id);
                    stmt.setString(2, firstName);
                    stmt.setString(3, lastName);
                    stmt.setString(4, phone);
                    stmt.setBigDecimal(5, salary);
                    stmt.setObject(6, hireDate);
                    stmt.setString(7, username);
                    stmt.setString(8, password);
                    stmt.setString(9, status);

                    stmt.executeUpdate();
                }

                // Insert employee role

                try (PreparedStatement roleStmt =
                             conn.prepareStatement(roleSql)) {

                    roleStmt.setInt(1, id);
                    roleStmt.executeUpdate();
                }

                conn.commit();

            } catch (SQLException e) {

                conn.rollback();
                throw e;
            }

        } catch (SQLException e) {

            if ("23505".equals(e.getSQLState())) {

                showWarning(
                        "Employee phone or username already exists, "
                                + "or the selected role violates a unique constraint."
                );

            } else {

                showWarning(
                        "Failed to add employee: " + e.getMessage()
                );
            }

            return false;
        }

        searchField.clear();
        loadEmployees();

        Alert alert = new Alert(Alert.AlertType.INFORMATION);

        alert.setTitle("Success");
        alert.setHeaderText(null);
        alert.setContentText("Employee added successfully!");

        alert.showAndWait();

        return true;
    }
    private void showWarning(String message) {

        Alert alert = new Alert(Alert.AlertType.WARNING);

        alert.setTitle("Sweet Corner");
        alert.setHeaderText(null);
        alert.setContentText(message);

        alert.showAndWait();
    }
    private void setupActionsColumn() {

        actionsColumn.setCellFactory(column -> new TableCell<>() {

            private final Button editButton = new Button("Edit");
            private final Button statusButton = new Button();

            private final HBox buttons =
                    new HBox(5, editButton, statusButton);

            {
                editButton.getStyleClass().add("edit-button");
                statusButton.getStyleClass().add("delete-button");

                editButton.setStyle("-fx-padding: 6 8;");
                statusButton.setStyle("-fx-padding: 6 8;");

                buttons.setAlignment(Pos.CENTER);

                editButton.setOnAction(event -> {

                    Employee employee = getTableRow().getItem();

                    if (employee != null) {
                        openEditEmployeeDialog(employee);
                    }
                });
                statusButton.setOnAction(event -> {

                    Employee employee = getTableRow().getItem();

                    if (employee != null) {
                        confirmStatusChange(employee);
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {

                super.updateItem(item, empty);

                setText(null);
                Employee employee = empty ? null : getTableRow().getItem();
                if (employee != null) {
                    boolean manager = "Manager".equals(employee.getRole());
                    editButton.setDisable(manager);
                    statusButton.setDisable(manager);
                    statusButton.setText("Inactive".equalsIgnoreCase(employee.getStatus())
                            ? "Activate" : "Deactivate");
                }
                setGraphic(employee == null ? null : buttons);
            }
        });
    }
    private void openEditEmployeeDialog(Employee employee) {

        if ("Manager".equals(employee.getRole())) {
            showWarning("Update your own information from the Profile page.");
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.setTitle("Sweet Corner - Edit Employee");
        dialog.setHeaderText("Edit Employee Information");

        ButtonType saveButtonType =
                new ButtonType("Save Changes", ButtonData.OK_DONE);

        dialog.getDialogPane().getButtonTypes().addAll(
                saveButtonType, ButtonType.CANCEL
        );

        TextField idField = new TextField(
                String.valueOf(employee.getEmployeeId())
        );

        idField.setEditable(false);

        TextField firstNameField =
                new TextField(employee.getFirstName());

        TextField lastNameField =
                new TextField(employee.getLastName());

        TextField phoneField =
                new TextField(employee.getPhone());

        TextField salaryField =
                new TextField(employee.getSalary().toPlainString());
        salaryField.setPromptText("Monthly salary (min. 1,880)");

        DatePicker hireDateField =
                new DatePicker(employee.getHireDate());

        TextField usernameField =
                new TextField(employee.getUsername());

        PasswordField passwordField = new PasswordField();

        passwordField.setPromptText("Leave blank to keep current password");

        ComboBox<String> roleBox = new ComboBox<>();

        roleBox.getItems().addAll(
                "Manager",
                "Cashier",
                "Preparation"
        );

        roleBox.setValue(employee.getRole());

        ComboBox<String> statusBox = new ComboBox<>();

        statusBox.getItems().addAll(
                "Active",
                "Inactive"
        );

        statusBox.setValue(employee.getStatus());

        GridPane grid = new GridPane();

        grid.setHgap(15);
        grid.setVgap(14);
        grid.setPadding(new Insets(25));

        grid.add(new Label("Employee ID:"), 0, 0);
        grid.add(idField, 1, 0);

        grid.add(new Label("First Name:"), 0, 1);
        grid.add(firstNameField, 1, 1);

        grid.add(new Label("Last Name:"), 0, 2);
        grid.add(lastNameField, 1, 2);

        grid.add(new Label("Phone Number:"), 0, 3);
        grid.add(phoneField, 1, 3);

        grid.add(new Label("Salary:"), 0, 4);
        grid.add(salaryField, 1, 4);

        grid.add(new Label("Hire Date:"), 0, 5);
        grid.add(hireDateField, 1, 5);

        grid.add(new Label("Username:"), 0, 6);
        grid.add(usernameField, 1, 6);

        grid.add(new Label("New Password:"), 0, 7);
        grid.add(passwordField, 1, 7);

        grid.add(new Label("Role:"), 0, 8);
        grid.add(roleBox, 1, 8);

        grid.add(new Label("Status:"), 0, 9);
        grid.add(statusBox, 1, 9);

        idField.setPrefWidth(270);
        firstNameField.setPrefWidth(270);
        lastNameField.setPrefWidth(270);
        phoneField.setPrefWidth(270);
        salaryField.setPrefWidth(270);
        hireDateField.setPrefWidth(270);
        usernameField.setPrefWidth(270);
        passwordField.setPrefWidth(270);
        roleBox.setPrefWidth(270);
        statusBox.setPrefWidth(270);

        dialog.getDialogPane().setContent(grid);

        dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/fxml/suppliers.css")
                        .toExternalForm()
        );

        dialog.getDialogPane().getStyleClass()
                .add("supplier-dialog");

        Button saveButton = (Button) dialog.getDialogPane()
                .lookupButton(saveButtonType);

        saveButton.getStyleClass().add("add-button");

        saveButton.addEventFilter(
                javafx.event.ActionEvent.ACTION, event -> {

                    String firstName = firstNameField.getText().trim();
                    String lastName = lastNameField.getText().trim();
                    String phone = phoneField.getText().trim();
                    String salary = salaryField.getText().trim();
                    String username = usernameField.getText().trim();
                    String password = passwordField.getText();

                    LocalDate hireDate = hireDateField.getValue();

                    String role = roleBox.getValue();
                    String status = statusBox.getValue();

                    if (firstName.isEmpty()
                            || lastName.isEmpty()
                            || phone.isEmpty()
                            || salary.isEmpty()
                            || username.isEmpty()
                            || hireDate == null
                            || role == null
                            || status == null) {

                        showWarning("Please fill in all required fields.");

                        event.consume();
                        return;
                    }

                    if (!phone.matches("[0-9]{10}")) {

                        showWarning(
                                "Phone number must contain exactly 10 digits."
                        );

                        event.consume();
                        return;
                    }

                    BigDecimal employeeSalary;

                    try {

                        employeeSalary = new BigDecimal(salary);

                        if (employeeSalary.signum() < 0
                                || employeeSalary.scale() > 2
                                || employeeSalary.compareTo(
                                new BigDecimal("99999999.99")) > 0) {

                            throw new NumberFormatException();
                        }

                    } catch (NumberFormatException e) {

                        showWarning("Enter a valid salary using no more than two decimal places.");

                        event.consume();
                        return;
                    }

                    if (employeeSalary.compareTo(MINIMUM_SALARY) < 0) {
                        showWarning("Salary must be at least 1,880.00.");
                        event.consume();
                        return;
                    }

                    if (hireDate.isAfter(LocalDate.now())) {

                        showWarning("Hire date cannot be in the future.");

                        event.consume();
                        return;
                    }

                    boolean roleChanged = !employee.getRole().equals(role);
                    boolean statusChanged = !employee.getStatus().equals(status);
                    if ((roleChanged || statusChanged)
                            && !confirmAction("Confirm employee change",
                            "Changing an employee's role or status affects their system access. Continue?")) {
                        event.consume();
                        return;
                    }
                    if (!password.isBlank()
                            && !confirmAction("Confirm password reset",
                            "This replaces the employee's current password. Continue?")) {
                        event.consume();
                        return;
                    }

                    if (!updateEmployee(
                            employee,
                            firstName,
                            lastName,
                            phone,
                            employeeSalary,
                            hireDate,
                            username,
                            password,
                            role,
                            status)) {

                        event.consume();
                    }
                });

        dialog.showAndWait();
    }
    private boolean updateEmployee(
            Employee employee,
            String firstName,
            String lastName,
            String phone,
            BigDecimal salary,
            LocalDate hireDate,
            String username,
            String password,
            String role,
            String status) {

        int id = employee.getEmployeeId();

        if ("Manager".equals(employee.getRole())) {
            showWarning("Edit your own personal information from the Profile page.");
            return false;
        }

        String oldRole = employee.getRole();

        boolean changeRole = !oldRole.equals(role);

        boolean changePassword = !password.isBlank();

        if ("Manager".equals(oldRole)
                && (changeRole
                || !java.util.Objects.equals(employee.getStatus(), status))) {

            showWarning("The manager's role and status cannot be changed.");

            return false;
        }

        String employeeSql = """
            UPDATE employee
            SET first_name = ?,
                last_name = ?,
                phone = ?,
                salary = ?,
                hire_date = ?,
                username = ?,
                status = ?
            """;

        if (changePassword) {

            employeeSql += ", password = ?";
        }

        employeeSql += " WHERE employee_id = ?";

        try (Connection conn = DatabaseConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {

                // Check the manager constraint

                if (changeRole && "Manager".equals(role)) {

                    String checkSql =
                            "SELECT COUNT(*) FROM manager";

                    try (PreparedStatement checkStmt =
                                 conn.prepareStatement(checkSql);

                         ResultSet rs = checkStmt.executeQuery()) {

                        if (rs.next() && rs.getInt(1) > 0) {

                            conn.rollback();

                            showWarning("Only one manager is allowed.");

                            return false;
                        }
                    }
                }

                // Update employee information

                try (PreparedStatement stmt =
                             conn.prepareStatement(employeeSql)) {

                    stmt.setString(1, firstName);
                    stmt.setString(2, lastName);
                    stmt.setString(3, phone);
                    stmt.setBigDecimal(4, salary);
                    stmt.setObject(5, hireDate);
                    stmt.setString(6, username);
                    stmt.setString(7, status);

                    int parameterIndex = 8;

                    if (changePassword) {

                        stmt.setString(parameterIndex++, password);
                    }

                    stmt.setInt(parameterIndex, id);

                    if (stmt.executeUpdate() == 0) {

                        throw new SQLException("Employee not found.");
                    }
                }

                // Update employee role if changed

                if (changeRole) {

                    removeEmployeeRole(conn, id, oldRole);

                    insertEmployeeRole(conn, id, role);
                }

                conn.commit();

            } catch (SQLException e) {

                conn.rollback();

                throw e;
            }

        } catch (SQLException e) {

            if ("23505".equals(e.getSQLState())) {

                showWarning(
                        "Username already exists or the selected "
                                + "role violates a unique constraint."
                );

            } else if ("23503".equals(e.getSQLState())) {

                showWarning(
                        "Cannot change this employee's role because "
                                + "it is linked to existing records."
                );

            } else {

                showWarning(
                        "Failed to update employee: " + e.getMessage()
                );
            }

            return false;
        }

        searchField.clear();

        loadEmployees();

        Alert alert = new Alert(Alert.AlertType.INFORMATION);

        alert.setTitle("Success");
        alert.setHeaderText(null);
        alert.setContentText("Employee updated successfully!");

        alert.showAndWait();

        return true;
    }
    private void removeEmployeeRole(
            Connection conn, int id, String role)
            throws SQLException {

        String sql;

        switch (role) {

            case "Manager":
                sql = "DELETE FROM manager WHERE employee_id = ?";
                break;

            case "Cashier":
                sql = "DELETE FROM cashier WHERE employee_id = ?";
                break;

            case "Preparation":
                sql = "DELETE FROM preparation_employee "
                        + "WHERE employee_id = ?";
                break;

            case "Unassigned":
                return;

            default:
                throw new SQLException("Invalid existing role.");
        }

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);

            stmt.executeUpdate();
        }
    }
    private void insertEmployeeRole(
            Connection conn, int id, String role)
            throws SQLException {

        String sql;

        switch (role) {

            case "Manager":
                sql = "INSERT INTO manager (employee_id) VALUES (?)";
                break;

            case "Cashier":
                sql = "INSERT INTO cashier (employee_id) VALUES (?)";
                break;

            case "Preparation":
                sql = "INSERT INTO preparation_employee "
                        + "(employee_id) VALUES (?)";
                break;

            default:
                throw new SQLException("Invalid employee role.");
        }

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);

            stmt.executeUpdate();
        }
    }
    private void confirmStatusChange(Employee employee) {
        if ("Manager".equals(employee.getRole())) {
            showWarning("The manager account cannot be deactivated here.");
            return;
        }

        boolean deactivate = !"Inactive".equalsIgnoreCase(employee.getStatus());
        String newStatus = deactivate ? "Inactive" : "Active";
        String action = deactivate ? "deactivate" : "activate";

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirm employee status");
        alert.setHeaderText((deactivate ? "Deactivate " : "Activate ")
                + employee.getFullName() + "?");
        alert.setContentText(deactivate
                ? "Their access will be disabled, while their history and records remain available."
                : "This employee will be able to sign in again.");
        ButtonType confirm = new ButtonType(
                deactivate ? "Deactivate" : "Activate", ButtonData.OK_DONE);
        alert.getButtonTypes().setAll(confirm, ButtonType.CANCEL);
        alert.showAndWait().ifPresent(response -> {
            if (response == confirm) updateEmployeeStatus(employee, newStatus, action);
        });
    }

    private void updateEmployeeStatus(Employee employee, String status, String action) {
        String sql = "UPDATE employee SET status = ? WHERE employee_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setInt(2, employee.getEmployeeId());
            if (statement.executeUpdate() == 0) {
                throw new SQLException("Employee not found.");
            }
        } catch (SQLException exception) {
            showWarning("Could not " + action + " employee: " + exception.getMessage());
            return;
        }

        searchField.clear();
        loadEmployees();
    }

    private boolean confirmAction(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }
    // Navigation

    @FXML
    private void openDashboard() {
        NavigationManager.navigate(employeeTable,
                "dashboard.fxml", "Dashboard");
    }

    @FXML
    private void openOrders() {
        NavigationManager.navigate(employeeTable,
                "orders.fxml", "Orders");
    }

    @FXML
    private void openCustomers() {
        NavigationManager.navigate(employeeTable,
                "Customers.fxml", "Customers");
    }

    @FXML
    private void openProducts() {
        NavigationManager.navigate(employeeTable,
                "Products.fxml", "Products");
    }

    @FXML
    private void openEmployees() {
        NavigationManager.navigate(employeeTable,
                "Employees.fxml", "Employees");
    }

    @FXML
    private void openSuppliers() {
        NavigationManager.navigate(employeeTable,
                "Suppliers.fxml", "Suppliers");
    }

    @FXML
    private void openRawMaterials() {
        NavigationManager.navigate(employeeTable,
                "RawMaterials.fxml", "Raw Materials");
    }
    @FXML
    private void navigateSidebar(javafx.event.ActionEvent event) {
        ManagerSidebarNavigation.navigate(event);
    }

}
