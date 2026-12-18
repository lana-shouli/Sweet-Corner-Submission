
package com.sweetcorner.controllers;
import com.sweetcorner.Session;
import com.sweetcorner.DatabaseConnection;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class LoginController {

    @FXML
    private TextField usernameField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private void handleLogin() {

        String username = usernameField.getText().trim();
        String password = passwordField.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showAlert(Alert.AlertType.WARNING,
                    "Missing Information",
                    "Please enter username and password.");
            return;
        }

        String sql = """
                SELECT e.employee_id,
                       e.first_name,
                       e.last_name,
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
                WHERE e.username = ?
                  AND e.password = ?
                  AND e.status = 'Active'
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, username);
            statement.setString(2, password);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {

                    int employeeId = result.getInt("employee_id");
                    String role = result.getString("role");
                    String firstName = result.getString("first_name");
                    String lastName = result.getString("last_name");

                    if ("Manager".equals(role)) {
                        Session.start(employeeId, firstName, lastName, role);

                        openManagerDashboard(
                                employeeId,
                                firstName,
                                lastName
                        );

                    } else if ("Cashier".equals(role)) {

                        openCashierOrders(employeeId);

                    } else if ("Preparation Employee".equals(role)) {

                        openPreparationDashboard(employeeId);

                    } else {

                        showAlert(Alert.AlertType.ERROR,
                                "Login Error",
                                "No valid role assigned to this employee.");
                    }

                } else {

                    showAlert(Alert.AlertType.ERROR,
                            "Login Failed",
                            "Invalid username or password, or account is inactive.");
                }
            }

        } catch (SQLException e) {

            e.printStackTrace();

            showAlert(Alert.AlertType.ERROR,
                    "Database Error",
                    "Could not connect to the database: " + e.getMessage());

        } catch (Exception e) {
            Session.clear();
            e.printStackTrace();

            Throwable rootCause = e;
            while (rootCause.getCause() != null && rootCause.getCause() != rootCause) {
                rootCause = rootCause.getCause();
            }

            showAlert(Alert.AlertType.ERROR,
                    "Application Error",
                    "Could not open the requested page: "
                            + rootCause.getClass().getSimpleName()
                            + (rootCause.getMessage() == null
                            ? ""
                            : " — " + rootCause.getMessage()));
        }
    }

    private void openManagerDashboard(
            int employeeId,
            String firstName,
            String lastName) throws Exception {

        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/fxml/dashboard.fxml")
        );

        Scene scene = new Scene(loader.load());

        ManagerDashboardController controller = loader.getController();

        controller.setManagerName(firstName, lastName);
        controller.setManagerId(employeeId);

        Stage stage = (Stage) usernameField.getScene().getWindow();

        stage.setScene(scene);
        stage.setTitle("Sweet Corner - Manager Dashboard");
        stage.show();
    }

    private void openCashierOrders(int employeeId) throws Exception {

        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/fxml/Cashier_orders.fxml")
        );

        Scene scene = new Scene(loader.load());

        CashierOrdersController controller = loader.getController();

        // Pass the logged-in cashier ID before showing the page
        controller.setCashierId(employeeId);

        Stage stage = (Stage) usernameField.getScene().getWindow();
        controller.openDashboardAfterLogin(stage, scene);
        stage.show();
    }

    private void openPreparationDashboard(int employeeId) throws Exception {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/fxml/preparation_dashboard.fxml")
        );
        Scene scene = new Scene(loader.load());
        PreparationDashboardController controller = loader.getController();
        controller.setEmployeeId(employeeId);

        Stage stage = (Stage) usernameField.getScene().getWindow();
        stage.setScene(scene);
        stage.setTitle("Sweet Corner - Preparation Dashboard");
        stage.show();
    }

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
}
