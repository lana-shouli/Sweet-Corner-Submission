package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableCell;
import javafx.scene.control.Tooltip;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.geometry.Pos;
import javafx.animation.FadeTransition;
import javafx.util.Duration;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.stage.Stage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

public class ManagerDashboardController {

    // Logged-in Manager ID
    private int managerId;

    public void setManagerId(int managerId) {
        this.managerId = managerId;
        ManagerSidebarNavigation.setManagerId(managerId);
    }

    // Welcome
    @FXML
    private Label managerNameLabel;

    // Dashboard Cards
    @FXML
    private Label todaySalesLabel;

    @FXML
    private Label todayOrdersLabel;

    @FXML
    private Label pendingOrdersLabel;

    @FXML
    private Label lowStockLabel;

    @FXML
    private Label employeesLabel;

    // Quick Alerts
    @FXML
    private Label lowMaterialsAlertLabel;

    @FXML
    private Label dueOrdersAlertLabel;

    @FXML
    private Label pendingAlertLabel;

    // Recent Orders Table
    @FXML
    private TableView<RecentOrder> recentOrdersTable;

    @FXML
    private TableColumn<RecentOrder, Integer> orderIdColumn;

    @FXML
    private TableColumn<RecentOrder, String> customerColumn;

    @FXML
    private TableColumn<RecentOrder, String> dateColumn;

    @FXML
    private TableColumn<RecentOrder, String> statusColumn;

    @FXML
    private TableColumn<RecentOrder, String> totalColumn;

    // Sales Chart
    @FXML
    private BarChart<String, Number> salesChart;

    // Top Selling Products
    @FXML
    private Label topProduct1NameLabel;

    @FXML
    private Label topProduct1CountLabel;

    @FXML
    private Label topProduct2NameLabel;

    @FXML
    private Label topProduct2CountLabel;

    @FXML
    private Label topProduct3NameLabel;

    @FXML
    private Label topProduct3CountLabel;

    // Initialize Dashboard
    @FXML
    public void initialize() {

        setupRecentOrdersTable();
        styleRecentOrdersTable();
        styleSalesChart();

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            loadDashboardCards(connection);
            loadQuickAlerts(connection);
            loadRecentOrders(connection);
            loadSalesChart(connection);
            loadTopSellingProducts(connection);

            styleQuickAlerts();
            styleTopSellingProducts();

        } catch (SQLException e) {

            e.printStackTrace();
            System.out.println("Error loading manager dashboard.");
        }
    }

    // Manager Name
    public void setManagerName(String firstName, String lastName) {

        ManagerSidebarNavigation.setManagerName(firstName, lastName);

        managerNameLabel.setText(
                "Welcome, Manager " + firstName + " " + lastName + "!"
        );
    }

    // Dashboard Cards
    private void loadDashboardCards(Connection connection)
            throws SQLException {

        String salesSQL = """
                SELECT COALESCE(SUM(subtotal - discount), 0)
                FROM orders
                WHERE order_date = CURRENT_DATE
                  AND status = 'Completed'
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(salesSQL);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                todaySalesLabel.setText(
                        String.format("₪%.2f", rs.getDouble(1))
                );
            }
        }

        String todayOrdersSQL = """
                SELECT COUNT(*)
                FROM orders
                WHERE order_date = CURRENT_DATE
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(todayOrdersSQL);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                todayOrdersLabel.setText(
                        String.valueOf(rs.getInt(1))
                );
            }
        }

        String pendingSQL = """
                SELECT COUNT(*)
                FROM orders
                WHERE status = 'Pending'
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(pendingSQL);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                pendingOrdersLabel.setText(
                        String.valueOf(rs.getInt(1))
                );
            }
        }

        String lowStockSQL = """
                SELECT COUNT(*)
                FROM raw_material
                WHERE quantity <= minimum_quantity
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(lowStockSQL);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                lowStockLabel.setText(
                        String.valueOf(rs.getInt(1))
                );
            }
        }

        String employeesSQL = """
                SELECT COUNT(*)
                FROM employee
                WHERE status = 'Active'
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(employeesSQL);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                employeesLabel.setText(
                        String.valueOf(rs.getInt(1))
                );
            }
        }
    }

    // Quick Alerts
    private void loadQuickAlerts(Connection connection)
            throws SQLException {

        String materialsSQL = """
                SELECT COUNT(*)
                FROM raw_material
                WHERE quantity <= minimum_quantity
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(materialsSQL);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                lowMaterialsAlertLabel.setText(
                        rs.getInt(1)
                                + " raw materials reached minimum quantity"
                );
            }
        }

        String dueOrdersSQL = """
                SELECT COUNT(*)
                FROM orders
                WHERE required_date = CURRENT_DATE
                  AND status <> 'Completed'
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(dueOrdersSQL);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                dueOrdersAlertLabel.setText(
                        rs.getInt(1) + " orders are due today"
                );
            }
        }

        String pendingSQL = """
                SELECT COUNT(*)
                FROM orders
                WHERE status = 'Pending'
                """;

        try (PreparedStatement ps =
                     connection.prepareStatement(pendingSQL);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                pendingAlertLabel.setText(
                        rs.getInt(1) + " orders are still pending"
                );
            }
        }
    }

    // Style Quick Alerts
    private void styleQuickAlerts() {

        lowMaterialsAlertLabel.setMaxWidth(Double.MAX_VALUE);
        dueOrdersAlertLabel.setMaxWidth(Double.MAX_VALUE);
        pendingAlertLabel.setMaxWidth(Double.MAX_VALUE);

        lowMaterialsAlertLabel.setWrapText(true);
        dueOrdersAlertLabel.setWrapText(true);
        pendingAlertLabel.setWrapText(true);

        lowMaterialsAlertLabel.setStyle(
                "-fx-background-color: #FFF0F4;" +
                        "-fx-background-radius: 12;" +
                        "-fx-padding: 12;" +
                        "-fx-text-fill: #B74775;" +
                        "-fx-font-size: 12px;" +
                        "-fx-font-weight: bold;"
        );

        dueOrdersAlertLabel.setStyle(
                "-fx-background-color: #FFF6E9;" +
                        "-fx-background-radius: 12;" +
                        "-fx-padding: 12;" +
                        "-fx-text-fill: #C18432;" +
                        "-fx-font-size: 12px;" +
                        "-fx-font-weight: bold;"
        );

        pendingAlertLabel.setStyle(
                "-fx-background-color: #F4EDFA;" +
                        "-fx-background-radius: 12;" +
                        "-fx-padding: 12;" +
                        "-fx-text-fill: #9364B5;" +
                        "-fx-font-size: 12px;" +
                        "-fx-font-weight: bold;"
        );
    }

    // Recent Orders Table Setup
    private void setupRecentOrdersTable() {

        orderIdColumn.setCellValueFactory(
                new PropertyValueFactory<>("orderId")
        );

        customerColumn.setCellValueFactory(
                new PropertyValueFactory<>("customer")
        );

        dateColumn.setCellValueFactory(
                new PropertyValueFactory<>("date")
        );

        statusColumn.setCellValueFactory(
                new PropertyValueFactory<>("status")
        );

        totalColumn.setCellValueFactory(
                new PropertyValueFactory<>("total")
        );

        statusColumn.setCellFactory(column ->
                new TableCell<RecentOrder, String>() {

                    private final Label statusLabel = new Label();

                    @Override
                    protected void updateItem(String status, boolean empty) {

                        super.updateItem(status, empty);

                        if (empty || status == null) {
                            setGraphic(null);
                        } else {

                            statusLabel.setText(status);
                            statusLabel.setAlignment(Pos.CENTER);

                            String background;
                            String foreground;

                            switch (status) {

                                case "Completed":
                                    background = "#E2F4E9";
                                    foreground = "#39845A";
                                    break;

                                case "Pending":
                                    background = "#FFF0D9";
                                    foreground = "#C18432";
                                    break;

                                case "Preparing":
                                    background = "#E4EDFF";
                                    foreground = "#5275B8";
                                    break;

                                case "Ready":
                                    background = "#F0E5FA";
                                    foreground = "#9364B5";
                                    break;

                                default:
                                    background = "#F1E9ED";
                                    foreground = "#806575";
                            }

                            statusLabel.setStyle(
                                    "-fx-background-color: " + background + ";" +
                                            "-fx-text-fill: " + foreground + ";" +
                                            "-fx-background-radius: 12;" +
                                            "-fx-padding: 5 10 5 10;" +
                                            "-fx-font-size: 11px;" +
                                            "-fx-font-weight: bold;"
                            );

                            setAlignment(Pos.CENTER);
                            setGraphic(statusLabel);
                        }
                    }
                }
        );
    }

    // Style Recent Orders Table
    private void styleRecentOrdersTable() {

        recentOrdersTable.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY
        );

        recentOrdersTable.setFixedCellSize(38);

        recentOrdersTable.setStyle(
                "-fx-background-color: white;" +
                        "-fx-background-radius: 10;" +
                        "-fx-border-color: #F0DCE6;" +
                        "-fx-border-radius: 10;" +
                        "-fx-table-cell-border-color: #F5E7EE;" +
                        "-fx-selection-bar: #F5DCE8;" +
                        "-fx-selection-bar-non-focused: #F5DCE8;"
        );

        orderIdColumn.setMinWidth(45);
        customerColumn.setMinWidth(85);
        dateColumn.setMinWidth(80);
        statusColumn.setMinWidth(90);
        totalColumn.setMinWidth(75);

        orderIdColumn.setPrefWidth(55);
        customerColumn.setPrefWidth(115);
        dateColumn.setPrefWidth(90);
        statusColumn.setPrefWidth(100);
        totalColumn.setPrefWidth(80);

        recentOrdersTable.setRowFactory(table -> {

            TableRow<RecentOrder> row = new TableRow<>();

            row.itemProperty().addListener(
                    (observable, oldItem, newItem) ->
                            updateRowStyle(row)
            );

            row.hoverProperty().addListener(
                    (observable, oldValue, newValue) ->
                            updateRowStyle(row)
            );

            return row;
        });

        Platform.runLater(() -> {

            for (Node node :
                    recentOrdersTable.lookupAll(".column-header")) {

                node.setStyle(
                        "-fx-background-color: #B94F7F;" +
                                "-fx-border-color: #D58AAA;" +
                                "-fx-size: 36px;"
                );

                for (Node child : node.lookupAll(".label")) {
                    child.setStyle(
                            "-fx-text-fill: white;" +
                                    "-fx-font-weight: bold;" +
                                    "-fx-font-size: 11px;"
                    );
                }
            }

            Node header = recentOrdersTable.lookup(
                    ".column-header-background"
            );

            if (header != null) {
                header.setStyle("-fx-background-color: #B94F7F;");
            }
        });
    }

    // Update Table Row Style
    private void updateRowStyle(TableRow<RecentOrder> row) {

        if (row.isEmpty()) {
            row.setStyle("-fx-background-color: white;");
            return;
        }

        if (row.isHover()) {

            row.setStyle(
                    "-fx-background-color: #FCEAF2;" +
                            "-fx-border-color: transparent transparent #F1D5E2 transparent;"
            );

        } else if (row.getIndex() % 2 == 0) {

            row.setStyle(
                    "-fx-background-color: #FFFFFF;" +
                            "-fx-border-color: transparent transparent #F4EDF0 transparent;"
            );

        } else {

            row.setStyle(
                    "-fx-background-color: #FFF8FB;" +
                            "-fx-border-color: transparent transparent #F4EDF0 transparent;"
            );
        }
    }

    // Load Recent Orders
    private void loadRecentOrders(Connection connection)
            throws SQLException {

        ObservableList<RecentOrder> orders =
                FXCollections.observableArrayList();

        String sql = """
                SELECT
                    o.order_id,
                    c.first_name || ' ' || c.last_name AS customer_name,
                    o.order_date,
                    o.status,
                    o.subtotal - o.discount AS total
                FROM orders o
                JOIN customer c
                    ON o.customer_id = c.customer_id
                ORDER BY o.order_date DESC, o.order_id DESC
                LIMIT 5
                """;

        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                orders.add(new RecentOrder(
                        rs.getInt("order_id"),
                        rs.getString("customer_name"),
                        rs.getDate("order_date").toString(),
                        rs.getString("status"),
                        String.format("₪%.2f", rs.getDouble("total"))
                ));
            }
        }

        recentOrdersTable.setItems(orders);
    }

    // Style Sales Chart
    private void styleSalesChart() {

        salesChart.setAnimated(true);
        salesChart.setLegendVisible(false);
        salesChart.setVerticalGridLinesVisible(false);
        salesChart.setHorizontalGridLinesVisible(true);
        salesChart.setHorizontalZeroLineVisible(false);
        salesChart.setVerticalZeroLineVisible(false);
        salesChart.setAlternativeRowFillVisible(false);
        salesChart.setAlternativeColumnFillVisible(false);
        salesChart.setCategoryGap(30);
        salesChart.setBarGap(5);

        salesChart.setStyle(
                "-fx-background-color: transparent;" +
                        "-fx-padding: 8;"
        );

        Platform.runLater(() -> {

            salesChart.applyCss();

            salesChart.lookupAll(".chart-plot-background")
                    .forEach(node ->
                            node.setStyle("-fx-background-color: #FFFFFF;")
                    );

            salesChart.lookupAll(".chart-horizontal-grid-lines")
                    .forEach(node ->
                            node.setStyle(
                                    "-fx-stroke: #F2DCE7;" +
                                            "-fx-stroke-dash-array: 4 4;"
                            )
                    );

            salesChart.lookupAll(".axis")
                    .forEach(node ->
                            node.setStyle(
                                    "-fx-tick-label-fill: #765568;" +
                                            "-fx-font-size: 11px;"
                            )
                    );

            salesChart.lookupAll(".axis-tick-mark")
                    .forEach(node ->
                            node.setStyle("-fx-stroke: #E7CCD9;")
                    );
        });
    }

    // Style Each Chart Bar
    private void styleChartBar(XYChart.Data<String, Number> data) {

        data.nodeProperty().addListener(
                (observable, oldNode, newNode) -> {

                    if (newNode == null) {
                        return;
                    }

                    newNode.setStyle(
                            "-fx-bar-fill: #D65A91;" +
                                    "-fx-background-color: linear-gradient(to top, #A93D76, #E86FA8);" +
                                    "-fx-background-radius: 10 10 0 0;" +
                                    "-fx-effect: dropshadow(gaussian, rgba(190,65,125,0.25), 8, 0.2, 0, 2);"
                    );

                    Tooltip tooltip = new Tooltip(
                            data.getXValue() +
                                    "\nSales: ₪" +
                                    String.format("%.2f", data.getYValue().doubleValue())
                    );

                    tooltip.setStyle(
                            "-fx-background-color: #92365F;" +
                                    "-fx-text-fill: white;" +
                                    "-fx-font-size: 12px;" +
                                    "-fx-padding: 8;"
                    );

                    Tooltip.install(newNode, tooltip);

                    FadeTransition fade = new FadeTransition(
                            Duration.millis(700), newNode
                    );

                    fade.setFromValue(0);
                    fade.setToValue(1);
                    fade.play();
                }
        );
    }

    // Sales Overview - Last 7 Days
    private void loadSalesChart(Connection connection)
            throws SQLException {

        salesChart.getData().clear();

        Map<LocalDate, Double> salesData = new HashMap<>();

        String sql = """
                SELECT
                    order_date,
                    COALESCE(SUM(subtotal - discount), 0) AS daily_sales
                FROM orders
                WHERE status = 'Completed'
                  AND order_date >= CURRENT_DATE - 6
                  AND order_date <= CURRENT_DATE
                GROUP BY order_date
                ORDER BY order_date
                """;

        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                LocalDate date =
                        rs.getDate("order_date").toLocalDate();

                double sales = rs.getDouble("daily_sales");

                salesData.put(date, sales);
            }
        }

        XYChart.Series<String, Number> series =
                new XYChart.Series<>();

        series.setName("Sales");

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern("dd/MM");

        for (int i = 6; i >= 0; i--) {

            LocalDate date = LocalDate.now().minusDays(i);

            double sales = salesData.getOrDefault(date, 0.0);

            XYChart.Data<String, Number> data =
                    new XYChart.Data<>(
                            date.format(formatter),
                            sales
                    );

            styleChartBar(data);
            series.getData().add(data);
        }

        salesChart.getData().add(series);
    }

    // Style Top Selling Products
    private void styleTopSellingProducts() {

        Label[] names = {
                topProduct1NameLabel,
                topProduct2NameLabel,
                topProduct3NameLabel
        };

        Label[] counts = {
                topProduct1CountLabel,
                topProduct2CountLabel,
                topProduct3CountLabel
        };

        String[] backgrounds = {
                "#FCE6EF",
                "#F0E5FA",
                "#F5EFF2"
        };

        String[] colors = {
                "#B74775",
                "#9364B5",
                "#927B88"
        };

        for (int i = 0; i < 3; i++) {

            names[i].setMaxWidth(Double.MAX_VALUE);

            names[i].setStyle(
                    "-fx-background-color: " + backgrounds[i] + ";" +
                            "-fx-background-radius: 10;" +
                            "-fx-padding: 9 12 9 12;" +
                            "-fx-text-fill: " + colors[i] + ";" +
                            "-fx-font-size: 13px;" +
                            "-fx-font-weight: bold;"
            );

            counts[i].setStyle(
                    "-fx-background-color: #F7EFF3;" +
                            "-fx-background-radius: 10;" +
                            "-fx-padding: 7 10 7 10;" +
                            "-fx-text-fill: " + colors[i] + ";" +
                            "-fx-font-size: 11px;" +
                            "-fx-font-weight: bold;"
            );
        }
    }

    // Top Selling Products
    private void loadTopSellingProducts(Connection connection)
            throws SQLException {

        topProduct1NameLabel.setText("No product");
        topProduct1CountLabel.setText("0 sold");

        topProduct2NameLabel.setText("No product");
        topProduct2CountLabel.setText("0 sold");

        topProduct3NameLabel.setText("No product");
        topProduct3CountLabel.setText("0 sold");

        String sql = """
                SELECT
                    p.name,
                    SUM(oi.ordered_quantity) AS total_sold
                FROM order_item oi
                JOIN orders o
                    ON oi.order_id = o.order_id
                JOIN product p
                    ON oi.product_id = p.product_id
                WHERE o.status = 'Completed'
                GROUP BY p.name
                ORDER BY total_sold DESC, p.name ASC
                LIMIT 3
                """;

        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            int rank = 1;

            while (rs.next()) {

                String productName = rs.getString("name");
                int totalSold = rs.getInt("total_sold");

                switch (rank) {

                    case 1:
                        topProduct1NameLabel.setText(productName);
                        topProduct1CountLabel.setText(totalSold + " sold");
                        break;

                    case 2:
                        topProduct2NameLabel.setText(productName);
                        topProduct2CountLabel.setText(totalSold + " sold");
                        break;

                    case 3:
                        topProduct3NameLabel.setText(productName);
                        topProduct3CountLabel.setText(totalSold + " sold");
                        break;
                }

                rank++;
            }
        }
    }

    // Recent Order Model
    public static class RecentOrder {

        private final Integer orderId;
        private final StringProperty customer;
        private final StringProperty date;
        private final StringProperty status;
        private final StringProperty total;

        public RecentOrder(
                Integer orderId,
                String customer,
                String date,
                String status,
                String total) {

            this.orderId = orderId;
            this.customer = new SimpleStringProperty(customer);
            this.date = new SimpleStringProperty(date);
            this.status = new SimpleStringProperty(status);
            this.total = new SimpleStringProperty(total);
        }

        public Integer getOrderId() {
            return orderId;
        }

        public String getCustomer() {
            return customer.get();
        }

        public String getDate() {
            return date.get();
        }

        public String getStatus() {
            return status.get();
        }

        public String getTotal() {
            return total.get();
        }
    }

    // Open Profile Page
    @FXML
    private void openProfile() {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/profilepage.fxml")
            );

            Scene scene = new Scene(loader.load());

            ProfileController controller = loader.getController();
            controller.setEmployeeId(managerId);

            Stage stage = (Stage) managerNameLabel.getScene().getWindow();

            stage.setScene(scene);
            stage.setTitle("Sweet Corner - My Profile");
            stage.show();

        } catch (Exception e) {

            e.printStackTrace();
            System.out.println("Could not open profile page.");
        }
    }
    // Open Suppliers Page
    @FXML

    private void openSuppliers() {

        System.out.println("Suppliers button clicked");

        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/Suppliers.fxml")
            );

            Scene scene = new Scene(loader.load());

            Stage stage = (Stage) managerNameLabel.getScene().getWindow();

            stage.setScene(scene);
            stage.setTitle("Sweet Corner - Suppliers");
            stage.show();

        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("Could not open suppliers page.");
        }
    }
    @FXML
    private void openEmployees() {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/Employees.fxml")
            );

            Scene scene = new Scene(loader.load());

            Stage stage = (Stage) managerNameLabel
                    .getScene().getWindow();

            stage.setScene(scene);
            stage.setTitle("Sweet Corner - Employees");
            stage.show();

        } catch (Exception e) {

            e.printStackTrace();

            System.out.println("Could not open employees page.");
        }
    }
    @FXML
    private void openCustomers() {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/Customers.fxml")
            );

            Scene scene = new Scene(loader.load());

            Stage stage = (Stage) managerNameLabel
                    .getScene().getWindow();

            stage.setScene(scene);

            stage.setTitle("Sweet Corner - Customers");

            stage.show();

        } catch (Exception e) {

            e.printStackTrace();

            System.out.println("Could not open customers page.");
        }
    }
    @FXML
    private void openProducts() {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/Products.fxml")
            );

            Scene scene = new Scene(loader.load());

            Stage stage = (Stage) managerNameLabel
                    .getScene().getWindow();

            stage.setScene(scene);

            stage.setTitle("Sweet Corner - Products");

            stage.show();

        } catch (Exception e) {

            e.printStackTrace();

            System.out.println("Could not open products page.");
        }
    }
    @FXML
    private void openRawMaterials() {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/RawMaterials.fxml")
            );

            Scene scene = new Scene(loader.load());

            Stage stage = (Stage) managerNameLabel
                    .getScene().getWindow();

            stage.setScene(scene);

            stage.setTitle("Sweet Corner - Raw Materials");

            stage.show();

        } catch (Exception e) {

            e.printStackTrace();

            System.out.println("Could not open raw materials page.");
        }
    }
    @FXML
    private void openOrders() {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/Orders.fxml")
            );

            Scene scene = new Scene(loader.load());

            Stage stage = (Stage) managerNameLabel
                    .getScene().getWindow();

            stage.setScene(scene);

            stage.setTitle("Sweet Corner - Orders");

            stage.show();

        } catch (Exception e) {

            e.printStackTrace();

            System.out.println("Could not open orders page.");
        }
    }
    @FXML
    private void navigateSidebar(javafx.event.ActionEvent event) {
        ManagerSidebarNavigation.navigate(event);
    }

}




