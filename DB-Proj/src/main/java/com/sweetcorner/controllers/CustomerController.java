package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.models.Customer;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;

import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;

import javafx.geometry.Insets;
import javafx.geometry.Pos;

import javafx.stage.Stage;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import com.sweetcorner.NavigationManager;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import java.io.IOException;

public class CustomerController {

    @FXML
    private TableView<Customer> customerTable;

    @FXML
    private TableColumn<Customer, Integer> idColumn;

    @FXML
    private TableColumn<Customer, String> nameColumn;

    @FXML
    private TableColumn<Customer, String> phoneColumn;

    @FXML
    private TableColumn<Customer, Void> actionsColumn;

    @FXML
    private TextField searchField;



    private final ObservableList<Customer> customers =
            FXCollections.observableArrayList();


    // Initialize interface

    @FXML
    public void initialize() {

        idColumn.setCellValueFactory(data ->
                new SimpleIntegerProperty(
                        data.getValue().getCustomerId()
                ).asObject());

        nameColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getFullName()
                ));

        phoneColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getPhone() == null
                                ? "-"
                                : data.getValue().getPhone()
                ));

        loadCustomers();

        setupSearch();

        setupActionsColumn();


    }


    // Load customers from database

    private void loadCustomers() {

        customers.clear();

        String sql = """
                SELECT customer_id, first_name,
                       last_name, phone
                FROM customer
                ORDER BY customer_id
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                customers.add(new Customer(
                        rs.getInt("customer_id"),
                        rs.getString("first_name"),
                        rs.getString("last_name"),
                        rs.getString("phone")
                ));
            }

        } catch (SQLException e) {

            showWarning(
                    "Failed to load customers: " + e.getMessage()
            );
        }
    }


    // Search customers

    private void setupSearch() {

        FilteredList<Customer> filteredCustomers =
                new FilteredList<>(customers, customer -> true);

        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> {

                    filteredCustomers.setPredicate(customer -> {

                        if (newValue == null || newValue.isBlank()) {
                            return true;
                        }

                        String keyword =
                                newValue.trim().toLowerCase();

                        return customer.getFullName()
                                .toLowerCase().contains(keyword)

                                || String.valueOf(customer.getCustomerId())
                                .contains(keyword)

                                || (customer.getPhone() != null
                                && customer.getPhone().contains(keyword));
                    });
                });

        SortedList<Customer> sortedCustomers =
                new SortedList<>(filteredCustomers);

        sortedCustomers.comparatorProperty()
                .bind(customerTable.comparatorProperty());

        customerTable.setItems(sortedCustomers);
    }


    // View Customer Details

    private void setupActionsColumn() {

        actionsColumn.setCellFactory(column -> new TableCell<>() {

            private final Button viewButton = new Button("View");

            {
                viewButton.getStyleClass().add("view-button");

                viewButton.setOnAction(event -> {

                    Customer customer = getTableRow().getItem();

                    if (customer != null) {
                        openCustomerDetails(customer);
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {

                super.updateItem(item, empty);

                setText(null);
                setGraphic(empty ? null : viewButton);

                setAlignment(Pos.CENTER);
            }
        });
    }


    // Shared Add and Edit dialog




    // Insert or update customer









    // Dialog styling

    private void applyDialogStyle(DialogPane pane) {

        pane.getStylesheets().add(
                getClass().getResource("/fxml/suppliers.css")
                        .toExternalForm()
        );

        pane.getStyleClass().add("supplier-dialog");
    }


    // Warning messages

    private void showWarning(String message) {

        Alert alert = new Alert(Alert.AlertType.WARNING);

        alert.setTitle("Sweet Corner");

        alert.setHeaderText(null);

        alert.setContentText(message);

        applyDialogStyle(alert.getDialogPane());

        alert.showAndWait();
    }





    // Navigation

    @FXML
    private void openDashboard() {
        NavigationManager.navigate(customerTable,
                "dashboard.fxml", "Dashboard");
    }

    @FXML
    private void openOrders() {
        NavigationManager.navigate(customerTable,
                "orders.fxml", "Orders");
    }

    @FXML
    private void openCustomers() {
        NavigationManager.navigate(customerTable,
                "Customers.fxml", "Customers");
    }

    @FXML
    private void openProducts() {
        NavigationManager.navigate(customerTable,
                "Products.fxml", "Products");
    }

    @FXML
    private void openEmployees() {
        NavigationManager.navigate(customerTable,
                "Employees.fxml", "Employees");
    }

    @FXML
    private void openSuppliers() {
        NavigationManager.navigate(customerTable,
                "Suppliers.fxml", "Suppliers");
    }

    @FXML
    private void openRawMaterials() {
        NavigationManager.navigate(customerTable,
                "RawMaterials.fxml", "Raw Materials");
    }

    @FXML
    private void openPurchases() {
        NavigationManager.navigate(customerTable,
                "Purchases.fxml", "Purchases");
    }

    @FXML
    private void openReports() {
        NavigationManager.navigate(customerTable,
                "Reports.fxml", "Reports");
    }

    @FXML
    private void openProfile() {
        NavigationManager.navigate(customerTable,
                "profilepage.fxml", "My Profile");
    }

    @FXML
    private void logout() {
        NavigationManager.logout(customerTable);
    }
    private void openCustomerDetails(Customer customer) {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/fxml/CustomerDetails.fxml"
                    )
            );

            Scene scene = new Scene(loader.load());

            CustomerDetailsController controller =
                    loader.getController();

            controller.setCustomer(customer);

            Stage stage = (Stage) customerTable
                    .getScene().getWindow();

            stage.setScene(scene);
            stage.setTitle("Sweet Corner - Customer Details");
            stage.show();

        } catch (IOException e) {

            e.printStackTrace();

            showWarning("Failed to open customer details.");
        }
    }
    @FXML
    private void navigateSidebar(javafx.event.ActionEvent event) {
        ManagerSidebarNavigation.navigate(event);
    }

}