
package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.NavigationManager;
import com.sweetcorner.Session;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.math.BigDecimal;

public class ProfileController {

    private int employeeId;
    private boolean editing = false;
    private boolean cashierNavigationEnabled;
    private boolean preparationNavigationEnabled;
    private Runnable dashboardAction;
    private Runnable newOrderAction;
    private Runnable ordersAction;
    private Runnable customersAction;
    private Runnable logoutAction;

    @FXML private VBox sidebarContainer;
    @FXML private Node sidebarLogo;
    @FXML private Region sidebarFlexibleSpace, sidebarDivider;

    @FXML private Button dashboardNavigationButton;
    @FXML private Button newOrderNavigationButton;
    @FXML private Button ordersNavigationButton;
    @FXML private Button customersNavigationButton;
    @FXML private Button productsNavigationButton;
    @FXML private Button employeesNavigationButton;
    @FXML private Button suppliersNavigationButton;
    @FXML private Button rawMaterialNavigationButton;
    @FXML private Button purchasesNavigationButton;
    @FXML private Button reportsNavigationButton;
    @FXML private Button profileNavigationButton;
    @FXML private Button logoutNavigationButton;
    @FXML
    private TextField firstNameField;

    @FXML
    private TextField lastNameField;

    @FXML
    private TextField usernameField;

    @FXML
    private TextField phoneField;

    @FXML
    private TextField roleField;

    @FXML
    private TextField salaryField;

    @FXML
    private Button editProfileButton;

    @FXML
    private PasswordField currentPasswordField;

    @FXML
    private PasswordField newPasswordField;

    @FXML
    private PasswordField confirmPasswordField;

    @FXML
    private Button updatePasswordButton;


    @FXML
    private void initialize() {
        newOrderNavigationButton.setVisible(false);
        newOrderNavigationButton.setManaged(false);
        for (Button button : new Button[]{dashboardNavigationButton,
                newOrderNavigationButton, ordersNavigationButton,
                customersNavigationButton, productsNavigationButton,
                employeesNavigationButton, suppliersNavigationButton,
                rawMaterialNavigationButton, purchasesNavigationButton,
                reportsNavigationButton,
                logoutNavigationButton}) {
            button.setOnAction(ManagerSidebarNavigation::navigate);
        }
        profileNavigationButton.setOnAction(event -> { });
    }

    private void runNavigation(Runnable action) {
        if (action != null) {
            action.run();
        }
    }
    // Receive Employee ID
    public void setEmployeeId(int employeeId) {
        this.employeeId = employeeId;
        loadProfile();
    }


    public void setCashierNavigation(int employeeId,
                                     Runnable dashboardAction,
                                     Runnable newOrderAction,
                                     Runnable ordersAction,
                                     Runnable customersAction,
                                     Runnable logoutAction) {
        this.cashierNavigationEnabled = true;
        this.dashboardAction = dashboardAction;
        this.newOrderAction = newOrderAction;
        this.ordersAction = ordersAction;
        this.customersAction = customersAction;
        this.logoutAction = logoutAction;
        dashboardNavigationButton.setOnAction(event -> runNavigation(dashboardAction));
        newOrderNavigationButton.setOnAction(event -> runNavigation(newOrderAction));
        ordersNavigationButton.setOnAction(event -> runNavigation(ordersAction));
        customersNavigationButton.setOnAction(event -> runNavigation(customersAction));
        logoutNavigationButton.setOnAction(event -> runNavigation(logoutAction));
        setEmployeeId(employeeId);
    }

    public void setPreparationNavigation(int employeeId,
                                         Runnable dashboardAction,
                                         Runnable stockProductionAction,
                                         Runnable preparationTasksAction,
                                         Runnable logoutAction) {
        this.preparationNavigationEnabled = true;
        this.dashboardAction = dashboardAction;
        this.newOrderAction = stockProductionAction;
        this.ordersAction = preparationTasksAction;
        this.logoutAction = logoutAction;
        dashboardNavigationButton.setOnAction(event -> runNavigation(dashboardAction));
        newOrderNavigationButton.setOnAction(event -> runNavigation(newOrderAction));
        ordersNavigationButton.setOnAction(event -> runNavigation(ordersAction));
        logoutNavigationButton.setOnAction(event -> runNavigation(logoutAction));
        setEmployeeId(employeeId);
    }
    // Load Employee Information
    private void loadProfile() {

        String sql = """
                SELECT
                    e.first_name,
                    e.last_name,
                    e.username,
                    e.phone,
                    e.salary,
                    CASE
                        WHEN EXISTS (
                            SELECT 1 FROM manager m
                            WHERE m.employee_id = e.employee_id
                        ) THEN 'Manager'

                        WHEN EXISTS (
                            SELECT 1 FROM cashier c
                            WHERE c.employee_id = e.employee_id
                        ) THEN 'Cashier'

                        WHEN EXISTS (
                            SELECT 1 FROM preparation_employee p
                            WHERE p.employee_id = e.employee_id
                        ) THEN 'Preparation Employee'

                        ELSE 'Unknown'
                    END AS role
                FROM employee e
                WHERE e.employee_id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setInt(1, employeeId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    firstNameField.setText(rs.getString("first_name"));
                    lastNameField.setText(rs.getString("last_name"));
                    usernameField.setText(rs.getString("username"));
                    phoneField.setText(rs.getString("phone"));
                    roleField.setText(rs.getString("role"));
                    BigDecimal salary = rs.getBigDecimal("salary");
                    salaryField.setText(salary == null ? "" : salary.stripTrailingZeros().toPlainString());
                    salaryField.setEditable(false);

                    setFieldsEditable(false);
                    configureCashierSidebar();
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();

            showAlert(Alert.AlertType.ERROR,
                    "Database Error",
                    "Could not load profile information.");
        }
    }


    private void configureCashierSidebar() {
        if (preparationNavigationEnabled) {
            String sidebarButtonStyle = "-fx-background-color:transparent;-fx-background-radius:8;-fx-text-fill:#FFFFFF;-fx-font-size:14px;-fx-font-weight:bold;-fx-alignment:CENTER_LEFT;-fx-padding:0 10 0 20;-fx-graphic-text-gap:12;-fx-cursor:hand;";
            newOrderNavigationButton.setText("Production");
            setSidebarVectorIcon(newOrderNavigationButton, "M12 2c-3.3 0-6 2.7-6 6v1H4v12h16V9h-2V8c0-3.3-2.7-6-6-6zm-4 7V8a4 4 0 0 1 8 0v1H8zm1 4h6v2H9v-2z");
            ordersNavigationButton.setText("Tasks");
            setSidebarVectorIcon(ordersNavigationButton, "M8 3h8a2 2 0 0 1 2 2h2v17H4V5h2a2 2 0 0 1 2-2zm1 2v2h6V5H9zm-1 6h2v2H8zm4 0h4v2h-4zm-4 4h2v2H8zm4 0h4v2h-4z");
            for (Button button : new Button[]{dashboardNavigationButton, newOrderNavigationButton, ordersNavigationButton, profileNavigationButton, logoutNavigationButton}) {
                button.setStyle(sidebarButtonStyle);
            }
            profileNavigationButton.setStyle(sidebarButtonStyle.replace("-fx-background-color:transparent", "-fx-background-color:#C45A87"));
            newOrderNavigationButton.setVisible(true);
            newOrderNavigationButton.setManaged(true);
            ordersNavigationButton.setVisible(true);
            ordersNavigationButton.setManaged(true);

            for (Button hiddenButton : new Button[]{customersNavigationButton, productsNavigationButton,
                    employeesNavigationButton, suppliersNavigationButton, rawMaterialNavigationButton,
                    purchasesNavigationButton, reportsNavigationButton}) {
                hiddenButton.setVisible(false);
                hiddenButton.setManaged(false);
            }
            sidebarContainer.getChildren().setAll(
                    sidebarLogo,
                    dashboardNavigationButton,
                    ordersNavigationButton,
                    newOrderNavigationButton,
                    profileNavigationButton,
                    sidebarFlexibleSpace,
                    sidebarDivider,
                    logoutNavigationButton
            );
            return;
        }
        if (!cashierNavigationEnabled) {
            String managerStyle = "-fx-background-color:transparent;-fx-background-radius:7;"
                    + "-fx-text-fill:white;-fx-font-size:14px;-fx-font-weight:bold;"
                    + "-fx-alignment:CENTER_LEFT;-fx-padding:0 15 0 18;"
                    + "-fx-graphic-text-gap:14;-fx-cursor:hand;";
            for (Button button : new Button[]{dashboardNavigationButton, ordersNavigationButton,
                    customersNavigationButton, productsNavigationButton, employeesNavigationButton,
                    suppliersNavigationButton, rawMaterialNavigationButton, purchasesNavigationButton,
                    reportsNavigationButton,
                    profileNavigationButton, logoutNavigationButton}) {
                button.setStyle(managerStyle);
            }
            profileNavigationButton.setStyle(managerStyle.replace(
                    "-fx-background-color:transparent", "-fx-background-color:#C45A87"));
            return;
        }

        boolean cashier = "Cashier".equalsIgnoreCase(roleField.getText());
        newOrderNavigationButton.setVisible(cashier);
        newOrderNavigationButton.setManaged(cashier);

        for (Button managerButton : new Button[]{
                productsNavigationButton,
                employeesNavigationButton,
                suppliersNavigationButton,
                rawMaterialNavigationButton,
                purchasesNavigationButton,
                reportsNavigationButton
        }) {
            managerButton.setVisible(!cashier);
            managerButton.setManaged(!cashier);
        }
    }

    private void setSidebarVectorIcon(Button button, String path) {
        StackPane icon = new StackPane();
        icon.setPrefSize(26, 26);
        SVGPath shape = new SVGPath();
        shape.setContent(path);
        shape.setStyle("-fx-fill:white;");
        icon.getChildren().add(shape);
        button.setGraphic(icon);
    }
    // Enable / Save Profile Editing
    @FXML
    private void handleEditProfile() {

        if (!editing) {

            editing = true;
            setFieldsEditable(true);

            editProfileButton.setText("Save Changes");

        } else {

            saveProfile();
        }
    }


    // Set Editable Fields
    private void setFieldsEditable(boolean editable) {

        firstNameField.setEditable(editable);
        lastNameField.setEditable(editable);
        usernameField.setEditable(editable);
        phoneField.setEditable(editable);

        // Role cannot be edited
        roleField.setEditable(false);
    }


    // Save Profile Changes
    private void saveProfile() {

        String firstName = firstNameField.getText().trim();
        String lastName = lastNameField.getText().trim();
        String username = usernameField.getText().trim();
        String phone = phoneField.getText().trim();
        if (firstName.isEmpty()
                || lastName.isEmpty()
                || username.isEmpty()
                || phone.isEmpty()) {

            showAlert(Alert.AlertType.WARNING,
                    "Missing Information",
                    "Please fill in all profile fields.");
            return;
        }

        // Phone validation: exactly 10 digits
        if (!phone.matches("^[0-9]{10}$")) {

            showAlert(Alert.AlertType.WARNING,
                    "Invalid Phone Number",
                    "Phone number must contain exactly 10 digits.");
            return;
        }

        String checkUsernameSQL = """
                SELECT 1
                FROM employee
                WHERE username = ?
                  AND employee_id <> ?
                """;

        String updateSQL = """
                UPDATE employee
                SET first_name = ?,
                    last_name = ?,
                    username = ?,
                    phone = ?
                WHERE employee_id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection()) {

            // Check if username already exists
            try (PreparedStatement checkPS =
                         connection.prepareStatement(checkUsernameSQL)) {

                checkPS.setString(1, username);
                checkPS.setInt(2, employeeId);

                try (ResultSet rs = checkPS.executeQuery()) {

                    if (rs.next()) {

                        showAlert(Alert.AlertType.WARNING,
                                "Username Already Exists",
                                "This username is already used by another employee.");
                        return;
                    }
                }
            }

            // Update profile
            try (PreparedStatement updatePS =
                         connection.prepareStatement(updateSQL)) {

                updatePS.setString(1, firstName);
                updatePS.setString(2, lastName);
                updatePS.setString(3, username);
                updatePS.setString(4, phone);
                updatePS.setInt(5, employeeId);

                int updated = updatePS.executeUpdate();

                if (updated > 0) {
                    Session.start(
                            employeeId,
                            firstName,
                            lastName,
                            Session.getRole()
                    );
                    editing = false;
                    setFieldsEditable(false);
                    configureCashierSidebar();

                    editProfileButton.setText("Edit Profile");

                    showAlert(Alert.AlertType.INFORMATION,
                            "Success",
                            "Profile updated successfully.");
                }
            }

        } catch (SQLException e) {

            e.printStackTrace();

            showAlert(Alert.AlertType.ERROR,
                    "Update Error",
                    "Could not update profile. Please check the information.");
        }
    }


    // Validate New Password
    private boolean isValidPassword(String password) {
        return PasswordPolicy.isValid(password);
    }


    // Update Password
    @FXML
    private void handleUpdatePassword() {

        String currentPassword = currentPasswordField.getText();
        String newPassword = newPasswordField.getText();
        String confirmPassword = confirmPasswordField.getText();

        if (currentPassword.isEmpty()
                || newPassword.isEmpty()
                || confirmPassword.isEmpty()) {

            showAlert(Alert.AlertType.WARNING,
                    "Missing Information",
                    "Please fill in all password fields.");
            return;
        }

        // Check password requirements
        if (!isValidPassword(newPassword)) {

            showAlert(Alert.AlertType.WARNING,
                    "Weak Password",
                    """
                    Password must contain:
                    - At least 8 characters
                    - One uppercase letter (A-Z)
                    - One lowercase letter (a-z)
                    - At least one number (0-9)
                    - At least one special character
                    """);
            return;
        }

        // Check password confirmation
        if (!newPassword.equals(confirmPassword)) {

            showAlert(Alert.AlertType.WARNING,
                    "Password Mismatch",
                    "New password and confirmation do not match.");
            return;
        }

        // New password must be different
        if (newPassword.equals(currentPassword)) {

            showAlert(Alert.AlertType.WARNING,
                    "Invalid Password",
                    "New password must be different from current password.");
            return;
        }

        String checkSQL = """
                SELECT password
                FROM employee
                WHERE employee_id = ?
                """;

        String updateSQL = """
                UPDATE employee
                SET password = ?
                WHERE employee_id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection()) {

            // Verify current password
            try (PreparedStatement checkPS =
                         connection.prepareStatement(checkSQL)) {

                checkPS.setInt(1, employeeId);

                try (ResultSet rs = checkPS.executeQuery()) {

                    if (!rs.next()
                            || !currentPassword.equals(rs.getString("password"))) {

                        showAlert(Alert.AlertType.ERROR,
                                "Incorrect Password",
                                "Current password is incorrect.");
                        return;
                    }
                }
            }

            // Update password
            try (PreparedStatement updatePS =
                         connection.prepareStatement(updateSQL)) {

                updatePS.setString(1, newPassword);
                updatePS.setInt(2, employeeId);

                int updated = updatePS.executeUpdate();

                if (updated > 0) {

                    currentPasswordField.clear();
                    newPasswordField.clear();
                    confirmPasswordField.clear();

                    showAlert(Alert.AlertType.INFORMATION,
                            "Success",
                            "Password updated successfully.");
                }
            }

        } catch (SQLException e) {

            e.printStackTrace();

            showAlert(Alert.AlertType.ERROR,
                    "Password Error",
                    "Could not update password.");
        }
    }


    // Alert
    private void showAlert(
            Alert.AlertType type,
            String title,
            String message) {

        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
    // Navigation

    @FXML
    private void openDashboard() {
        NavigationManager.navigate(firstNameField,
                "dashboard.fxml", "Dashboard");
    }

    @FXML
    private void openOrders() {
        NavigationManager.navigate(firstNameField,
                "orders.fxml", "Orders");
    }

    @FXML
    private void openCustomers() {
        NavigationManager.navigate(firstNameField,
                "Customers.fxml", "Customers");
    }

    @FXML
    private void openProducts() {
        NavigationManager.navigate(firstNameField,
                "Products.fxml", "Products");
    }

    @FXML
    private void openEmployees() {
        NavigationManager.navigate(firstNameField,
                "Employees.fxml", "Employees");
    }

    @FXML
    private void openSuppliers() {
        NavigationManager.navigate(firstNameField,
                "Suppliers.fxml", "Suppliers");
    }

    @FXML
    private void openRawMaterials() {
        NavigationManager.navigate(firstNameField,
                "RawMaterials.fxml", "Raw Materials");
    }

    @FXML
    private void openPurchases() {
        NavigationManager.navigate(firstNameField,
                "Purchases.fxml", "Purchases");
    }

    @FXML
    private void openReports() {
        NavigationManager.navigate(firstNameField,
                "Reports.fxml", "Reports");
    }

    @FXML
    private void openProfile() {
        NavigationManager.navigate(firstNameField,
                "profilepage.fxml", "My Profile");
    }

    @FXML
    private void logout() {
        NavigationManager.logout(firstNameField);
    }
}
