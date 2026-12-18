package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.models.Order;
import com.sweetcorner.NavigationManager;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.geometry.Pos;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.sql.*;
import java.io.IOException;

public class OrderController {

    @FXML
    private TableView<Order> ordersTable;

    @FXML
    private TableColumn<Order, Integer> idColumn;

    @FXML
    private TableColumn<Order, String> customerColumn;

    @FXML
    private TableColumn<Order, LocalDate> orderDateColumn;

    @FXML
    private TableColumn<Order, LocalDate> requiredDateColumn;

    @FXML
    private TableColumn<Order, String> paymentColumn;

    @FXML
    private TableColumn<Order, BigDecimal> totalColumn;

    @FXML
    private TableColumn<Order, String> statusColumn;

    @FXML
    private TableColumn<Order, Void> actionsColumn;

    @FXML
    private TextField txtSearch;

    @FXML
    private ComboBox<String> cmbStatus;

    @FXML
    private ComboBox<String> cmbDateRange;

    @FXML
    private Label pendingLabel;

    @FXML
    private Label preparingLabel;

    @FXML
    private Label readyLabel;

    @FXML
    private Label completedLabel;

    private final ObservableList<Order> orders =
            FXCollections.observableArrayList();

    private FilteredList<Order> filteredOrders;


    // Initialize

    @FXML
    public void initialize() {

        idColumn.setCellValueFactory(data ->
                new SimpleIntegerProperty(
                        data.getValue().getOrderId()
                ).asObject());

        customerColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getCustomerName()
                ));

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

        totalColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getTotal()
                ));

        statusColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getStatus()
                ));

        setupStatusColumn();

        setupFilters();

        setupActionsColumn();

        loadOrders();
    }


    // Load orders

    private void loadOrders() {

        String sql = """
                SELECT o.order_id,
                       c.first_name,
                       c.last_name,
                       o.order_date,
                       o.required_date,
                       o.payment_method,
                       o.subtotal - o.discount AS total,
                       o.status
                FROM orders o
                JOIN customer c
                  ON o.customer_id = c.customer_id
                ORDER BY o.order_date DESC,
                         o.order_id DESC
                """;

        ObservableList<Order> loaded =
                FXCollections.observableArrayList();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                loaded.add(new Order(
                        rs.getInt("order_id"),

                        rs.getString("first_name") + " "
                                + rs.getString("last_name"),

                        rs.getDate("order_date").toLocalDate(),

                        rs.getDate("required_date").toLocalDate(),

                        rs.getString("payment_method"),

                        rs.getBigDecimal("total"),

                        rs.getString("status")
                ));
            }

            orders.setAll(loaded);

            updateStatistics();

        } catch (SQLException e) {

            showWarning(
                    "Failed to load orders: " + e.getMessage()
            );
        }
    }


    // Order statistics

    private void updateStatistics() {

        int pending = 0;
        int preparing = 0;
        int ready = 0;
        int completed = 0;

        for (Order order : orders) {

            switch (order.getStatus()) {

                case "Pending":
                    pending++;
                    break;

                case "Preparing":
                    preparing++;
                    break;

                case "Ready":
                    ready++;
                    break;

                case "Completed":
                    completed++;
                    break;
            }
        }

        pendingLabel.setText(String.valueOf(pending));

        preparingLabel.setText(String.valueOf(preparing));

        readyLabel.setText(String.valueOf(ready));

        completedLabel.setText(String.valueOf(completed));
    }


    // Status colors

    private void setupStatusColumn() {

        statusColumn.setCellFactory(column -> new TableCell<>() {

            @Override
            protected void updateItem(String status, boolean empty) {

                super.updateItem(status, empty);

                setText(null);
                setGraphic(null);

                if (empty || status == null) {
                    return;
                }

                Label badge = new Label(status);

                switch (status) {

                    case "Pending":
                        badge.getStyleClass().add("order-pending");
                        break;

                    case "Preparing":
                        badge.getStyleClass().add("order-preparing");
                        break;

                    case "Ready":
                        badge.getStyleClass().add("order-ready");
                        break;

                    case "Completed":
                        badge.getStyleClass().add("order-completed");
                        break;
                }

                setGraphic(badge);

                setAlignment(Pos.CENTER);
            }
        });
    }


    // Search and filters

    private void setupFilters() {

        cmbStatus.getItems().addAll(
                "All Statuses",
                "Pending",
                "Preparing",
                "Ready",
                "Completed"
        );

        cmbDateRange.getItems().addAll(
                "All Dates",
                "Today",
                "Last 7 Days",
                "Last 30 Days",
                "This Month"
        );

        cmbStatus.setValue("All Statuses");

        cmbDateRange.setValue("All Dates");

        filteredOrders =
                new FilteredList<>(orders, order -> true);

        txtSearch.textProperty().addListener(
                (obs, oldValue, newValue) -> applyFilters()
        );

        cmbStatus.valueProperty().addListener(
                (obs, oldValue, newValue) -> applyFilters()
        );

        cmbDateRange.valueProperty().addListener(
                (obs, oldValue, newValue) -> applyFilters()
        );

        SortedList<Order> sortedOrders =
                new SortedList<>(filteredOrders);

        sortedOrders.comparatorProperty()
                .bind(ordersTable.comparatorProperty());

        ordersTable.setItems(sortedOrders);
    }


    private void applyFilters() {

        String keyword =
                txtSearch.getText().trim().toLowerCase();

        String selectedStatus = cmbStatus.getValue();

        String selectedDate = cmbDateRange.getValue();

        LocalDate today = LocalDate.now();

        filteredOrders.setPredicate(order -> {

            boolean matchesSearch =
                    order.getCustomerName()
                            .toLowerCase().contains(keyword)

                            || String.valueOf(order.getOrderId())
                            .contains(keyword);

            boolean matchesStatus =
                    selectedStatus == null

                            || "All Statuses".equals(selectedStatus)

                            || selectedStatus.equals(order.getStatus());

            boolean matchesDate = true;

            LocalDate date = order.getOrderDate();

            if (selectedDate != null) {

                switch (selectedDate) {

                    case "Today":

                        matchesDate = date.equals(today);

                        break;

                    case "Last 7 Days":

                        matchesDate =
                                !date.isBefore(today.minusDays(6))
                                        && !date.isAfter(today);

                        break;

                    case "Last 30 Days":

                        matchesDate =
                                !date.isBefore(today.minusDays(29))
                                        && !date.isAfter(today);

                        break;

                    case "This Month":

                        matchesDate =
                                date.getMonth() == today.getMonth()
                                        && date.getYear() == today.getYear();

                        break;
                }
            }

            return matchesSearch
                    && matchesStatus
                    && matchesDate;
        });
    }


    @FXML
    private void resetFilters() {

        txtSearch.clear();

        cmbStatus.setValue("All Statuses");

        cmbDateRange.setValue("All Dates");
    }


    // View order button

    private void setupActionsColumn() {

        actionsColumn.setCellFactory(column -> new TableCell<>() {

            private final Button viewButton =
                    new Button("View");

            {
                viewButton.getStyleClass().add("view-button");

                viewButton.setOnAction(event -> {

                    Order order = getTableRow().getItem();

                    if (order != null) {

                        openOrderDetails(order);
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


    // Temporary until Order Details is connected

    private void openOrderDetails(Order order) {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/fxml/OrderDetails.fxml"
                    )
            );

            Scene scene = new Scene(loader.load());

            OrderDetailsController controller =
                    loader.getController();

            controller.setOrder(order);

            Stage stage = (Stage) ordersTable
                    .getScene().getWindow();

            stage.setScene(scene);

            stage.setTitle("Sweet Corner - Order Details");

            stage.show();

        } catch (IOException e) {

            e.printStackTrace();

            showWarning("Failed to open order details.");
        }
    }


    // Warning messages

    private void showWarning(String message) {

        Alert alert = new Alert(Alert.AlertType.WARNING);

        alert.setTitle("Sweet Corner");

        alert.setHeaderText(null);

        alert.setContentText(message);

        alert.getDialogPane().getStylesheets().add(
                getClass().getResource("/fxml/suppliers.css")
                        .toExternalForm()
        );

        alert.getDialogPane().getStyleClass()
                .add("supplier-dialog");

        alert.showAndWait();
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
    private void navigateSidebar(javafx.event.ActionEvent event) {
        ManagerSidebarNavigation.navigate(event);
    }

}
