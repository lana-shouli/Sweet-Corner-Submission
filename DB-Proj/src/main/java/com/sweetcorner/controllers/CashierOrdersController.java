
package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.CustomerInvoicePdf;

import javafx.animation.KeyFrame;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CashierOrdersController {

    private int cashierId = -1;
    private Integer selectedInvoiceOrderId;
    @FXML private Button printInvoiceButton;

    private Timeline notificationTimer;

    private final Set<Integer> lastReadyOrderIds = new HashSet<>();

    private final ObservableList<OrderRow> orderList =
            FXCollections.observableArrayList();

    @FXML private Button activeOrdersButton;
    @FXML private Button completedOrdersButton;
    @FXML private Button dashboardNavigationButton;
    @FXML private Button sidebarNewOrderButton;
    @FXML private Button ordersNavigationButton;
    @FXML private Button customersNavigationButton;
    @FXML private Button profileNavigationButton;
    @FXML private Button logoutNavigationButton;
    @FXML private Button notificationsButton;

    @FXML private TextField searchField;

    @FXML private ComboBox<String> statusFilterCombo;

    @FXML private TableView<OrderRow> ordersTable;

    @FXML private TableColumn<OrderRow, String> orderIdColumn;
    @FXML private TableColumn<OrderRow, String> customerColumn;
    @FXML private TableColumn<OrderRow, String> orderTimeColumn;
    @FXML private TableColumn<OrderRow, String> statusColumn;
    @FXML private TableColumn<OrderRow, String> totalColumn;
    @FXML private TableColumn<OrderRow, Void> actionColumn;

    @FXML private Label tableTitleLabel;
    @FXML private Label ordersCountLabel;

    @FXML private Label detailOrderIdLabel;
    @FXML private Label detailStatusLabel;
    @FXML private Label detailCustomerLabel;
    @FXML private Label detailPhoneLabel;
    @FXML private Label detailDateLabel;
    @FXML private Label detailItemsLabel;

    @FXML private Label subtotalLabel;
    @FXML private Label discountLabel;
    @FXML private Label totalLabel;

    private boolean showingCompleted = false;

    private Stage mainStage;
    private Scene ordersScene;

    // =========================================
    // RECEIVE CASHIER ID
    // =========================================

    public void setCashierId(int cashierId) {

        this.cashierId = cashierId;

        loadOrders();

        refreshReadyNotifications();

        startNotificationTimer();
    }

    // =========================================
    // INITIALIZE
    // =========================================

    @FXML
    public void initialize() {
        printInvoiceButton.setDisable(true);
        printInvoiceButton.setOnAction(event -> {
            if (selectedInvoiceOrderId != null && cashierId > 0) {
                CustomerInvoicePdf.save(printInvoiceButton.getScene().getWindow(), selectedInvoiceOrderId, cashierId);
            }
        });

        setupTable();

        statusFilterCombo.setItems(
                FXCollections.observableArrayList(
                        "All",
                        "Pending",
                        "Preparing",
                        "Ready"
                )
        );

        statusFilterCombo.setValue("All");

        activeOrdersButton.setOnAction(e -> {

            showingCompleted = false;

            updateTabStyle();

            loadOrders();
        });

        completedOrdersButton.setOnAction(e -> {

            showingCompleted = true;

            updateTabStyle();

            loadOrders();
        });

        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> loadOrders()
        );

        statusFilterCombo.setOnAction(e -> loadOrders());

        notificationsButton.setOnAction(e -> showNotifications());

        dashboardNavigationButton.setOnAction(event -> openCashierDashboard());
        sidebarNewOrderButton.setOnAction(event -> openNewOrder());
        ordersNavigationButton.setOnAction(event -> showOrdersPage());
        customersNavigationButton.setOnAction(event -> openCashierCustomers());
        profileNavigationButton.setOnAction(event -> openProfile());
        logoutNavigationButton.setOnAction(event -> logoutToLogin());

        configureSidebarAnimations();
    }

    private void configureSidebarAnimations() {

        List<Button> sidebarButtons = List.of(
                dashboardNavigationButton,
                sidebarNewOrderButton,
                ordersNavigationButton,
                customersNavigationButton,
                profileNavigationButton,
                logoutNavigationButton
        );

        for (Button button : sidebarButtons) {

            button.setOnMouseEntered(event -> animateSidebarButton(button, 4, 1.08));

            button.setOnMouseExited(event -> animateSidebarButton(button, 0, 1));
        }
    }

    private void animateSidebarButton(Button button, double translateX, double iconScale) {

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(150),
                button
        );
        slide.setToX(translateX);
        slide.playFromStart();

        if (button.getGraphic() != null) {
            ScaleTransition iconPulse = new ScaleTransition(
                    Duration.millis(150),
                    button.getGraphic()
            );
            iconPulse.setToX(iconScale);
            iconPulse.setToY(iconScale);
            iconPulse.playFromStart();
        }
    }

    // =========================================
    private void openCashierDashboard() {
        try {
            if (mainStage == null) mainStage = (Stage) notificationsButton.getScene().getWindow();
            if (ordersScene == null) ordersScene = mainStage.getScene();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/cashier_dashboard.fxml"));
            Parent page = loader.load();
            CashierDashboardController controller = loader.getController();
            controller.setNavigationCallbacks(this::openCashierDashboard, this::openNewOrder,
                    this::showOrdersPage, this::openCashierCustomers, this::openProfile, this::logoutToLogin);
            controller.setCashierId(cashierId);
            mainStage.setScene(new Scene(page));
            mainStage.setTitle("Sweet Corner - Cashier Dashboard");
        } catch (Exception exception) {
            exception.printStackTrace();
            showError("Could not open the cashier dashboard.");
        }
    }

    public void openDashboardAfterLogin(Stage stage, Scene ordersPageScene) {
        mainStage = stage;
        ordersScene = ordersPageScene;
        openCashierDashboard();
    }

    private void openCashierCustomers() {
        try {
            if (mainStage == null) mainStage = (Stage) notificationsButton.getScene().getWindow();
            if (ordersScene == null) ordersScene = mainStage.getScene();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/cashier-customer.fxml"));
            Parent page = loader.load();
            CashierCustomerController controller = loader.getController();
            controller.setNavigationCallbacks(
                    () -> runFromCustomerPage(controller, this::openCashierDashboard),
                    () -> runFromCustomerPage(controller, this::openNewOrder),
                    () -> runFromCustomerPage(controller, this::showOrdersPage),
                    () -> runFromCustomerPage(controller, this::openCashierCustomers),
                    () -> runFromCustomerPage(controller, this::openProfile),
                    () -> runFromCustomerPage(controller, this::logoutToLogin));
            mainStage.setScene(new Scene(page));
            mainStage.setTitle("Sweet Corner - Customers");
        } catch (Exception exception) {
            exception.printStackTrace();
            showError("Could not open the customers page.");
        }
    }

    private void runFromCustomerPage(CashierCustomerController source, Runnable navigation) {
        Stage sourceStage = source.getCurrentStage();
        if (sourceStage != null) {
            mainStage = sourceStage;
        }
        navigation.run();
    }

    private void showOrdersPage() {
        if (mainStage == null) {
            mainStage = (Stage) ordersNavigationButton.getScene().getWindow();
        }
        if (ordersScene == null) {
            ordersScene = mainStage.getScene();
        }

        mainStage.setScene(ordersScene);
        mainStage.setTitle("Sweet Corner - Cashier Orders");
        showingCompleted = false;
        updateTabStyle();
        loadOrders();
        refreshReadyNotifications();
    }

    private void openProfile() {
        if (cashierId <= 0) {
            showError("Cashier ID is not available. Please log in again.");
            return;
        }

        try {
            if (mainStage == null) {
                if (profileNavigationButton.getScene() == null) {
                    showError("The cashier window is not available. Please reopen the page.");
                    return;
                }
                mainStage = (Stage) profileNavigationButton.getScene().getWindow();
            }
            if (ordersScene == null) {
                ordersScene = mainStage.getScene();
            }

            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/profilepage.fxml"));
            Parent page = loader.load();
            ProfileController controller = loader.getController();
            controller.setCashierNavigation(
                    cashierId,
                    this::openCashierDashboard,
                    this::openNewOrder,
                    this::showOrdersPage,
                    this::openCashierCustomers,
                    this::logoutToLogin
            );

            mainStage.setScene(new Scene(page));
            mainStage.setTitle("Sweet Corner - My Profile");
        } catch (Exception exception) {
            exception.printStackTrace();
            showError("Could not open the profile page.");
        }
    }

    private void logoutToLogin() {
        try {
            if (notificationTimer != null) {
                notificationTimer.stop();
            }
            if (mainStage == null) {
                mainStage = (Stage) logoutNavigationButton.getScene().getWindow();
            }
            Parent loginPage = FXMLLoader.load(getClass().getResource("/fxml/loginpagefinal.fxml"));
            mainStage.setScene(new Scene(loginPage));
            mainStage.setTitle("Sweet Corner");
            mainStage.show();
        } catch (Exception exception) {
            exception.printStackTrace();
            showError("Could not return to the login page.");
        }
    }
    // OPEN NEW ORDER PAGE
    // =========================================

    private void openNewOrder() {

        if (cashierId == -1) {

            showError("Cashier ID is not available. Please log in again.");

            return;
        }

        try {

            if (mainStage == null) {
                mainStage = (Stage) notificationsButton
                        .getScene()
                        .getWindow();
            }

            // Save current Orders scene
            if (ordersScene == null) {
                ordersScene = mainStage.getScene();
            }

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/neworderpage.fxml")
            );

            Parent page = loader.load();

            NewOrderController controller = loader.getController();

            // Pass logged-in cashier ID
            controller.setCashierId(cashierId);
            controller.setOnDashboard(this::openCashierDashboard);

            // Return to Orders page after finishing
            controller.setOnFinished(() -> {

                mainStage.setScene(ordersScene);

                mainStage.setTitle("Sweet Corner - Cashier Orders");

                showingCompleted = false;

                updateTabStyle();

                loadOrders();

                refreshReadyNotifications();
            });

            mainStage.setScene(new Scene(page));

            mainStage.setTitle("Sweet Corner - New Order");

        } catch (Exception e) {

            e.printStackTrace();

            showError(
                    "Could not open the New Order page.\n\n" +
                            "Check that neworderpage.fxml exists, " +
                            "and its controller is correctly configured."
            );
        }
    }

    // =========================================
    // TABLE SETUP
    // =========================================

    private void setupTable() {

        orderIdColumn.setCellValueFactory(
                new PropertyValueFactory<>("orderId")
        );

        customerColumn.setCellValueFactory(
                new PropertyValueFactory<>("customer")
        );

        orderTimeColumn.setCellValueFactory(
                new PropertyValueFactory<>("orderTime")
        );

        statusColumn.setCellValueFactory(
                new PropertyValueFactory<>("status")
        );

        totalColumn.setCellValueFactory(
                new PropertyValueFactory<>("total")
        );

        ordersTable.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY
        );

        ordersTable.setPlaceholder(
                new Label("No orders found.")
        );

        ordersTable.setItems(orderList);

        orderIdColumn.setStyle("-fx-alignment: CENTER;");
        customerColumn.setStyle("-fx-alignment: CENTER;");
        orderTimeColumn.setStyle("-fx-alignment: CENTER;");
        statusColumn.setStyle("-fx-alignment: CENTER;");
        totalColumn.setStyle("-fx-alignment: CENTER;");
        actionColumn.setStyle("-fx-alignment: CENTER;");

        // Status colors
        statusColumn.setCellFactory(column -> new TableCell<>() {

            @Override
            protected void updateItem(String status, boolean empty) {

                super.updateItem(status, empty);

                if (empty || status == null) {

                    setGraphic(null);
                    setText(null);

                    return;
                }

                Label badge = new Label(status);

                badge.setStyle(getStatusStyle(status));

                setAlignment(Pos.CENTER);

                setGraphic(badge);

                setText(null);
            }
        });

        // View button
        actionColumn.setCellFactory(column -> new TableCell<>() {

            private final Button viewButton = new Button("View");

            {
                viewButton.setStyle(
                        "-fx-background-color: #FCE7EC;" +
                                "-fx-text-fill: #8D2346;" +
                                "-fx-background-radius: 7;" +
                                "-fx-border-color: #F6C4D2;" +
                                "-fx-border-radius: 7;" +
                                "-fx-font-size: 12px;" +
                                "-fx-cursor: hand;"
                );

                viewButton.setMinWidth(55);

                viewButton.setOnAction(event -> {

                    OrderRow order = getTableView()
                            .getItems()
                            .get(getIndex());

                    ordersTable.getSelectionModel().select(order);

                    loadOrderDetails(order);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {

                super.updateItem(item, empty);

                if (empty) {

                    setGraphic(null);

                } else {

                    setAlignment(Pos.CENTER);

                    setGraphic(viewButton);
                }
            }
        });

        // Select row to show details
        ordersTable.getSelectionModel()
                .selectedItemProperty()
                .addListener((obs, oldOrder, newOrder) -> {

                    if (newOrder != null) {

                        loadOrderDetails(newOrder);
                    }
                });
    }

    // =========================================
    // STATUS STYLES
    // =========================================

    private String getStatusStyle(String status) {

        return switch (status) {

            case "Ready" ->
                    "-fx-background-color: #DDF2D0;" +
                            "-fx-text-fill: #397A32;" +
                            "-fx-background-radius: 12;" +
                            "-fx-padding: 5 9 5 9;" +
                            "-fx-font-size: 11px;";

            case "Preparing" ->
                    "-fx-background-color: #FFF0D2;" +
                            "-fx-text-fill: #A66A13;" +
                            "-fx-background-radius: 12;" +
                            "-fx-padding: 5 9 5 9;" +
                            "-fx-font-size: 11px;";

            case "Pending" ->
                    "-fx-background-color: #F0E9EC;" +
                            "-fx-text-fill: #775E68;" +
                            "-fx-background-radius: 12;" +
                            "-fx-padding: 5 9 5 9;" +
                            "-fx-font-size: 11px;";

            case "Completed" ->
                    "-fx-background-color: #EADCF2;" +
                            "-fx-text-fill: #75458A;" +
                            "-fx-background-radius: 12;" +
                            "-fx-padding: 5 9 5 9;" +
                            "-fx-font-size: 11px;";

            default ->
                    "-fx-background-color: #EEEEEE;" +
                            "-fx-text-fill: #555555;" +
                            "-fx-padding: 5 9 5 9;";
        };
    }

    // =========================================
    // LOAD ORDERS
    // =========================================

    private void loadOrders() {

        if (cashierId == -1) {
            return;
        }

        orderList.clear();

        String sql;

        if (showingCompleted) {

            sql = """
                    SELECT
                        o.order_id,
                        o.order_date,
                        o.status,
                        o.subtotal - o.discount AS total,
                        c.first_name,
                        c.last_name
                    FROM orders o
                    LEFT JOIN customer c
                        ON o.customer_id = c.customer_id
                    WHERE o.status = ?
                    AND o.cashier_id = (SELECT cashier_id FROM cashier WHERE employee_id = ?)
                    """;

        } else {

            sql = """
                    SELECT
                        o.order_id,
                        o.order_date,
                        o.status,
                        o.subtotal - o.discount AS total,
                        c.first_name,
                        c.last_name
                    FROM orders o
                    LEFT JOIN customer c
                        ON o.customer_id = c.customer_id
                    WHERE o.status <> ?
                    AND o.cashier_id = (SELECT cashier_id FROM cashier WHERE employee_id = ?)
                    """;
        }

        String search = searchField.getText() == null
                ? ""
                : searchField.getText().trim();

        String selectedStatus = statusFilterCombo.getValue();

        if (!showingCompleted &&
                selectedStatus != null &&
                !selectedStatus.equals("All")) {

            sql += " AND o.status = ? ";
        }

        if (!search.isEmpty()) {

            sql += """
                    AND (
                        CAST(o.order_id AS TEXT) ILIKE ?
                        OR CONCAT(c.first_name, ' ', c.last_name) ILIKE ?
                    )
                    """;
        }

        sql += " ORDER BY o.order_date DESC, o.order_id DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            int index = 1;

            stmt.setString(index++, "Completed");

            stmt.setInt(index++, cashierId);

            if (!showingCompleted &&
                    selectedStatus != null &&
                    !selectedStatus.equals("All")) {

                stmt.setString(index++, selectedStatus);
            }

            if (!search.isEmpty()) {

                stmt.setString(index++, "%" + search + "%");

                stmt.setString(index++, "%" + search + "%");
            }

            try (ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {

                    String firstName = rs.getString("first_name");

                    String lastName = rs.getString("last_name");

                    String customerName =
                            (firstName == null ? "" : firstName) +
                                    " " +
                                    (lastName == null ? "" : lastName);

                    OrderRow order = new OrderRow(

                            String.valueOf(rs.getInt("order_id")),

                            customerName.trim(),

                            rs.getDate("order_date") == null
                                    ? ""
                                    : rs.getDate("order_date").toString(),

                            rs.getString("status"),

                            String.format("%.2f NIS",
                                    rs.getBigDecimal("total"))
                    );

                    orderList.add(order);
                }
            }

            tableTitleLabel.setText(
                    showingCompleted
                            ? "Completed Orders"
                            : "Active Orders"
            );

            ordersCountLabel.setText(
                    orderList.size() + " Orders"
            );

            if (!orderList.isEmpty()) {

                ordersTable.getSelectionModel().selectFirst();

            } else {

                ordersTable.getSelectionModel().clearSelection();

                clearOrderDetails();
            }

        } catch (Exception e) {

            e.printStackTrace();

            showError("Could not load orders from database.");
        }
    }

    // =========================================
    // LOAD ORDER DETAILS
    // =========================================

    private void loadOrderDetails(OrderRow order) {
        selectedInvoiceOrderId = null;
        printInvoiceButton.setDisable(true);

        String orderSql = """
                SELECT
                    o.order_id,
                    o.order_date,
                    o.status,
                    o.subtotal,
                    o.discount,
                    o.subtotal - o.discount AS total,
                    c.first_name,
                    c.last_name,
                    c.phone
                FROM orders o
                LEFT JOIN customer c
                    ON o.customer_id = c.customer_id
                WHERE o.order_id = ?
                AND o.cashier_id = (SELECT cashier_id FROM cashier WHERE employee_id = ?)
                """;

        String itemsSql = """
                SELECT
                    p.name,
                    p.size,
                    oi.ordered_quantity,
                    oi.order_item_price,
                    oi.message,
                    oi.decoration,
                    oi.preparation_type
                FROM order_item oi
                JOIN product p
                    ON oi.product_id = p.product_id
                JOIN orders o
                    ON oi.order_id = o.order_id
                WHERE oi.order_id = ?
                AND o.cashier_id = (SELECT cashier_id FROM cashier WHERE employee_id = ?)
                """;

        try (Connection conn = DatabaseConnection.getConnection()) {

            try (PreparedStatement stmt =
                         conn.prepareStatement(orderSql)) {

                stmt.setInt(1, Integer.parseInt(order.getOrderId()));

                stmt.setInt(2, cashierId);

                try (ResultSet rs = stmt.executeQuery()) {

                    if (rs.next()) {

                        detailOrderIdLabel.setText(
                                "Order #" + rs.getInt("order_id")
                        );

                        detailStatusLabel.setText(
                                rs.getString("status")
                        );

                        detailCustomerLabel.setText(
                                "Customer: " +
                                        rs.getString("first_name") + " " +
                                        rs.getString("last_name")
                        );

                        detailPhoneLabel.setText(
                                "Phone: " + rs.getString("phone")
                        );

                        detailDateLabel.setText(
                                "Order Date: " + rs.getDate("order_date")
                        );

                        subtotalLabel.setText(
                                String.format("%.2f NIS",
                                        rs.getBigDecimal("subtotal"))
                        );

                        discountLabel.setText(
                                String.format("%.2f NIS",
                                        rs.getBigDecimal("discount"))
                        );

                        totalLabel.setText(
                                String.format("%.2f NIS",
                                        rs.getBigDecimal("total"))
                        );
                    }
                }
            }

            StringBuilder items = new StringBuilder();

            try (PreparedStatement stmt =
                         conn.prepareStatement(itemsSql)) {

                stmt.setInt(1, Integer.parseInt(order.getOrderId()));

                stmt.setInt(2, cashierId);

                try (ResultSet rs = stmt.executeQuery()) {

                    while (rs.next()) {

                        items.append("• ")
                                .append(rs.getString("name"))
                                .append(" (")
                                .append(rs.getString("size"))
                                .append(")")
                                .append("\nQuantity: ")
                                .append(rs.getInt("ordered_quantity"))
                                .append("\nPrice: ")
                                .append(rs.getBigDecimal("order_item_price"));

                        String message = rs.getString("message");

                        String decoration = rs.getString("decoration");

                        String preparation = rs.getString("preparation_type");

                        if (message != null && !message.isBlank()) {

                            items.append("\nMessage: ").append(message);
                        }

                        if (decoration != null && !decoration.isBlank()) {

                            items.append("\nDecoration: ").append(decoration);
                        }

                        if (preparation != null && !preparation.isBlank()) {

                            items.append("\nPreparation: ").append(preparation);
                        }

                        items.append("\n\n");
                    }
                }
            }

            detailItemsLabel.setText(
                    items.length() == 0
                            ? "No items found."
                            : items.toString()
            );

            if (items.length() > 0 && !detailOrderIdLabel.getText().equals("Select an order")) {
                selectedInvoiceOrderId = Integer.parseInt(order.getOrderId());
                printInvoiceButton.setDisable(false);
            }

        } catch (Exception e) {

            e.printStackTrace();

            showError("Could not load order details.");
        }
    }

    // =========================================
    // NOTIFICATION TIMER
    // =========================================

    private void startNotificationTimer() {

        if (notificationTimer != null) {

            notificationTimer.stop();
        }

        notificationTimer = new Timeline(
                new KeyFrame(
                        Duration.seconds(5),
                        event -> refreshReadyNotifications()
                )
        );

        notificationTimer.setCycleCount(Timeline.INDEFINITE);

        notificationTimer.play();
    }

    // =========================================
    // GET READY ORDERS
    // =========================================

    private List<ReadyOrder> getReadyOrders() {

        List<ReadyOrder> readyOrders = new ArrayList<>();

        String sql = """
                SELECT
                    o.order_id,
                    c.first_name,
                    c.last_name
                FROM orders o
                LEFT JOIN customer c
                    ON o.customer_id = c.customer_id
                WHERE o.status = 'Ready'
                AND o.cashier_id = (SELECT cashier_id FROM cashier WHERE employee_id = ?)
                ORDER BY o.order_date DESC, o.order_id DESC
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, cashierId);

            try (ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {

                    String firstName = rs.getString("first_name");

                    String lastName = rs.getString("last_name");

                    String customerName =
                            (firstName == null ? "" : firstName) +
                                    " " +
                                    (lastName == null ? "" : lastName);

                    readyOrders.add(
                            new ReadyOrder(
                                    rs.getInt("order_id"),
                                    customerName.trim()
                            )
                    );
                }
            }

        } catch (Exception e) {

            e.printStackTrace();
        }

        return readyOrders;
    }

    // =========================================
    // REFRESH NOTIFICATIONS
    // =========================================

    private void refreshReadyNotifications() {

        if (cashierId == -1) {
            return;
        }

        List<ReadyOrder> readyOrders = getReadyOrders();

        Set<Integer> currentIds = new HashSet<>();

        for (ReadyOrder order : readyOrders) {

            currentIds.add(order.orderId);
        }

        notificationsButton.setText(
                "🔔  " + readyOrders.size()
        );

        if (!currentIds.equals(lastReadyOrderIds)) {

            lastReadyOrderIds.clear();

            lastReadyOrderIds.addAll(currentIds);

            loadOrders();
        }
    }

    // =========================================
    // SHOW NOTIFICATIONS MENU
    // =========================================

    private void showNotifications() {

        List<ReadyOrder> readyOrders = getReadyOrders();

        notificationsButton.setText(
                "🔔  " + readyOrders.size()
        );

        ContextMenu menu = new ContextMenu();

        MenuItem title = new MenuItem(
                "Ready Orders (" + readyOrders.size() + ")"
        );

        title.setDisable(true);

        menu.getItems().add(title);

        menu.getItems().add(new SeparatorMenuItem());

        if (readyOrders.isEmpty()) {

            MenuItem emptyItem = new MenuItem(
                    "No ready orders right now"
            );

            emptyItem.setDisable(true);

            menu.getItems().add(emptyItem);

        } else {

            for (ReadyOrder readyOrder : readyOrders) {

                Menu orderMenu = new Menu(
                        "Order #" + readyOrder.orderId +
                                " - " + readyOrder.customerName
                );

                MenuItem viewItem = new MenuItem("View Order");

                viewItem.setOnAction(e ->
                        showReadyOrder(readyOrder.orderId)
                );

                MenuItem completeItem =
                        new MenuItem("Mark as Completed");

                completeItem.setOnAction(e ->
                        markOrderCompleted(readyOrder.orderId)
                );

                orderMenu.getItems().addAll(
                        viewItem,
                        completeItem
                );

                menu.getItems().add(orderMenu);
            }
        }

        menu.show(
                notificationsButton,
                Side.BOTTOM,
                0,
                0
        );
    }

    // =========================================
    // VIEW READY ORDER
    // =========================================

    private void showReadyOrder(int orderId) {

        showingCompleted = false;

        updateTabStyle();

        searchField.clear();

        statusFilterCombo.setValue("All");

        loadOrders();

        for (OrderRow order : orderList) {

            if (Integer.parseInt(order.getOrderId()) == orderId) {

                ordersTable.getSelectionModel().select(order);

                ordersTable.scrollTo(order);

                loadOrderDetails(order);

                break;
            }
        }
    }

    // =========================================
    // MARK ORDER AS COMPLETED
    // =========================================

    private void markOrderCompleted(int orderId) {

        ButtonType result = SweetCornerDialogs.confirm(
                "Complete Order #" + orderId + "?",
                "Are you sure this order has been completed?"
        );

        if (result != ButtonType.OK) {
            return;
        }

        String sql = """
                UPDATE orders
                SET status = 'Completed'
                WHERE order_id = ?
                AND cashier_id = (SELECT cashier_id FROM cashier WHERE employee_id = ?)
                AND status = 'Ready'
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, orderId);

            stmt.setInt(2, cashierId);

            int updatedRows = stmt.executeUpdate();

            if (updatedRows > 0) {

                refreshReadyNotifications();

                loadOrders();

                showInformation(
                        "Order #" + orderId +
                                " has been marked as Completed."
                );

            } else {

                refreshReadyNotifications();

                showInformation(
                        "This order is no longer Ready."
                );
            }

        } catch (Exception e) {

            e.printStackTrace();

            showError("Could not update order status.");
        }
    }

    // =========================================
    // CLEAR DETAILS
    // =========================================

    private void clearOrderDetails() {
        selectedInvoiceOrderId = null;
        printInvoiceButton.setDisable(true);

        detailOrderIdLabel.setText("Select an order");

        detailStatusLabel.setText("-");

        detailCustomerLabel.setText("Customer: -");

        detailPhoneLabel.setText("Phone: -");

        detailDateLabel.setText("Order Date: -");

        detailItemsLabel.setText(
                "Select an order to view its items."
        );

        subtotalLabel.setText("0.00 NIS");

        discountLabel.setText("0.00 NIS");

        totalLabel.setText("0.00 NIS");
    }

    // =========================================
    // UPDATE TAB STYLE
    // =========================================

    private void updateTabStyle() {

        if (showingCompleted) {

            completedOrdersButton.setStyle(
                    "-fx-background-color: #C45A87;" +
                            "-fx-background-radius: 8;" +
                            "-fx-text-fill: white;" +
                            "-fx-font-size: 14px;" +
                            "-fx-font-weight: bold;"
            );

            activeOrdersButton.setStyle(
                    "-fx-background-color: #FCE7EC;" +
                            "-fx-background-radius: 8;" +
                            "-fx-border-color: #F6C4D2;" +
                            "-fx-border-radius: 8;" +
                            "-fx-text-fill: #8D2346;" +
                            "-fx-font-size: 14px;" +
                            "-fx-font-weight: bold;"
            );

            statusFilterCombo.setDisable(true);

        } else {

            activeOrdersButton.setStyle(
                    "-fx-background-color: #C45A87;" +
                            "-fx-background-radius: 8;" +
                            "-fx-text-fill: white;" +
                            "-fx-font-size: 14px;" +
                            "-fx-font-weight: bold;"
            );

            completedOrdersButton.setStyle(
                    "-fx-background-color: #FCE7EC;" +
                            "-fx-background-radius: 8;" +
                            "-fx-border-color: #F6C4D2;" +
                            "-fx-border-radius: 8;" +
                            "-fx-text-fill: #8D2346;" +
                            "-fx-font-size: 14px;" +
                            "-fx-font-weight: bold;"
            );

            statusFilterCombo.setDisable(false);
        }
    }

    // =========================================
    // ALERTS
    // =========================================

    private void showInformation(String message) {
        SweetCornerDialogs.show(
                Alert.AlertType.INFORMATION,
                "All set",
                message
        );
    }

    private void showError(String message) {
        SweetCornerDialogs.show(
                Alert.AlertType.ERROR,
                "Something went wrong",
                message
        );
    }

    // =========================================
    // READY ORDER MODEL
    // =========================================

    private static class ReadyOrder {

        private final int orderId;

        private final String customerName;

        public ReadyOrder(int orderId, String customerName) {

            this.orderId = orderId;

            this.customerName = customerName;
        }
    }

    // =========================================
    // TABLE ROW MODEL
    // =========================================

    public static class OrderRow {

        private final StringProperty orderId;

        private final StringProperty customer;

        private final StringProperty orderTime;

        private final StringProperty status;

        private final StringProperty total;

        public OrderRow(
                String orderId,
                String customer,
                String orderTime,
                String status,
                String total) {

            this.orderId = new SimpleStringProperty(orderId);

            this.customer = new SimpleStringProperty(customer);

            this.orderTime = new SimpleStringProperty(orderTime);

            this.status = new SimpleStringProperty(status);

            this.total = new SimpleStringProperty(total);
        }

        public String getOrderId() {
            return orderId.get();
        }

        public String getCustomer() {
            return customer.get();
        }

        public String getOrderTime() {
            return orderTime.get();
        }

        public String getStatus() {
            return status.get();
        }

        public String getTotal() {
            return total.get();
        }
    }
}
