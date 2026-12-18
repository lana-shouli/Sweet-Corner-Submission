package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.models.Customer;
import com.sweetcorner.NavigationManager;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;

import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.math.BigDecimal;
import java.time.LocalDate;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.io.IOException;

public class CustomerDetailsController {

    @FXML
    private Label customerNameLabel;

    @FXML
    private Label customerIdLabel;

    @FXML
    private Label customerPhoneLabel;

    @FXML
    private Label totalOrdersLabel;

    @FXML
    private Label totalSpentLabel;

    @FXML
    private Label lastOrderLabel;

    @FXML
    private TableView<CustomerOrder> ordersTable;

    @FXML
    private TableColumn<CustomerOrder, Integer> orderIdColumn;

    @FXML
    private TableColumn<CustomerOrder, LocalDate> orderDateColumn;

    @FXML
    private TableColumn<CustomerOrder, LocalDate> requiredDateColumn;

    @FXML
    private TableColumn<CustomerOrder, String> paymentColumn;

    @FXML
    private TableColumn<CustomerOrder, String> statusColumn;

    @FXML
    private TableColumn<CustomerOrder, BigDecimal> totalColumn;

    private final ObservableList<CustomerOrder> orders =
            FXCollections.observableArrayList();


    // Initialize table

    @FXML
    public void initialize() {

        orderIdColumn.setCellValueFactory(data ->
                new SimpleIntegerProperty(
                        data.getValue().getOrderId()
                ).asObject());

        orderDateColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getOrderDate()
                ));

        requiredDateColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getRequiredDate()
                ));

        paymentColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getPaymentMethod()
                ));

        statusColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getStatus()
                ));

        totalColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getTotal()
                ));

        ordersTable.setItems(orders);
    }


    // Receive selected customer

    public void setCustomer(Customer customer) {

        customerNameLabel.setText(customer.getFullName());

        customerIdLabel.setText(
                "Customer ID: " + customer.getCustomerId()
        );

        customerPhoneLabel.setText(
                "Phone: " + (
                        customer.getPhone() == null
                                ? "Not provided"
                                : customer.getPhone()
                )
        );

        loadOrderHistory(customer.getCustomerId());
    }


    // Load customer orders

    private void loadOrderHistory(int customerId) {

        orders.clear();

        totalOrdersLabel.setText("-");
        totalSpentLabel.setText("-");
        lastOrderLabel.setText("-");

        String sql = """
                SELECT order_id,
                       order_date,
                       required_date,
                       payment_method,
                       status,
                       subtotal - discount AS total
                FROM orders
                WHERE customer_id = ?
                ORDER BY order_date DESC, order_id DESC
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, customerId);

            try (ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {

                    orders.add(new CustomerOrder(
                            rs.getInt("order_id"),
                            rs.getObject("order_date", LocalDate.class),
                            rs.getObject("required_date", LocalDate.class),
                            rs.getString("payment_method"),
                            rs.getString("status"),
                            rs.getBigDecimal("total")
                    ));
                }
            }

            calculateStatistics();

        } catch (SQLException e) {

            showWarning(
                    "Failed to load order history: "
                            + e.getMessage()
            );
        }
    }


    // Calculate customer statistics

    private void calculateStatistics() {

        totalOrdersLabel.setText(
                String.valueOf(orders.size())
        );

        BigDecimal total = BigDecimal.ZERO;

        LocalDate lastOrder = null;

        for (CustomerOrder order : orders) {

            total = total.add(order.getTotal());

            if (lastOrder == null
                    || order.getOrderDate().isAfter(lastOrder)) {

                lastOrder = order.getOrderDate();
            }
        }

        totalSpentLabel.setText(
                "₪" + total.toPlainString()
        );

        lastOrderLabel.setText(
                lastOrder == null
                        ? "No orders"
                        : lastOrder.toString()
        );
    }


    // Navigation

    @FXML
    private void openDashboard() {
        NavigationManager.navigate(ordersTable,
                "dashboard.fxml", "Dashboard");
    }

    @FXML
    private void openOrders() {
        NavigationManager.navigate(ordersTable,
                "orders.fxml", "Orders");
    }

    @FXML
    private void openCustomers() {
        NavigationManager.navigate(ordersTable,
                "Customers.fxml", "Customers");
    }

    @FXML
    private void openProducts() {
        NavigationManager.navigate(ordersTable,
                "Products.fxml", "Products");
    }

    @FXML
    private void openEmployees() {
        NavigationManager.navigate(ordersTable,
                "Employees.fxml", "Employees");
    }

    @FXML
    private void openSuppliers() {
        NavigationManager.navigate(ordersTable,
                "Suppliers.fxml", "Suppliers");
    }

    @FXML
    private void openRawMaterials() {
        NavigationManager.navigate(ordersTable,
                "RawMaterials.fxml", "Raw Materials");
    }

    @FXML
    private void openPurchases() {
        NavigationManager.navigate(ordersTable,
                "Purchases.fxml", "Purchases");
    }

    @FXML
    private void openReports() {
        NavigationManager.navigate(ordersTable,
                "Reports.fxml", "Reports");
    }

    @FXML
    private void openProfile() {
        NavigationManager.navigate(ordersTable,
                "profilepage.fxml", "My Profile");
    }

    @FXML
    private void logout() {
        NavigationManager.logout(ordersTable);
    }


    // Warning messages

    private void showWarning(String message) {

        Alert alert = new Alert(Alert.AlertType.WARNING);

        alert.setTitle("Sweet Corner");
        alert.setHeaderText(null);
        alert.setContentText(message);

        alert.showAndWait();
    }


    // Customer order model

    public static class CustomerOrder {

        private final int orderId;
        private final LocalDate orderDate;
        private final LocalDate requiredDate;
        private final String paymentMethod;
        private final String status;
        private final BigDecimal total;

        public CustomerOrder(
                int orderId,
                LocalDate orderDate,
                LocalDate requiredDate,
                String paymentMethod,
                String status,
                BigDecimal total) {

            this.orderId = orderId;
            this.orderDate = orderDate;
            this.requiredDate = requiredDate;
            this.paymentMethod = paymentMethod;
            this.status = status;
            this.total = total;
        }

        public int getOrderId() {
            return orderId;
        }

        public LocalDate getOrderDate() {
            return orderDate;
        }

        public LocalDate getRequiredDate() {
            return requiredDate;
        }

        public String getPaymentMethod() {
            return paymentMethod;
        }

        public String getStatus() {
            return status;
        }

        public BigDecimal getTotal() {
            return total;
        }
    }
    @FXML
    private void navigateSidebar(javafx.event.ActionEvent event) {
        ManagerSidebarNavigation.navigate(event);
    }

}
