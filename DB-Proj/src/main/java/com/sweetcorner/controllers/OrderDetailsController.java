package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.models.Order;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;

import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import javafx.stage.Stage;

import com.sweetcorner.CustomerInvoicePdf;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.sql.*;
import java.math.BigDecimal;
import java.io.IOException;

public class OrderDetailsController {

    @FXML
    private Label orderIdLabel;

    @FXML
    private Label customerNameLabel;

    @FXML
    private Label customerPhoneLabel;

    @FXML
    private Label orderDateLabel;

    @FXML
    private Label requiredDateLabel;

    @FXML
    private Label statusLabel;

    @FXML
    private Label paymentLabel;

    @FXML
    private Label cashierLabel;

    @FXML
    private Label employeeLabel;

    @FXML
    private Label subtotalLabel;

    @FXML
    private Label discountLabel;

    @FXML
    private Label totalLabel;

    @FXML
    private Button printOrderButton;

    @FXML
    private TableView<OrderItem> orderItemsTable;

    @FXML
    private TableColumn<OrderItem, String> productColumn;

    @FXML
    private TableColumn<OrderItem, String> sizeColumn;

    @FXML
    private TableColumn<OrderItem, Integer> quantityColumn;

    @FXML
    private TableColumn<OrderItem, BigDecimal> priceColumn;

    @FXML
    private TableColumn<OrderItem, String> preparationColumn;

    @FXML
    private TableColumn<OrderItem, String> messageColumn;

    @FXML
    private TableColumn<OrderItem, String> decorationColumn;

    @FXML
    private TableColumn<OrderItem, BigDecimal> lineTotalColumn;

    private final ObservableList<OrderItem> items =
            FXCollections.observableArrayList();

    private Order selectedOrder;


    // Initialize

    @FXML
    public void initialize() {

        productColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().productName
                ));

        sizeColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().size
                ));

        quantityColumn.setCellValueFactory(data ->
                new SimpleIntegerProperty(
                        data.getValue().quantity
                ).asObject());

        priceColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().price
                ));

        preparationColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().preparationType
                ));

        messageColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().cakeMessage
                ));

        decorationColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().decoration
                ));

        lineTotalColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getLineTotal()
                ));

        orderItemsTable.setItems(items);

        printOrderButton.setDisable(true);
    }


    // Receive selected order

    public void setOrder(Order order) {

        selectedOrder = order;

        boolean loaded = loadOrderDetails(
                order.getOrderId()
        );

        printOrderButton.setDisable(!loaded);
    }


    // Load order information

    private boolean loadOrderDetails(int orderId) {

        String sql = """
                SELECT o.order_id,
                       o.order_date,
                       o.required_date,
                       o.status,
                       o.payment_method,
                       o.subtotal,
                       o.discount,
                       o.subtotal - o.discount AS total,
                       c.first_name AS customer_first,
                       c.last_name AS customer_last,
                       c.phone,
                       ca.first_name AS cashier_first,
                       ca.last_name AS cashier_last,
                       pe.first_name AS employee_first,
                       pe.last_name AS employee_last

                FROM orders o

                JOIN customer c
                  ON o.customer_id = c.customer_id

                JOIN cashier ca_role ON o.cashier_id = ca_role.cashier_id
                JOIN employee ca ON ca.employee_id = ca_role.employee_id

                JOIN preparation_employee pe_role ON o.preparation_employee_id = pe_role.preparation_employee_id
                JOIN employee pe ON pe.employee_id = pe_role.employee_id

                WHERE o.order_id = ?
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, orderId);

            try (ResultSet rs = stmt.executeQuery()) {

                if (!rs.next()) {

                    showWarning("Order not found.");

                    return false;
                }

                orderIdLabel.setText(
                        "#" + rs.getInt("order_id")
                );

                customerNameLabel.setText(
                        rs.getString("customer_first")
                                + " "
                                + rs.getString("customer_last")
                );

                customerPhoneLabel.setText(
                        textOrDash(rs.getString("phone"))
                );

                orderDateLabel.setText(
                        rs.getDate("order_date").toString()
                );

                requiredDateLabel.setText(
                        rs.getDate("required_date").toString()
                );

                paymentLabel.setText(
                        rs.getString("payment_method")
                );

                cashierLabel.setText(
                        rs.getString("cashier_first")
                                + " "
                                + rs.getString("cashier_last")
                );

                employeeLabel.setText(
                        rs.getString("employee_first")
                                + " "
                                + rs.getString("employee_last")
                );

                subtotalLabel.setText(
                        formatMoney(rs.getBigDecimal("subtotal"))
                );

                discountLabel.setText(
                        formatMoney(rs.getBigDecimal("discount"))
                );

                totalLabel.setText(
                        formatMoney(rs.getBigDecimal("total"))
                );

                setStatus(rs.getString("status"));
            }

            return loadOrderItems(conn, orderId);

        } catch (SQLException e) {

            showWarning(
                    "Failed to load order details: "
                            + e.getMessage()
            );

            return false;
        }
    }


    // Load order items

    private boolean loadOrderItems(
            Connection conn,
            int orderId) throws SQLException {

        items.clear();

        String sql = """
                SELECT p.name,
                       p.size,
                       oi.ordered_quantity,
                       oi.order_item_price,
                       oi.preparation_type,
                       COALESCE(to_jsonb(oi)->>'cake_message', '') AS cake_message,
                       oi.decoration

                FROM order_item oi

                JOIN product p
                  ON oi.product_id = p.product_id

                WHERE oi.order_id = ?

                ORDER BY oi.product_id
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, orderId);

            try (ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {

                    items.add(new OrderItem(

                            rs.getString("name"),

                            rs.getString("size"),

                            rs.getInt("ordered_quantity"),

                            rs.getBigDecimal("order_item_price"),

                            rs.getString("preparation_type"),

                            textOrDash(
                                    rs.getString("cake_message")
                            ),

                            textOrDash(
                                    rs.getString("decoration")
                            )
                    ));
                }
            }
        }

        return true;
    }


    // Status color

    private void setStatus(String status) {

        statusLabel.setText(status);

        statusLabel.getStyleClass().removeAll(
                "order-pending",
                "order-preparing",
                "order-ready",
                "order-completed"
        );

        switch (status) {

            case "Pending":
                statusLabel.getStyleClass()
                        .add("order-pending");
                break;

            case "Preparing":
                statusLabel.getStyleClass()
                        .add("order-preparing");
                break;

            case "Ready":
                statusLabel.getStyleClass()
                        .add("order-ready");
                break;

            case "Completed":
                statusLabel.getStyleClass()
                        .add("order-completed");
                break;
        }
    }


    private String textOrDash(String value) {

        return value == null || value.isBlank()
                ? "-"
                : value;
    }


    private String formatMoney(BigDecimal value) {

        return value.setScale(
                2,
                java.math.RoundingMode.HALF_UP
        ).toPlainString() + " NIS";
    }


    @FXML
    private void printOrder() {
        if (selectedOrder != null) {
            CustomerInvoicePdf.save(orderItemsTable.getScene().getWindow(), selectedOrder.getOrderId(), null);
        }
    }

    // Order item model

    public static class OrderItem {

        private final String productName;
        private final String size;
        private final int quantity;
        private final BigDecimal price;
        private final String preparationType;
        private final String cakeMessage;
        private final String decoration;

        public OrderItem(
                String productName,
                String size,
                int quantity,
                BigDecimal price,
                String preparationType,
                String cakeMessage,
                String decoration) {

            this.productName = productName;
            this.size = size;
            this.quantity = quantity;
            this.price = price;
            this.preparationType = preparationType;
            this.cakeMessage = cakeMessage;
            this.decoration = decoration;
        }

        public BigDecimal getLineTotal() {

            return price.multiply(
                    BigDecimal.valueOf(quantity)
            );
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
    private void openOrders() {

        navigateTo("/fxml/Orders.fxml", "Orders");
    }

    @FXML
    private void openDashboard() {

        navigateTo("/fxml/dashboard.fxml", "Dashboard");
    }

    @FXML
    private void openCustomers() {

        navigateTo("/fxml/Customers.fxml", "Customers");
    }

    @FXML
    private void openProducts() {

        navigateTo("/fxml/Products.fxml", "Products");
    }

    @FXML
    private void openEmployees() {

        navigateTo("/fxml/Employees.fxml", "Employees");
    }

    @FXML
    private void openSuppliers() {

        navigateTo("/fxml/Suppliers.fxml", "Suppliers");
    }

    @FXML
    private void openRawMaterials() {

        navigateTo("/fxml/RawMaterials.fxml", "Raw Materials");
    }


    private void navigateTo(String path, String title) {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(path)
            );

            Scene scene = new Scene(loader.load());

            Stage stage = (Stage) orderItemsTable
                    .getScene().getWindow();

            stage.setScene(scene);

            stage.setTitle("Sweet Corner - " + title);

            stage.show();

        } catch (IOException e) {

            e.printStackTrace();

            showWarning("Failed to open " + title);
        }
    }
    @FXML
    private void navigateSidebar(javafx.event.ActionEvent event) {
        ManagerSidebarNavigation.navigate(event);
    }

}
