package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.geometry.Pos;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CashierCustomerController {
    private static final int PAGE_SIZE = 5;
    private static final int LOYALTY_ORDER_THRESHOLD = 5;

    @FXML private TextField searchField;
    @FXML private Label totalCustomersLabel;
    @FXML private Label completedOrdersLabel;
    @FXML private Label eligibleCustomersLabel;
    @FXML private TableView<CustomerRow> customersTable;
    @FXML private TableColumn<CustomerRow, String> customerIdColumn;
    @FXML private TableColumn<CustomerRow, String> customerNameColumn;
    @FXML private TableColumn<CustomerRow, String> phoneColumn;
    @FXML private TableColumn<CustomerRow, Number> ordersColumn;
    @FXML private TableColumn<CustomerRow, BigDecimal> totalColumn;
    @FXML private TableColumn<CustomerRow, Integer> discountColumn;
    @FXML private TableColumn<CustomerRow, Void> actionColumn;
    @FXML private Button previousPageButton;
    @FXML private HBox pageButtonsBox;
    @FXML private Button nextPageButton;
    @FXML private Button dashboardNavigationButton;
    @FXML private Button sidebarNewOrderButton;
    @FXML private Button ordersNavigationButton;
    @FXML private Button customersNavigationButton;
    @FXML private Button profileNavigationButton;
    @FXML private Button logoutNavigationButton;

    private final ObservableList<CustomerRow> pageRows = FXCollections.observableArrayList();
    private final List<CustomerRow> allCustomers = new ArrayList<>();
    private int currentPage;
    private Runnable dashboardAction, newOrderAction, ordersAction, customersAction, profileAction, logoutAction;

    @FXML private void initialize() {
        dashboardNavigationButton.setOnAction(e -> run(dashboardAction));
        sidebarNewOrderButton.setOnAction(e -> run(newOrderAction));
        ordersNavigationButton.setOnAction(e -> run(ordersAction));
        customersNavigationButton.setOnAction(e -> run(customersAction));
        profileNavigationButton.setOnAction(e -> run(profileAction));
        logoutNavigationButton.setOnAction(e -> run(logoutAction));
        previousPageButton.setOnAction(e -> showPage(currentPage - 1));
        nextPageButton.setOnAction(e -> showPage(currentPage + 1));

        customerIdColumn.setCellValueFactory(data -> data.getValue().customerId);
        customerNameColumn.setCellValueFactory(data -> data.getValue().name);
        phoneColumn.setCellValueFactory(data -> data.getValue().phone);
        ordersColumn.setCellValueFactory(data -> data.getValue().totalOrders);
        totalColumn.setCellValueFactory(data -> data.getValue().totalSpent);
        discountColumn.setCellValueFactory(data -> new SimpleObjectProperty<>(data.getValue().completedOrders.get()));
        totalColumn.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(BigDecimal amount, boolean empty) {
                super.updateItem(amount, empty);
                setText(empty || amount == null ? null : String.format(Locale.US, "%.2f", amount));
                setAlignment(Pos.CENTER);
            }
        });
        discountColumn.setCellFactory(column -> new TableCell<>() {
            private final Label badge = new Label("✓ Eligible");
            @Override protected void updateItem(Integer completedCount, boolean empty) {
                super.updateItem(completedCount, empty);
                if (empty || completedCount == null) { setGraphic(null); setText(null); return; }
                if (completedCount >= LOYALTY_ORDER_THRESHOLD) {
                    badge.setText("✓ Eligible");
                    badge.setStyle("-fx-background-color: #E8F1D9; -fx-text-fill: #45652A; -fx-background-radius: 15; -fx-padding: 4 12; -fx-font-weight: bold;");
                    setGraphic(badge); setText(null);
                } else { setGraphic(null); setText("—"); }
                setAlignment(Pos.CENTER);
            }
        });
        actionColumn.setCellFactory(column -> new TableCell<>() {
            private final Button viewButton = new Button("▤");
            {
                viewButton.getStyleClass().add("history-button");
                viewButton.setOnAction(event -> {
                    CustomerRow row = getTableView().getItems().get(getIndex());
                    showOrderHistory(row);
                });
            }
            @Override protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : viewButton);
                setText(null);
                setAlignment(Pos.CENTER);
            }
        });
        customersTable.setItems(pageRows);
        customersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        customersTable.setPlaceholder(new Label("No customers found"));
        searchField.textProperty().addListener((observable, oldValue, newValue) -> showPage(0));
        loadCustomers();
    }

    public void setNavigationCallbacks(Runnable dashboard, Runnable newOrder, Runnable orders,
                                      Runnable customers, Runnable profile, Runnable logout) {
        dashboardAction = dashboard; newOrderAction = newOrder; ordersAction = orders;
        customersAction = customers; profileAction = profile; logoutAction = logout;
    }

    public Stage getCurrentStage() {
        return dashboardNavigationButton.getScene() == null
                ? null
                : (Stage) dashboardNavigationButton.getScene().getWindow();
    }

    private void run(Runnable action) { if (action != null) action.run(); }

    private void loadCustomers() {
        String sql = """
                SELECT c.customer_id, c.first_name, c.last_name, c.phone,
                       COUNT(o.order_id) AS total_orders,
                       COUNT(o.order_id) FILTER (WHERE o.status = 'Completed') AS completed_orders,
                       COALESCE(SUM(o.subtotal - o.discount), 0) AS total_spent
                FROM customer c
                LEFT JOIN orders o ON o.customer_id = c.customer_id
                GROUP BY c.customer_id, c.first_name, c.last_name, c.phone
                ORDER BY c.customer_id
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            allCustomers.clear();
            int completedOrderTotal = 0;
            int eligibleTotal = 0;
            while (result.next()) {
                int id = result.getInt("customer_id");
                int orderCount = result.getInt("total_orders");
                int completedCount = result.getInt("completed_orders");
                String first = result.getString("first_name");
                String last = result.getString("last_name");
                String name = ((first == null ? "" : first) + " " + (last == null ? "" : last)).trim();
                String phone = result.getString("phone");
                BigDecimal total = result.getBigDecimal("total_spent");
                allCustomers.add(new CustomerRow(String.format(Locale.US, "C%03d", id), name,
                        phone == null || phone.isBlank() ? "-" : phone, orderCount, completedCount,
                        total == null ? BigDecimal.ZERO : total));
                completedOrderTotal += completedCount;
                if (completedCount >= LOYALTY_ORDER_THRESHOLD) eligibleTotal++;
            }
            totalCustomersLabel.setText(String.valueOf(allCustomers.size()));
            completedOrdersLabel.setText(String.valueOf(completedOrderTotal));
            eligibleCustomersLabel.setText(String.valueOf(eligibleTotal));
            showPage(0);
        } catch (Exception exception) {
            exception.printStackTrace();
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Customers");
            alert.setHeaderText("Could not load customer information");
            alert.setContentText("Please check the database connection and try again.");
            alert.showAndWait();
        }
    }

    private List<CustomerRow> getFilteredCustomers() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) return allCustomers;
        return allCustomers.stream().filter(row -> row.name.get().toLowerCase(Locale.ROOT).contains(query)
                || row.phone.get().toLowerCase(Locale.ROOT).contains(query)
                || row.customerId.get().toLowerCase(Locale.ROOT).contains(query)).toList();
    }

    private void showPage(int requestedPage) {
        List<CustomerRow> filtered = getFilteredCustomers();
        int pageCount = Math.max(1, (filtered.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        currentPage = Math.max(0, Math.min(requestedPage, pageCount - 1));
        int fromIndex = Math.min(currentPage * PAGE_SIZE, filtered.size());
        int toIndex = Math.min(fromIndex + PAGE_SIZE, filtered.size());
        pageRows.setAll(filtered.subList(fromIndex, toIndex));
        previousPageButton.setDisable(currentPage == 0);
        nextPageButton.setDisable(currentPage >= pageCount - 1);
        renderPageButtons(pageCount);
    }

    private void renderPageButtons(int pageCount) {
        pageButtonsBox.getChildren().clear();
        int firstPage = Math.max(0, Math.min(currentPage - 2, Math.max(0, pageCount - 5)));
        int lastPage = Math.min(pageCount, firstPage + 5);
        for (int page = firstPage; page < lastPage; page++) {
            final int selectedPage = page;
            Button button = new Button(String.valueOf(page + 1));
            button.getStyleClass().add(page == currentPage ? "page-button-active" : "page-button");
            button.setOnAction(event -> showPage(selectedPage));
            pageButtonsBox.getChildren().add(button);
        }
    }

    private void showOrderHistory(CustomerRow customer) {
        String sql = "SELECT order_id, order_date, status, subtotal - discount AS total FROM orders WHERE customer_id = ? ORDER BY order_date DESC, order_id DESC";
        Stage owner = (Stage) customersTable.getScene().getWindow();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, Integer.parseInt(customer.customerId.get().substring(1)));
            List<OrderHistoryEntry> orders = new ArrayList<>();
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    java.sql.Date date = result.getDate("order_date");
                    BigDecimal total = result.getBigDecimal("total");
                    orders.add(new OrderHistoryEntry(
                            result.getInt("order_id"),
                            date == null ? "Date unavailable" : date.toLocalDate().format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)),
                            result.getString("status"),
                            total == null ? BigDecimal.ZERO : total));
                }
            }
            showOrderHistoryDialog(owner, customer, orders);
        } catch (Exception exception) {
            exception.printStackTrace();
            SweetCornerDialogs.show(Alert.AlertType.ERROR, "Couldn't load order history",
                    "Please try again in a moment.", owner);
        }
    }

    private void showOrderHistoryDialog(Stage owner, CustomerRow customer, List<OrderHistoryEntry> orders) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.getDialogPane().getButtonTypes().setAll(new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE));
        SweetCornerDialogs.styleForm(dialog, "Customer Order History");
        DialogPane pane = dialog.getDialogPane();
        pane.setPrefWidth(600);
        pane.setPrefHeight(470);

        String name = customer.name.get() == null ? "Customer" : customer.name.get();
        Label avatar = new Label(name.isBlank() ? "C" : name.substring(0, 1).toUpperCase(Locale.ROOT));
        avatar.setAlignment(Pos.CENTER);
        avatar.setMinSize(46, 46);
        avatar.setStyle("-fx-background-color: #FCE7EC; -fx-background-radius: 23; -fx-text-fill: #8D2346; -fx-font-size: 18px; -fx-font-weight: bold;");

        Label customerName = new Label(name);
        customerName.setStyle("-fx-text-fill: #7A1835; -fx-font-size: 15px; -fx-font-weight: bold;");
        Label phone = new Label(customer.phone.get());
        phone.setStyle("-fx-text-fill: #906A78; -fx-font-size: 12px;");
        VBox identity = new VBox(3, customerName, phone);
        HBox.setHgrow(identity, Priority.ALWAYS);

        Label count = new Label(orders.size() + (orders.size() == 1 ? " order" : " orders"));
        count.setStyle("-fx-background-color: #FCE7EC; -fx-background-radius: 14; -fx-text-fill: #8D2346; -fx-font-weight: bold; -fx-padding: 7 12;");
        HBox customerCard = new HBox(12, avatar, identity, count);
        customerCard.setAlignment(Pos.CENTER_LEFT);
        customerCard.setStyle("-fx-background-color: #FFF5F7; -fx-background-radius: 12; -fx-padding: 12;");

        Label sectionTitle = new Label("Orders");
        sectionTitle.setStyle("-fx-text-fill: #7A1835; -fx-font-size: 14px; -fx-font-weight: bold;");
        VBox orderRows = new VBox(8);
        if (orders.isEmpty()) {
            Label empty = new Label("No orders found for this customer yet.");
            empty.setMaxWidth(Double.MAX_VALUE);
            empty.setAlignment(Pos.CENTER);
            empty.setStyle("-fx-background-color: #FFF5F7; -fx-background-radius: 10; -fx-text-fill: #906A78; -fx-padding: 22;");
            orderRows.getChildren().add(empty);
        } else {
            for (OrderHistoryEntry order : orders) {
                orderRows.getChildren().add(createOrderHistoryRow(order));
            }
        }

        ScrollPane scrollPane = new ScrollPane(orderRows);
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setPrefViewportHeight(280);
        scrollPane.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-padding: 0;");

        VBox content = new VBox(12, customerCard, sectionTitle, scrollPane);
        content.setStyle("-fx-background-color: #FFFCFC; -fx-padding: 4 2 2 2;");
        pane.setContent(content);
        dialog.showAndWait();
    }

    private HBox createOrderHistoryRow(OrderHistoryEntry order) {
        Label orderId = new Label("Order #" + order.orderId());
        orderId.setStyle("-fx-text-fill: #7A1835; -fx-font-size: 13px; -fx-font-weight: bold;");
        Label date = new Label(order.date());
        date.setStyle("-fx-text-fill: #906A78; -fx-font-size: 11px;");
        VBox orderInfo = new VBox(4, orderId, date);
        HBox.setHgrow(orderInfo, Priority.ALWAYS);

        String label = order.status() == null || order.status().isBlank() ? "Unknown" : order.status();
        Label status = new Label(label);
        status.setAlignment(Pos.CENTER);
        status.setMinWidth(86);
        status.setStyle(statusBadgeStyle(label));

        Label total = new Label(String.format(Locale.US, "%.2f NIS", order.total()));
        total.setMinWidth(105);
        total.setAlignment(Pos.CENTER_RIGHT);
        total.setStyle("-fx-text-fill: #8D2346; -fx-font-size: 12px; -fx-font-weight: bold;");

        HBox row = new HBox(12, orderInfo, status, total);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle("-fx-background-color: #FFF8F9; -fx-border-color: #F3DDE1; -fx-border-radius: 10; -fx-background-radius: 10; -fx-padding: 10 12;");
        return row;
    }

    private String statusBadgeStyle(String status) {
        String normalized = status.toLowerCase(Locale.ROOT);
        if (normalized.equals("completed")) {
            return "-fx-background-color: #F1DDF0; -fx-text-fill: #773A70; -fx-background-radius: 14; -fx-padding: 5 10; -fx-font-size: 11px; -fx-font-weight: bold;";
        }
        if (normalized.equals("ready")) {
            return "-fx-background-color: #E6F0D8; -fx-text-fill: #49652C; -fx-background-radius: 14; -fx-padding: 5 10; -fx-font-size: 11px; -fx-font-weight: bold;";
        }
        if (normalized.equals("pending")) {
            return "-fx-background-color: #FFF0D1; -fx-text-fill: #805C22; -fx-background-radius: 14; -fx-padding: 5 10; -fx-font-size: 11px; -fx-font-weight: bold;";
        }
        return "-fx-background-color: #FCE7EC; -fx-text-fill: #8D2346; -fx-background-radius: 14; -fx-padding: 5 10; -fx-font-size: 11px; -fx-font-weight: bold;";
    }

    private record OrderHistoryEntry(int orderId, String date, String status, BigDecimal total) { }

    private static class CustomerRow {
        private final SimpleStringProperty customerId, name, phone;
        private final SimpleIntegerProperty totalOrders, completedOrders;
        private final SimpleObjectProperty<BigDecimal> totalSpent;
        private CustomerRow(String customerId, String name, String phone, int totalOrders,
                            int completedOrders, BigDecimal totalSpent) {
            this.customerId = new SimpleStringProperty(customerId);
            this.name = new SimpleStringProperty(name);
            this.phone = new SimpleStringProperty(phone);
            this.totalOrders = new SimpleIntegerProperty(totalOrders);
            this.completedOrders = new SimpleIntegerProperty(completedOrders);
            this.totalSpent = new SimpleObjectProperty<>(totalSpent);
        }
    }
}
