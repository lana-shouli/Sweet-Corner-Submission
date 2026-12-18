package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import javafx.event.ActionEvent;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.stage.Stage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Map;

/** Shared routing for the manager pages' sidebars. */
public final class ManagerSidebarNavigation {
    private static volatile int managerId;

    private static final Map<String, Page> PAGES = Map.ofEntries(
            Map.entry("dashboard", new Page("/fxml/dashboard.fxml", "Dashboard")),
            Map.entry("orders", new Page("/fxml/orders.fxml", "Orders")),
            Map.entry("customers", new Page("/fxml/Customers.fxml", "Customers")),
            Map.entry("products", new Page("/fxml/Products.fxml", "Products")),
            Map.entry("employees", new Page("/fxml/Employees.fxml", "Employees")),
            Map.entry("suppliers", new Page("/fxml/Suppliers.fxml", "Suppliers")),
            Map.entry("raw material", new Page("/fxml/RawMaterials.fxml", "Raw Materials")),
            Map.entry("purchases", new Page("/fxml/Purchases.fxml", "Purchases")),
            Map.entry("reports", new Page("/fxml/Reports.fxml", "Reports")),
            Map.entry("profile", new Page("/fxml/profilepage.fxml", "My Profile")),
            Map.entry("logout", new Page("/fxml/loginpagefinal.fxml", "Login"))
    );

    private ManagerSidebarNavigation() { }

    private static volatile String managerFirstName;
    private static volatile String managerLastName;

    public static void setManagerId(int id) {
        managerId = id;
    }

    public static int getManagerId() {
        return managerId;
    }

    public static void setManagerName(String firstName, String lastName) {
        managerFirstName = firstName;
        managerLastName = lastName;
    }

    public static void navigate(ActionEvent event) {
        if (!(event.getSource() instanceof Button button)) return;

        String label = button.getText().trim().toLowerCase(Locale.ROOT);
        Page page = PAGES.get(label);
        if (page == null) return;

        navigate(button, page.fxml(), page.title());
    }

    public static void navigate(Node node, String fxml, String title) {
        if (node == null || node.getScene() == null) return;

        try {
            FXMLLoader loader = new FXMLLoader(
                    ManagerSidebarNavigation.class.getResource(fxml.startsWith("/")
                            ? fxml : "/fxml/" + fxml));
            Scene scene = new Scene(loader.load());

            if ("/fxml/profilepage.fxml".equalsIgnoreCase(fxml)
                    || "profilepage.fxml".equalsIgnoreCase(fxml)) {
                int id = managerId > 0 ? managerId : findManagerId();
                if (id > 0) loader.<ProfileController>getController().setEmployeeId(id);
            }

            if ("/fxml/dashboard.fxml".equalsIgnoreCase(fxml)
                    || "dashboard.fxml".equalsIgnoreCase(fxml)) {
                ManagerDashboardController controller = loader.getController();
                controller.setManagerName(
                        managerFirstName == null ? "Manager" : managerFirstName,
                        managerLastName == null ? "" : managerLastName);
                if (managerId > 0) controller.setManagerId(managerId);
            }

            Stage stage = (Stage) node.getScene().getWindow();
            stage.setScene(scene);
            stage.setTitle("Sweet Corner - " + title);
            stage.show();

            if ("/fxml/loginpagefinal.fxml".equalsIgnoreCase(fxml)
                    || "loginpagefinal.fxml".equalsIgnoreCase(fxml)) {
                managerId = 0;
                managerFirstName = null;
                managerLastName = null;
            }
        } catch (Exception exception) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Sweet Corner");
            alert.setHeaderText("Could not open " + title);
            alert.setContentText(exception.getMessage());
            alert.showAndWait();
        }
    }

    private static int findManagerId() throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT employee_id FROM manager ORDER BY employee_id LIMIT 1");
             ResultSet result = statement.executeQuery()) {
            return result.next() ? result.getInt(1) : 0;
        }
    }

    private record Page(String fxml, String title) { }
}
