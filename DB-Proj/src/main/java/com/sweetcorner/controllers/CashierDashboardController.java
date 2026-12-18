package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class CashierDashboardController {
    @FXML private Label welcomeLabel, dateLabel, timeLabel, myOrdersTodayLabel, pendingOrdersLabel, readyOrdersLabel, salesTodayLabel;
    @FXML private TableView<RecentOrder> recentOrdersTable;
    @FXML private TableColumn<RecentOrder, String> orderIdColumn, customerColumn, dateColumn, statusColumn, totalColumn;
    @FXML private Button dashboardNavigationButton, sidebarNewOrderButton, ordersNavigationButton, customersNavigationButton, profileNavigationButton, logoutNavigationButton, viewAllOrdersButton;
    private final ObservableList<RecentOrder> recentOrders = FXCollections.observableArrayList();
    private int cashierId = -1;
    private Runnable dashboardAction, newOrderAction, ordersAction, customersAction, profileAction, logoutAction;

    @FXML private void initialize() {
        dashboardNavigationButton.setOnAction(e -> run(dashboardAction));
        sidebarNewOrderButton.setOnAction(e -> run(newOrderAction));
        ordersNavigationButton.setOnAction(e -> run(ordersAction));
        customersNavigationButton.setOnAction(e -> run(customersAction));
        profileNavigationButton.setOnAction(e -> run(profileAction));
        logoutNavigationButton.setOnAction(e -> run(logoutAction));
        viewAllOrdersButton.setOnAction(e -> run(ordersAction));
        orderIdColumn.setCellValueFactory(d -> d.getValue().orderId);
        customerColumn.setCellValueFactory(d -> d.getValue().customer);
        dateColumn.setCellValueFactory(d -> d.getValue().date);
        statusColumn.setCellValueFactory(d -> d.getValue().status);
        totalColumn.setCellValueFactory(d -> d.getValue().total);
        statusColumn.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    setGraphic(null);
                    setStyle("");
                    return;
                }
                String background = switch (status.toLowerCase()) {
                    case "ready" -> "#E6F0D8";
                    case "completed" -> "#F1DDF0";
                    case "pending" -> "#FFF0D1";
                    default -> "#F7E4EB";
                };
                String foreground = switch (status.toLowerCase()) {
                    case "ready" -> "#49652C";
                    case "completed" -> "#773A70";
                    case "pending" -> "#805C22";
                    default -> "#7D173B";
                };
                Label badge = new Label(status);
                badge.setAlignment(javafx.geometry.Pos.CENTER);
                badge.setMinWidth(88);
                badge.setPrefWidth(98);
                badge.setMaxWidth(108);
                badge.setStyle("-fx-background-color: " + background + "; -fx-text-fill: " + foreground
                        + "; -fx-background-radius: 14; -fx-padding: 3 10 3 10; -fx-font-size: 12px;");
                setText(null);
                setGraphic(badge);
                setStyle("-fx-alignment: CENTER; -fx-background-color: transparent; -fx-padding: 3 5;");
            }
        });
        recentOrdersTable.setItems(recentOrders);
        recentOrdersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        recentOrdersTable.setPlaceholder(new Label("No recent orders yet"));
    }

    public void setCashierId(int id) {
        cashierId = id;
        LocalDateTime now = LocalDateTime.now();
        dateLabel.setText(now.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")));
        timeLabel.setText(now.format(DateTimeFormatter.ofPattern("h:mm a")));
        loadDashboardData();
    }

    public void setNavigationCallbacks(Runnable dashboard, Runnable newOrder, Runnable orders, Runnable customers, Runnable profile, Runnable logout) {
        dashboardAction = dashboard; newOrderAction = newOrder; ordersAction = orders;
        customersAction = customers; profileAction = profile; logoutAction = logout;
    }
    private void run(Runnable action) { if (action != null) action.run(); }

    private void loadDashboardData() {
        if (cashierId <= 0) return;
        String employeeSql = "SELECT first_name FROM employee WHERE employee_id = ?";
        String statsSql = """
                SELECT COUNT(*) FILTER (WHERE order_date = CURRENT_DATE) AS today_count,
                       COUNT(*) FILTER (WHERE status = 'Pending') AS pending_count,
                       COUNT(*) FILTER (WHERE status = 'Ready') AS ready_count,
                       COALESCE(SUM(subtotal - discount) FILTER (WHERE order_date = CURRENT_DATE AND status = 'Completed'), 0) AS today_sales
                FROM orders WHERE cashier_id = (SELECT cashier_id FROM cashier WHERE employee_id = ?)
                """;
        String recentSql = """
                SELECT o.order_id, o.order_date, o.status, o.subtotal - o.discount AS total, c.first_name, c.last_name
                FROM orders o LEFT JOIN customer c ON c.customer_id = o.customer_id
                WHERE o.cashier_id = (SELECT cashier_id FROM cashier WHERE employee_id = ?) ORDER BY o.order_date DESC, o.order_id DESC LIMIT 5
                """;
        try (Connection connection = DatabaseConnection.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(employeeSql)) {
                statement.setInt(1, cashierId);
                try (ResultSet rs = statement.executeQuery()) {
                    String name = rs.next() ? rs.getString("first_name") : null;
                    welcomeLabel.setText("Welcome, " + (name == null || name.isBlank() ? "Cashier" : name));
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(statsSql)) {
                statement.setInt(1, cashierId);
                try (ResultSet rs = statement.executeQuery()) {
                    if (rs.next()) {
                        myOrdersTodayLabel.setText(rs.getString("today_count"));
                        pendingOrdersLabel.setText(rs.getString("pending_count"));
                        readyOrdersLabel.setText(rs.getString("ready_count"));
                        BigDecimal sales = rs.getBigDecimal("today_sales");
                        salesTodayLabel.setText(String.format("%.2f", sales == null ? BigDecimal.ZERO : sales));
                    }
                }
            }
            recentOrders.clear();
            try (PreparedStatement statement = connection.prepareStatement(recentSql)) {
                statement.setInt(1, cashierId);
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        String first = rs.getString("first_name"), last = rs.getString("last_name");
                        String customer = ((first == null ? "" : first) + " " + (last == null ? "" : last)).trim();
                        java.sql.Date date = rs.getDate("order_date");
                        BigDecimal total = rs.getBigDecimal("total");
                        recentOrders.add(new RecentOrder("#" + rs.getInt("order_id"), customer.isBlank() ? "Walk-in customer" : customer,
                                date == null ? "—" : date.toLocalDate().format(DateTimeFormatter.ofPattern("MMM d, yyyy")),
                                rs.getString("status"), String.format("%.2f", total == null ? BigDecimal.ZERO : total)));
                    }
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Dashboard Error"); alert.setHeaderText("Could not load the cashier dashboard");
            alert.setContentText("Please check the database connection and try again."); alert.showAndWait();
        }
    }

    public static class RecentOrder {
        private final SimpleStringProperty orderId, customer, date, status, total;
        RecentOrder(String id, String customer, String date, String status, String total) {
            this.orderId = new SimpleStringProperty(id); this.customer = new SimpleStringProperty(customer);
            this.date = new SimpleStringProperty(date); this.status = new SimpleStringProperty(status == null ? "—" : status);
            this.total = new SimpleStringProperty(total);
        }
    }
}
