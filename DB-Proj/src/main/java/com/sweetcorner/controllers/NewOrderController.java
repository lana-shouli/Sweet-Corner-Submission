package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.ProductImageStore;

import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public class NewOrderController {

    @FXML private AnchorPane newOrderRoot;
    @FXML private TextField customerSearchField;
    @FXML private TextField productSearchField;
    @FXML private ComboBox<PreparationEmployee> preparationEmployeeCombo;
    @FXML private GridPane productGrid;

    @FXML private DatePicker orderDatePicker;
    @FXML private DatePicker requiredDatePicker;

    @FXML private RadioButton cashPaymentButton;
    @FXML private RadioButton cardPaymentButton;

    @FXML private TableView<CartLine> orderItemsTable;

    @FXML private TableColumn<CartLine, String> productColumn;
    @FXML private TableColumn<CartLine, String> sizeColumn;
    @FXML private TableColumn<CartLine, String> messageColumn;
    @FXML private TableColumn<CartLine, String> decorationColumn;
    @FXML private TableColumn<CartLine, String> quantityColumn;
    @FXML private TableColumn<CartLine, String> prepTypeColumn;
    @FXML private TableColumn<CartLine, String> extraDecorationColumn;
    @FXML private TableColumn<CartLine, String> unitPriceColumn;
    @FXML private TableColumn<CartLine, String> lineTotalColumn;
    @FXML private TableColumn<CartLine, Void> actionColumn;

    @FXML private Label selectedCustomerPhoneLabel;
    @FXML private Label previousOrdersLabel;
    @FXML private Label discountEligibilityLabel;
    @FXML private Label subtotalLabel;
    @FXML private Label discountLabel;
    @FXML private Label totalLabel;

    @FXML private Button newCustomerButton;
    @FXML private Button clearOrderButton;
    @FXML private Button saveOrderButton;
    @FXML private Button dashboardNavigationButton;
    @FXML private Button sidebarNewOrderButton;
    @FXML private Button ordersNavigationButton;
    @FXML private Button customersNavigationButton;
    @FXML private Button profileNavigationButton;
    @FXML private Button logoutNavigationButton;

    private final ObservableList<CartLine> cart =
            FXCollections.observableArrayList();

    private final List<Customer> customers = new ArrayList<>();

    private final List<ProductVariant> productVariants =
            new ArrayList<>();

    private final ObservableList<PreparationEmployee> preparationEmployees =
            FXCollections.observableArrayList();

    private final ContextMenu customerSuggestions = new ContextMenu();

    private Customer selectedCustomer;

    private int cashierId = -1;

    private Stage orderStage;
    private Scene orderScene;

    private Runnable onFinished;
    private Runnable onDashboard;

    private ToggleGroup paymentGroup;

    private int completedOrdersCount = 0;

    private boolean loyaltyDiscountUsed = false;

    private boolean discountHistoryLoaded = false;

    // =========================================
    // RECEIVE CASHIER ID
    // =========================================

    public void setCashierId(int cashierId) {
        this.cashierId = cashierId;
    }

    public void setOnFinished(Runnable onFinished) {
        this.onFinished = onFinished;
    }

    public void setOnDashboard(Runnable onDashboard) { this.onDashboard = onDashboard; }

    private void openDashboard() {
        if (onDashboard != null) onDashboard.run();
        else returnToOrders();
    }

    // =========================================
    // INITIALIZE
    // =========================================

    @FXML
    private void initialize() {

        customerSearchField.setPromptText("Search by customer name");
        customerSearchField.clear();

        productSearchField.setPromptText("Search products");
        productSearchField.clear();

        setOrderDateToToday();
        orderDatePicker.setEditable(false);
        orderDatePicker.setMouseTransparent(true);
        orderDatePicker.setFocusTraversable(false);
        orderDatePicker.addEventFilter(
                javafx.scene.input.KeyEvent.ANY,
                javafx.scene.input.KeyEvent::consume
        );
        requiredDatePicker.setValue(LocalDate.now());
        requiredDatePicker.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                LocalDate orderDate = orderDatePicker.getValue();
                setDisable(empty || date == null
                        || (orderDate != null && date.isBefore(orderDate)));
            }
        });

        paymentGroup = new ToggleGroup();

        cashPaymentButton.setToggleGroup(paymentGroup);
        cardPaymentButton.setToggleGroup(paymentGroup);

        cashPaymentButton.setSelected(true);

        preparationEmployeeCombo.setItems(preparationEmployees);

        configureCartTable();

        customerSearchField.textProperty().addListener(
                (obs, oldText, newText) ->
                        showCustomerSuggestions(newText)
        );

        productSearchField.textProperty().addListener(
                (obs, oldText, newText) ->
                        renderProducts()
        );

        newCustomerButton.setOnAction(event -> createCustomer());

        clearOrderButton.setOnAction(event -> clearCart());

        saveOrderButton.setOnAction(event -> saveOrder());

        dashboardNavigationButton.setOnAction(event -> openDashboard());
        sidebarNewOrderButton.setOnAction(event -> showOrderPage());
        ordersNavigationButton.setOnAction(event -> returnToOrders());
        customersNavigationButton.setOnAction(event -> openCustomerPage());
        profileNavigationButton.setOnAction(event -> openCashierProfile());
        logoutNavigationButton.setOnAction(event -> logoutToLogin());

        configureSidebarAnimations();

        try {
            loadReferenceData();
            renderProducts();

        } catch (SQLException exception) {

            showError(
                    "Database Error",
                    "Could not load customers, products, or preparation employees.",
                    exception
            );
        }

        updateTotals();
        clearCustomerDisplay();
    }

    private void focusCustomerSearch() {
        customerSearchField.requestFocus();
    }

    private void openCashierProfile() {
        if (cashierId <= 0) {
            showWarning("Cashier profile is unavailable. Please sign in again.");
            return;
        }

        try {
            if (orderStage == null) {
                orderStage = (Stage) newOrderRoot.getScene().getWindow();
            }
            if (orderScene == null) {
                orderScene = newOrderRoot.getScene();
            }
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/profilepage.fxml"));
            Parent page = loader.load();
            ProfileController controller = loader.getController();
            controller.setCashierNavigation(
                    cashierId,
                    this::openDashboard,
                    this::showOrderPage,
                    this::returnToOrders,
                    this::openCustomerPage,
                    this::logoutToLogin
            );
            orderStage.setScene(new Scene(page));
            orderStage.setTitle("Sweet Corner - My Profile");
        } catch (Exception exception) {
            showError("Application Error", "Could not open the profile page.", exception);
        }
    }

    private void focusCustomerFromProfile() {
        showOrderPage();
        focusCustomerSearch();
    }

    private void openCustomerPage() {
        try {
            if (orderStage == null) orderStage = (Stage) newOrderRoot.getScene().getWindow();
            if (orderScene == null) orderScene = newOrderRoot.getScene();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/cashier-customer.fxml"));
            Parent page = loader.load();
            CashierCustomerController controller = loader.getController();
            controller.setNavigationCallbacks(this::openDashboard, this::showOrderPage,
                    this::returnToOrders, this::openCustomerPage, this::openCashierProfile, this::logoutToLogin);
            orderStage.setScene(new Scene(page));
            orderStage.setTitle("Sweet Corner - Customers");
        } catch (Exception exception) {
            showError("Application Error", "Could not open the customers page.", exception);
        }
    }

    private void logoutToLogin() {
        try {
            Stage stage = orderStage != null ? orderStage : (Stage) newOrderRoot.getScene().getWindow();
            Parent loginPage = FXMLLoader.load(getClass().getResource("/fxml/loginpagefinal.fxml"));
            stage.setScene(new Scene(loginPage));
            stage.setTitle("Sweet Corner");
            stage.show();
        } catch (Exception exception) {
            showError("Application Error", "Could not return to the login page.", exception);
        }
    }
    private void setOrderDateToToday() {
        orderDatePicker.setValue(LocalDate.now());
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
    // CART TABLE
    // =========================================

    private void configureCartTable() {

        productColumn.setCellValueFactory(
                data -> new SimpleStringProperty(
                        data.getValue().getProduct()
                )
        );

        productColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);

                if (empty || item == null) {
                    setText(null);
                    setTooltip(null);
                    return;
                }

                setText(item);
                CartLine line = getTableRow() == null
                        ? null
                        : getTableRow().getItem();
                setTooltip(line == null
                        ? null
                        : new Tooltip(line.getDetailsTooltip()));
            }
        });

        sizeColumn.setCellValueFactory(
                data -> new SimpleStringProperty(
                        data.getValue().getSize()
                )
        );

        messageColumn.setCellValueFactory(
                data -> new SimpleStringProperty(
                        data.getValue().getMessage()
                )
        );

        decorationColumn.setCellValueFactory(
                data -> new SimpleStringProperty(
                        data.getValue().getDecoration()
                )
        );

        quantityColumn.setCellValueFactory(
                data -> new SimpleStringProperty(
                        data.getValue().getQuantity()
                )
        );

        prepTypeColumn.setCellValueFactory(
                data -> new SimpleStringProperty(
                        data.getValue().getPreparationType()
                )
        );

        messageColumn.setVisible(true);
        decorationColumn.setVisible(true);
        extraDecorationColumn.setVisible(false);

        unitPriceColumn.setCellValueFactory(
                data -> new SimpleStringProperty(
                        data.getValue().getUnitPrice()
                )
        );

        lineTotalColumn.setCellValueFactory(
                data -> new SimpleStringProperty(
                        data.getValue().getLineTotal()
                )
        );

        orderItemsTable.setItems(cart);

        orderItemsTable.setPlaceholder(
                new Label("Add products to this order.")
        );

        actionColumn.setCellFactory(column -> new TableCell<>() {

            private final Button editButton = new Button("Edit");
            private final Button removeButton = new Button("×");
            private final HBox actions = new HBox(5, editButton, removeButton);

            {
                actions.setAlignment(Pos.CENTER);

                editButton.setTooltip(new Tooltip("Edit this item"));
                editButton.setAccessibleText("Edit this item");
                editButton.setPrefSize(36, 24);
                editButton.setStyle(
                        "-fx-background-color: #C45A87;" +
                                "-fx-text-fill: white;" +
                                "-fx-font-size: 10px;" +
                                "-fx-font-weight: bold;" +
                                "-fx-background-radius: 7;"
                );
                editButton.setOnAction(event -> {
                    CartLine line = getTableRow() == null
                            ? null
                            : getTableRow().getItem();
                    if (line != null) {
                        openProductDetails(line);
                    }
                });

                removeButton.setTooltip(new Tooltip("Remove this item"));
                removeButton.setPrefSize(28, 24);
                removeButton.setStyle(
                        "-fx-background-color: #FCE7EC;" +
                                "-fx-text-fill: #A23D65;" +
                                "-fx-font-size: 15px;" +
                                "-fx-font-weight: bold;" +
                                "-fx-background-radius: 7;"
                );
                removeButton.setOnAction(event -> {
                    CartLine line = getTableRow() == null
                            ? null
                            : getTableRow().getItem();
                    if (line != null) {
                        cart.remove(line);
                        updateTotals();
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : actions);
            }
        });
    }

    // =========================================
    // LOAD CUSTOMERS, PRODUCTS, EMPLOYEES
    // =========================================

    private void loadReferenceData() throws SQLException {

        customers.clear();
        productVariants.clear();
        preparationEmployees.clear();

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            String customerSql = """
                    SELECT customer_id, first_name, last_name, phone
                    FROM customer
                    ORDER BY first_name, last_name
                    """;

            try (PreparedStatement statement =
                         connection.prepareStatement(customerSql);
                 ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    customers.add(
                            new Customer(
                                    result.getInt("customer_id"),
                                    result.getString("first_name"),
                                    result.getString("last_name"),
                                    result.getString("phone")
                            )
                    );
                }
            }

            String productSql = """
                    SELECT p.product_id, p.name, p.size, p.price,
                           p.stock_quantity
                    FROM product p
                    ORDER BY name,
                    CASE size
                        WHEN 'Small' THEN 1
                        WHEN 'Medium' THEN 2
                        ELSE 3
                    END
                    """;

            try (PreparedStatement statement =
                         connection.prepareStatement(productSql);
                 ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    productVariants.add(
                            new ProductVariant(
                                    result.getInt("product_id"),
                                    result.getString("name"),
                                    result.getString("size"),
                                    result.getBigDecimal("price"),
                                    result.getInt("stock_quantity"),
                                    ProductImageStore.load(result.getInt("product_id"))
                            )
                    );
                }
            }

            String employeeSql = """
                    SELECT p.employee_id, e.first_name, e.last_name
                    FROM preparation_employee p
                    JOIN employee e
                    ON e.employee_id = p.employee_id
                    WHERE e.status = 'Active'
                    ORDER BY e.first_name, e.last_name
                    """;

            try (PreparedStatement statement =
                         connection.prepareStatement(employeeSql);
                 ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    preparationEmployees.add(
                            new PreparationEmployee(
                                    result.getInt("employee_id"),
                                    result.getString("first_name"),
                                    result.getString("last_name")
                            )
                    );
                }
            }
        }

        if (!preparationEmployees.isEmpty()) {
            preparationEmployeeCombo.setValue(
                    preparationEmployees.get(0)
            );
        }
    }

    // =========================================
    // CUSTOMER SEARCH
    // =========================================

    private void showCustomerSuggestions(String rawQuery) {

        selectedCustomer = null;
        completedOrdersCount = 0;
        loyaltyDiscountUsed = false;
        discountHistoryLoaded = false;

        customerSuggestions.hide();

        if (rawQuery == null || rawQuery.isBlank()) {

            clearCustomerDisplay();
            updateTotals();
            return;
        }

        String query = rawQuery.trim().toLowerCase(Locale.ROOT);

        List<MenuItem> matches = customers.stream()

                .filter(customer ->
                        customer.displayName()
                                .toLowerCase(Locale.ROOT)
                                .contains(query)

                                || (customer.phone() != null
                                && customer.phone().contains(query))
                )

                .limit(8)

                .map(customer -> {

                    MenuItem item = new MenuItem(
                            customer.displayName()
                                    + (customer.phone() == null
                                    || customer.phone().isBlank()
                                    ? ""
                                    : "  ·  " + customer.phone())
                    );

                    item.setOnAction(event ->
                            selectCustomer(customer)
                    );

                    return item;
                })

                .collect(Collectors.toList());

        if (!matches.isEmpty()
                && customerSearchField.getScene() != null) {

            customerSuggestions.getItems().setAll(matches);

            customerSuggestions.show(
                    customerSearchField,
                    Side.BOTTOM,
                    0,
                    0
            );
        }
    }

    // =========================================
    // SELECT CUSTOMER
    // =========================================

    private void selectCustomer(Customer customer) {

        customerSuggestions.hide();

        customerSearchField.setText(customer.displayName());

        selectedCustomer = customer;

        selectedCustomerPhoneLabel.setText(
                "Phone: " +
                        (customer.phone() == null ? "-" : customer.phone())
        );

        loadCustomerCompletedOrders();

        updateTotals();
    }

    // =========================================
    // COMPLETED ORDERS COUNT
    // =========================================

    private void loadCustomerCompletedOrders() {

        if (selectedCustomer != null && selectedCustomer.id() == 0) {
            completedOrdersCount = 0;
            loyaltyDiscountUsed = false;
            discountHistoryLoaded = true;
            if (previousOrdersLabel != null) previousOrdersLabel.setText("0");
            return;
        }

        if (selectedCustomer == null) {
            completedOrdersCount = 0;
            loyaltyDiscountUsed = false;
            discountHistoryLoaded = false;
            return;
        }

        try (Connection connection =
                     DatabaseConnection.getConnection()) {
            refreshCustomerDiscountState(connection);

        } catch (SQLException exception) {

            completedOrdersCount = 0;
            loyaltyDiscountUsed = false;
            discountHistoryLoaded = false;
            previousOrdersLabel.setText("-");
            exception.printStackTrace();
        }
    }

    private void refreshCustomerDiscountState(Connection connection)
            throws SQLException {

        if (selectedCustomer != null && selectedCustomer.id() == 0) {
            completedOrdersCount = 0;
            loyaltyDiscountUsed = false;
            discountHistoryLoaded = true;
            if (previousOrdersLabel != null) previousOrdersLabel.setText("0");
            return;
        }

        if (selectedCustomer == null) {
            completedOrdersCount = 0;
            loyaltyDiscountUsed = false;
            discountHistoryLoaded = false;
            return;
        }

        String sql = """
                SELECT COUNT(*) FILTER (WHERE status = 'Completed')
                           AS completed_orders,
                       COALESCE(
                           BOOL_OR(
                               subtotal > 0
                               AND discount > 0
                               AND discount = ROUND(subtotal * 0.20, 2)
                           ),
                           FALSE
                       ) AS loyalty_discount_used
                FROM orders
                WHERE customer_id = ?
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, selectedCustomer.id());

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    completedOrdersCount = result.getInt("completed_orders");
                    loyaltyDiscountUsed = result.getBoolean(
                            "loyalty_discount_used"
                    );
                    discountHistoryLoaded = true;

                    if (previousOrdersLabel != null) {
                        previousOrdersLabel.setText(
                                String.valueOf(completedOrdersCount)
                        );
                    }
                }
            }
        }
    }

    private void clearCustomerDisplay() {

        completedOrdersCount = 0;
        loyaltyDiscountUsed = false;
        discountHistoryLoaded = false;

        if (selectedCustomerPhoneLabel != null) {
            selectedCustomerPhoneLabel.setText("Phone: -");
        }

        if (previousOrdersLabel != null) {
            previousOrdersLabel.setText("0");
        }

        if (discountEligibilityLabel != null) {
            discountEligibilityLabel.setText("Not Eligible");
        }
    }

    // =========================================
    // CREATE CUSTOMER
    // =========================================

    private void createCustomer() {

        Dialog<ButtonType> dialog = new Dialog<>();

        ButtonType save = new ButtonType(
                "Save",
                ButtonBar.ButtonData.OK_DONE
        );

        dialog.getDialogPane().getButtonTypes().addAll(
                save,
                ButtonType.CANCEL
        );

        TextField firstName = new TextField();
        firstName.setPromptText("First name");

        TextField lastName = new TextField();
        lastName.setPromptText("Last name");

        TextField phone = new TextField();
        phone.setPromptText("Enter 10 digits");

        String inputStyle =
                "-fx-background-color: white;" +
                        "-fx-background-radius: 8;" +
                        "-fx-border-color: #F3DDE1;" +
                        "-fx-border-radius: 8;" +
                        "-fx-padding: 8;" +
                        "-fx-font-size: 13px;";
        firstName.setStyle(inputStyle);
        lastName.setStyle(inputStyle);
        phone.setStyle(inputStyle);

        GridPane form = new GridPane();

        form.setHgap(10);
        form.setVgap(10);
        form.setStyle("-fx-background-color: #FFFCFC; -fx-padding: 8;");

        Label firstNameLabel = new Label("First name");
        Label lastNameLabel = new Label("Last name");
        Label phoneLabel = new Label("Phone (10 digits)");
        for (Label label : List.of(firstNameLabel, lastNameLabel, phoneLabel)) {
            label.setStyle("-fx-text-fill: #7A1835; -fx-font-weight: bold;");
        }

        form.addRow(0, firstNameLabel, firstName);
        form.addRow(1, lastNameLabel, lastName);
        form.addRow(2, phoneLabel, phone);

        dialog.getDialogPane().setContent(form);
        SweetCornerDialogs.styleForm(dialog, "Add a new customer");

        dialog.setResultConverter(button ->
                button == save ? save : null
        );

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(save);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            String phoneValue = phone.getText().trim();
            if (!phoneValue.matches("[0-9]{10}")) {
                event.consume();
                showWarning(
                        "Phone number is required and must contain exactly 10 digits (numbers only)."
                );
            }
        });

        dialog.showAndWait().ifPresent(result -> {

            String first = firstName.getText().trim();
            String last = lastName.getText().trim();
            String phoneValue = phone.getText().trim();

            if (first.isEmpty() || last.isEmpty()) {

                showWarning(
                        "Enter both a first and last name."
                );

                return;
            }

            if (!phoneValue.matches("[0-9]{10}")) {
                showWarning(
                        "Phone number is required and must contain exactly 10 digits (numbers only)."
                );
                return;
            }

            // Keep the new customer in this order's draft until the order is saved.
            Customer customer = new Customer(0, first, last, phoneValue);
            selectCustomer(customer);
            showInformation(first + " " + last
                    + " is selected. The customer will be saved with the order.");
        });
    }

    private Customer insertDraftCustomer(Connection connection, Customer draft)
            throws SQLException {
        try (PreparedStatement lock = connection.prepareStatement(
                "LOCK TABLE customer IN EXCLUSIVE MODE")) {
            lock.execute();
        }
        int id;
        try (PreparedStatement nextId = connection.prepareStatement(
                "SELECT COALESCE(MAX(customer_id), 0) + 1 FROM customer");
             ResultSet result = nextId.executeQuery()) {
            result.next();
            id = result.getInt(1);
        }
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO customer (customer_id, first_name, last_name, phone) VALUES (?, ?, ?, ?)")) {
            insert.setInt(1, id);
            insert.setString(2, draft.firstName());
            insert.setString(3, draft.lastName());
            insert.setString(4, draft.phone());
            insert.executeUpdate();
        } catch (SQLException exception) {
            if ("23505".equals(exception.getSQLState())) {
                throw new OrderValidationException(
                        "This phone number is already registered. Select the existing customer.");
            }
            throw exception;
        }
        return new Customer(id, draft.firstName(), draft.lastName(), draft.phone());
    }

    // =========================================
    // RENDER PRODUCTS
    // =========================================

    private void renderProducts() {

        if (productGrid == null) {
            return;
        }

        productGrid.getChildren().clear();

        productGrid.setHgap(12);
        productGrid.setVgap(12);

        productGrid.setMaxWidth(Double.MAX_VALUE);
        productGrid.setMinWidth(0);

        String query = productSearchField.getText() == null
                ? ""
                : productSearchField.getText()
                .trim()
                .toLowerCase(Locale.ROOT);

        Map<String, List<ProductVariant>> products =
                new LinkedHashMap<>();

        for (ProductVariant variant : productVariants) {

            products.computeIfAbsent(
                    variant.name(),
                    ignored -> new ArrayList<>()
            ).add(variant);
        }

        int index = 0;

        for (Map.Entry<String, List<ProductVariant>> entry :
                products.entrySet()) {

            if (!entry.getKey()
                    .toLowerCase(Locale.ROOT)
                    .contains(query)) {
                continue;
            }

            productGrid.add(
                    createProductCard(
                            entry.getKey(),
                            entry.getValue()
                    ),
                    index % 2,
                    index / 2
            );

            index++;
        }

        if (index == 0) {

            Label empty = new Label("No matching products.");

            empty.setStyle(
                    "-fx-text-fill: #7A1835; -fx-padding: 12;"
            );

            productGrid.add(empty, 0, 0);
        }
    }

    // =========================================
    // PRODUCT CARD
    // =========================================

    private VBox createProductCard(
            String name,
            List<ProductVariant> variants) {

        VBox card = new VBox(6);

        card.setAlignment(Pos.TOP_CENTER);
        card.setPrefWidth(250);
        card.setPrefHeight(220);
        card.setMinHeight(220);
        card.setMaxWidth(Double.MAX_VALUE);

        card.setStyle(
                "-fx-background-color: #FFFDFE;" +
                        "-fx-border-color: #F3DDE1;" +
                        "-fx-border-radius: 10;" +
                        "-fx-background-radius: 10;" +
                        "-fx-padding: 10 12 10 12;"
        );

        ImageView image = new ImageView(loadProductImage(name, variants));

        image.setFitWidth(212);
        image.setFitHeight(130);
        image.setPreserveRatio(true);
        image.setSmooth(true);
        image.setAccessibleText(name);

        StackPane imageFrame = new StackPane(image);
        imageFrame.setAlignment(Pos.CENTER);
        imageFrame.setMinHeight(130);
        imageFrame.setPrefHeight(130);
        imageFrame.setMaxWidth(Double.MAX_VALUE);

        Label title = new Label(name);
        title.setMaxWidth(212);
        title.setWrapText(true);
        title.setAlignment(Pos.CENTER);
        title.setMinHeight(20);
        title.setPrefHeight(20);
        title.setStyle(
                "-fx-text-fill: #8D2346;" +
                        "-fx-font-size: 10px;" +
                        "-fx-font-weight: bold;"
        );

        Button view = new Button("View Details");

        view.setAccessibleText("View details for " + name);
        view.setPrefWidth(188);
        view.setMinWidth(188);
        view.setMaxWidth(188);

        view.setStyle(
                "-fx-background-color: #C45A87;" +
                        "-fx-text-fill: white;" +
                        "-fx-background-radius: 6;" +
                        "-fx-font-weight: bold;"
        );

        view.setOnAction(event ->
                openProductDetails(name, variants)
        );

        card.getChildren().addAll(
                imageFrame,
                title,
                view
        );

        return card;
    }

    // =========================================
    // PRODUCT IMAGE
    // =========================================

    private Image loadProductImage(String productName,
                                   List<ProductVariant> variants) {

        byte[] customImage = variants.stream()
                .map(ProductVariant::imageData)
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse(null);
        if (customImage != null) {
            return new Image(new java.io.ByteArrayInputStream(customImage));
        }

        String name = productName.toLowerCase(Locale.ROOT);

        String file =
                name.contains("brown") ? "brownies.png"
                        : name.contains("chocolate") ? "chocolate.png"
                        : name.contains("vanilla") ? "vanilla.png"
                        : name.contains("red velvet") ? "red-velvet.png"
                        : name.contains("cheese") ? "cheesecake.png"
                        : "mainicon.png";

        var resource = getClass().getResource(
                "/images/neworderpic/" + file
        );

        if (resource == null) {
            resource = getClass().getResource(
                    "/images/" + file
            );
        }

        if (resource == null) {
            return null;
        }

        return new Image(resource.toExternalForm());
    }

    // =========================================
    // OPEN PRODUCT DETAILS
    // =========================================

    private void openProductDetails(
            String productName,
            List<ProductVariant> variants) {
        openProductDetails(productName, variants, null);
    }

    private void openProductDetails(CartLine lineToEdit) {
        List<ProductVariant> variants = productVariants.stream()
                .filter(variant -> variant.name().equals(lineToEdit.getProduct()))
                .toList();
        openProductDetails(lineToEdit.getProduct(), variants, lineToEdit);
    }

    private void openProductDetails(
            String productName,
            List<ProductVariant> variants,
            CartLine lineToEdit) {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/fxml/neworderdetails.fxml"
                    )
            );

            Parent page = loader.load();

            NewOrderDetailsController controller =
                    loader.getController();

            controller.setProduct(
                    productName,
                    variants,
                    editedLine -> {
                        if (lineToEdit == null) {
                            addToCart(editedLine);
                        } else {
                            replaceCartLine(lineToEdit, editedLine);
                        }
                    },
                    this::showOrderPage,
                    this::returnToOrders,
                    lineToEdit,
                    this::openCashierProfile,
                    this::openCustomerPage,
                    this::logoutToLogin,
                    this::openDashboard
            );

            orderStage = (Stage) newOrderRoot
                    .getScene()
                    .getWindow();

            orderScene = newOrderRoot.getScene();

            orderStage.setScene(new Scene(page));

            orderStage.setTitle(
                    "Sweet Corner - Product Details"
            );

        } catch (Exception exception) {

            showError(
                    "Application Error",
                    "Could not open product details.",
                    exception
            );
        }
    }
    // =========================================
    // ADD TO CART
    // =========================================

    private void addToCart(CartLine newLine) {
        CartLine matchingLine = cart.stream()
                .filter(existingLine -> sameOrderLine(existingLine, newLine))
                .findFirst()
                .orElse(null);

        if (matchingLine == null) {
            cart.add(newLine);
        } else {
            matchingLine.quantity += newLine.quantity;
        }

        orderItemsTable.refresh();

        updateTotals();

        showOrderPage();
    }

    private void replaceCartLine(CartLine currentLine, CartLine editedLine) {
        int index = cart.indexOf(currentLine);
        if (index < 0) {
            addToCart(editedLine);
            return;
        }

        CartLine matchingLine = null;
        for (int i = 0; i < cart.size(); i++) {
            if (i != index && sameOrderLine(cart.get(i), editedLine)) {
                matchingLine = cart.get(i);
                break;
            }
        }

        if (matchingLine == null) {
            cart.set(index, editedLine);
        } else {
            matchingLine.quantity += editedLine.quantity;
            cart.remove(index);
        }

        orderItemsTable.refresh();
        updateTotals();
        showOrderPage();
    }

    private boolean sameOrderLine(CartLine first, CartLine second) {
        return first.variant.productId() == second.variant.productId()
                && first.variant.size().equals(second.variant.size())
                && first.variant.price().compareTo(second.variant.price()) == 0
                && first.preparationType.equals(second.preparationType)
                && first.message.equals(second.message)
                && first.decoration.equals(second.decoration);
    }

    // =========================================
    // RETURN FROM PRODUCT DETAILS
    // =========================================

    private void showOrderPage() {

        if (orderStage != null && orderScene != null) {

            orderStage.setScene(orderScene);

            orderStage.setTitle(
                    "Sweet Corner - New Order"
            );
        }
    }

    // =========================================
    // RETURN TO ORDERS PAGE
    // =========================================

    private void returnToOrders() {

        if (onFinished != null) {
            onFinished.run();
        }
    }

    // =========================================
    // DISCOUNT CALCULATION
    // =========================================

    private BigDecimal calculateDiscount(BigDecimal subtotal) {

        BigDecimal discountRate = BigDecimal.ZERO;

        boolean qualifiesForAmountDiscount =
                subtotal.compareTo(new BigDecimal("500")) > 0;

        boolean qualifiesForLoyaltyDiscount =
                completedOrdersCount >= 5
                        && discountHistoryLoaded
                        && !loyaltyDiscountUsed;

        if (qualifiesForAmountDiscount) {
            discountRate = new BigDecimal("0.10");
        }

        if (qualifiesForLoyaltyDiscount) {
            discountRate = discountRate.max(
                    new BigDecimal("0.20")
            );
        }

        if (discountEligibilityLabel != null) {

            if (qualifiesForLoyaltyDiscount) {

                discountEligibilityLabel.setText(
                        "10%: every order >500; 20%: one-time now"
                );

            } else if (qualifiesForAmountDiscount) {

                discountEligibilityLabel.setText(
                        "10% on this order; applies each time >500"
                );

            } else if (loyaltyDiscountUsed) {

                discountEligibilityLabel.setText(
                        "20% one-time used; 10% every order >500"
                );

            } else if (!discountHistoryLoaded && selectedCustomer != null) {

                discountEligibilityLabel.setText(
                        "Loyalty discount status unavailable"
                );

            } else if (selectedCustomer == null) {

                discountEligibilityLabel.setText("Not Eligible");

            } else {

                discountEligibilityLabel.setText(
                        "10%: every order >500; 20%: once after 5"
                );
            }
        }

        return subtotal.multiply(discountRate)
                .setScale(2, RoundingMode.HALF_UP);
    }

    // =========================================
    // UPDATE TOTALS
    // =========================================

    private void updateTotals() {

        BigDecimal subtotal = cart.stream()
                .map(CartLine::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal discount = calculateDiscount(subtotal);

        BigDecimal total = subtotal.subtract(discount);

        subtotalLabel.setText(money(subtotal) + " NIS");

        discountLabel.setText(money(discount) + " NIS");

        totalLabel.setText(money(total) + " NIS");
    }

    // =========================================
    // CLEAR CART
    // =========================================

    private void clearCart() {

        if (selectedCustomer != null && selectedCustomer.id() == 0) {
            selectedCustomer = null;
            customerSearchField.clear();
            clearCustomerDisplay();
        }
        cart.clear();

        setOrderDateToToday();

        updateTotals();
    }

    // =========================================
    // CHECK RAW MATERIALS
    // =========================================

    private Map<Integer, MaterialRequirement> calculateRequiredMaterials(
            Connection connection) throws SQLException {

        Map<Integer, MaterialRequirement> requirements =
                new LinkedHashMap<>();

        String sql = """
                SELECT
                    rd.material_id,
                    rm.name,
                    rm.unit,
                    rd.required_quantity,
                    pr.product_id

                FROM order_item oi

                JOIN product_recipe pr
                    ON pr.product_id = oi.product_id

                JOIN recipe_detail rd
                    ON rd.recipe_id = pr.recipe_id

                JOIN raw_material rm
                    ON rm.material_id = rd.material_id

                WHERE oi.order_id = ?
                AND oi.preparation_type = 'Made to Order'
                """;

        // This method is used with an already-created order ID.
        // The actual check is performed by the order ID overload below.

        return requirements;
    }

    private Map<Integer, MaterialRequirement> calculateRequiredMaterials(
            Connection connection,
            int orderId) throws SQLException {

        Map<Integer, MaterialRequirement> requirements =
                new LinkedHashMap<>();

        String sql = """
                SELECT
                    rd.material_id,
                    rm.name,
                    rm.unit,
                    SUM(rd.required_quantity * oi.ordered_quantity)
                        AS total_required

                FROM order_item oi

                JOIN product_recipe pr
                    ON pr.product_id = oi.product_id

                JOIN recipe_detail rd
                    ON rd.recipe_id = pr.recipe_id

                JOIN raw_material rm
                    ON rm.material_id = rd.material_id

                WHERE oi.order_id = ?
                AND oi.preparation_type = 'Made to Order'

                GROUP BY
                    rd.material_id,
                    rm.name,
                    rm.unit
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, orderId);

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    requirements.put(
                            result.getInt("material_id"),

                            new MaterialRequirement(
                                    result.getInt("material_id"),
                                    result.getString("name"),
                                    result.getString("unit"),
                                    result.getBigDecimal("total_required")
                            )
                    );
                }
            }
        }

        return requirements;
    }

    // =========================================
    // CHECK MATERIAL AVAILABILITY
    // =========================================

    private List<String> findInsufficientMaterials(
            Connection connection,
            int orderId) throws SQLException {

        List<String> insufficient = new ArrayList<>();

        Map<Integer, MaterialRequirement> requirements =
                calculateRequiredMaterials(connection, orderId);

        String sql = """
                SELECT quantity
                FROM raw_material
                WHERE material_id = ?
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            for (MaterialRequirement requirement :
                    requirements.values()) {

                statement.setInt(1, requirement.materialId());

                try (ResultSet result = statement.executeQuery()) {

                    if (!result.next()) {

                        insufficient.add(requirement.name());

                        continue;
                    }

                    BigDecimal available =
                            result.getBigDecimal("quantity");

                    if (available.compareTo(
                            requirement.requiredQuantity()
                    ) < 0) {

                        insufficient.add(
                                requirement.name()
                                        + " (needed: "
                                        + requirement.requiredQuantity()
                                        + " "
                                        + requirement.unit()
                                        + ", available: "
                                        + available
                                        + ")"
                        );
                    }
                }
            }
        }

        return insufficient;
    }

    private List<String> findProductsWithoutRecipe(
            Connection connection,
            int orderId) throws SQLException {

        List<String> productsWithoutRecipe = new ArrayList<>();

        String sql = """
                SELECT DISTINCT p.name, p.size
                FROM order_item oi
                JOIN product p
                    ON p.product_id = oi.product_id
                WHERE oi.order_id = ?
                AND oi.preparation_type = 'Made to Order'
                AND NOT EXISTS (
                    SELECT 1
                    FROM product_recipe pr
                    JOIN recipe_detail rd
                        ON rd.recipe_id = pr.recipe_id
                    WHERE pr.product_id = oi.product_id
                )
                ORDER BY p.name, p.size
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, orderId);

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    productsWithoutRecipe.add(
                            result.getString("name")
                                    + " (" + result.getString("size") + ")"
                    );
                }
            }
        }

        return productsWithoutRecipe;
    }

    // =========================================
    // SAVE ORDER
    // =========================================

    private void saveOrder() {

        if (cashierId <= 0) {

            showWarning(
                    "The logged-in cashier could not be identified. " +
                            "Reopen this page from the cashier account."
            );

            return;
        }

        if (selectedCustomer == null) {

            showWarning(
                    "Choose a customer from the search suggestions before saving."
            );

            return;
        }

        if (cart.isEmpty()) {

            showWarning(
                    "Add at least one product to the order."
            );

            return;
        }

        PreparationEmployee employee =
                preparationEmployeeCombo.getValue();

        if (employee == null) {

            showWarning(
                    "There is no active preparation employee to assign to this order."
            );

            return;
        }

        if (paymentGroup.getSelectedToggle() == null) {

            showWarning(
                    "Choose Cash or Card as the payment method."
            );

            return;
        }

        LocalDate orderDate = orderDatePicker.getValue();

        LocalDate requiredDate = requiredDatePicker.getValue();

        if (orderDate == null || requiredDate == null
                || requiredDate.isBefore(orderDate)) {

            showWarning(
                    "Required date must be the same as or later than the order date."
            );

            return;
        }

        String paymentMethod =
                paymentGroup.getSelectedToggle() == cashPaymentButton
                        ? "Cash"
                        : "Card";

        BigDecimal subtotal = cart.stream()
                .map(CartLine::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Recalculate discount before saving.
        BigDecimal discount = calculateDiscount(subtotal);

        BigDecimal total = subtotal.subtract(discount);

        boolean loyaltyDiscountApplied = false;

        boolean hasMadeToOrder = cart.stream()
                .anyMatch(line ->
                        "Made to Order".equals(line.preparationType)
                );

        boolean isReadyStockOrder = cart.stream()
                .allMatch(line ->
                        "Ready Stock".equals(line.preparationType)
                );

        String initialOrderStatus = isReadyStockOrder
                ? "Completed"
                : "Pending";

        List<String> insufficientMaterials = List.of();

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {

                // Lock orders table while generating the next ID.
                try (PreparedStatement lock =
                             connection.prepareStatement(
                                     "LOCK TABLE orders IN EXCLUSIVE MODE"
                             )) {

                    lock.execute();
                }

                // Refresh eligibility while holding the table lock so two
                // cashier windows cannot redeem the one-time offer together.
                refreshCustomerDiscountState(connection);
                discount = calculateDiscount(subtotal);
                total = subtotal.subtract(discount);

                BigDecimal expectedLoyaltyDiscount = subtotal
                        .multiply(new BigDecimal("0.20"))
                        .setScale(2, RoundingMode.HALF_UP);
                loyaltyDiscountApplied = subtotal.signum() > 0
                        && completedOrdersCount >= 5
                        && discountHistoryLoaded
                        && !loyaltyDiscountUsed
                        && discount.compareTo(expectedLoyaltyDiscount) == 0;

                int orderId;

                try (PreparedStatement nextId =
                             connection.prepareStatement(
                                     "SELECT COALESCE(MAX(order_id), 0) + 1 FROM orders"
                             );

                     ResultSet result = nextId.executeQuery()) {

                    result.next();

                    orderId = result.getInt(1);
                }

                // Save a new customer in the same transaction as the first order.
                Customer orderCustomer = selectedCustomer.id() == 0
                        ? insertDraftCustomer(connection, selectedCustomer)
                        : selectedCustomer;

                // Orders made entirely from ready stock are completed immediately.
                String orderSql = """
                        INSERT INTO orders
                        (
                            order_id,
                            order_date,
                            required_date,
                            payment_method,
                            status,
                            subtotal,
                            discount,
                            customer_id,
                            cashier_id,
                            preparation_employee_id
                        )

                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, (SELECT cashier_id FROM cashier WHERE employee_id = ?), (SELECT preparation_employee_id FROM preparation_employee WHERE employee_id = ?))
                        """;

                try (PreparedStatement insert =
                             connection.prepareStatement(orderSql)) {

                    insert.setInt(1, orderId);

                    insert.setDate(
                            2,
                            Date.valueOf(orderDate)
                    );

                    insert.setDate(
                            3,
                            Date.valueOf(requiredDate)
                    );

                    insert.setString(4, paymentMethod);

                    insert.setString(5, initialOrderStatus);

                    insert.setBigDecimal(6, subtotal);

                    insert.setBigDecimal(7, discount);

                    insert.setInt(8, orderCustomer.id());

                    insert.setInt(9, cashierId);

                    insert.setInt(10, employee.id());

                    insert.executeUpdate();
                }

                // Insert order items and deduct ready stock.
                String itemSql = """
                        INSERT INTO order_item
                        (
                            order_id,
                            product_id,
                            preparation_type,
                            ordered_quantity,
                            order_item_price,
                            message,
                            decoration
                        )

                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """;

                String stockSql = """
                        UPDATE product

                        SET stock_quantity = stock_quantity - ?

                        WHERE product_id = ?
                        AND stock_quantity >= ?
                        """;

                try (PreparedStatement insertItem =
                             connection.prepareStatement(itemSql);

                     PreparedStatement reduceStock =
                             connection.prepareStatement(stockSql)) {

                    for (CartLine line : cart) {

                        if ("Ready Stock".equals(
                                line.preparationType
                        )) {

                            reduceStock.setInt(1, line.quantity);

                            reduceStock.setInt(
                                    2,
                                    line.variant.productId()
                            );

                            reduceStock.setInt(3, line.quantity);

                            if (reduceStock.executeUpdate() != 1) {

                                throw new SQLException(
                                        "Not enough ready stock for "
                                                + line.variant.name()
                                                + " ("
                                                + line.variant.size()
                                                + ")."
                                );
                            }
                        }

                        insertItem.setInt(1, orderId);

                        insertItem.setInt(
                                2,
                                line.variant.productId()
                        );

                        insertItem.setString(
                                3,
                                line.preparationType
                        );

                        insertItem.setInt(4, line.quantity);

                        insertItem.setBigDecimal(
                                5,
                                line.variant.price()
                        );

                        insertItem.setString(
                                6,
                                line.message.isBlank()
                                        ? null
                                        : line.message
                        );

                        insertItem.setString(
                                7,
                                line.decoration.isBlank()
                                        ? null
                                        : line.decoration
                        );

                        insertItem.executeUpdate();
                    }
                }

                // Check raw materials for Made to Order items.
                // Raw materials are NOT deducted here.
                if (hasMadeToOrder) {

                    List<String> productsWithoutRecipe =
                            findProductsWithoutRecipe(connection, orderId);

                    if (!productsWithoutRecipe.isEmpty()) {
                        throw new OrderValidationException(
                                "Cannot accept Made to Order items without a recipe:\n"
                                        + String.join("\n", productsWithoutRecipe)
                        );
                    }

                    insufficientMaterials = findInsufficientMaterials(
                            connection,
                            orderId
                    );

                    if (!insufficientMaterials.isEmpty()) {
                        LocalDate minimumRequiredDate = orderDate.plusDays(3);
                        if (requiredDate.isBefore(minimumRequiredDate)) {
                            throw new OrderValidationException(
                                    "Some raw materials are insufficient:\n"
                                            + String.join("\n", insufficientMaterials)
                                            + "\n\nFor Made to Order, the required date must be at least "
                                            + "3 days after the order date.\nEarliest allowed date: "
                                            + minimumRequiredDate
                            );
                        }
                    }
                }

                connection.commit();

                if (selectedCustomer.id() == 0) {
                    selectedCustomer = orderCustomer;
                    customers.add(orderCustomer);
                }

                if ("Completed".equals(initialOrderStatus)) {
                    completedOrdersCount++;
                    if (previousOrdersLabel != null) {
                        previousOrdersLabel.setText(
                                String.valueOf(completedOrdersCount)
                        );
                    }
                }

                if (loyaltyDiscountApplied) {
                    loyaltyDiscountUsed = true;
                    discountHistoryLoaded = true;
                }

                String savedMessage =
                        "Order #" + orderId + " was saved successfully as "
                                + initialOrderStatus + ".";

                if (!insufficientMaterials.isEmpty()) {
                    savedMessage += "\n\nThe order was accepted because the "
                            + "required date is at least 3 days after the order date."
                            + "\nIngredients currently short:\n"
                            + String.join("\n", insufficientMaterials);
                }

                showInformation(
                        savedMessage
                );

                cart.clear();

                setOrderDateToToday();

                updateTotals();

                if (onFinished != null) {
                    onFinished.run();
                }

            } catch (OrderValidationException exception) {

                connection.rollback();

                showWarning(exception.getMessage());

                return;

            } catch (SQLException exception) {

                connection.rollback();

                throw exception;
            }

        } catch (SQLException exception) {

            showError(
                    "Could not save the order. No changes were kept.",
                    exception
            );
        }
    }

    // =========================================
    // ALERTS
    // =========================================

    private void showWarning(String message) {
        SweetCornerDialogs.show(
                Alert.AlertType.WARNING,
                "Please check this",
                message
        );
    }

    private void showInformation(String message) {
        SweetCornerDialogs.show(
                Alert.AlertType.INFORMATION,
                "All set",
                message
        );
    }

    private void showError(
            String title,
            String message,
            Exception exception) {

        exception.printStackTrace();

        SweetCornerDialogs.show(
                Alert.AlertType.ERROR,
                title,
                message + "\n" + exception.getMessage()
        );
    }

    private void showError(
            String message,
            Exception exception) {

        showError(
                "Database Error",
                message,
                exception
        );
    }

    // =========================================
    // MONEY FORMAT
    // =========================================

    private static String money(BigDecimal amount) {

        return amount
                .setScale(2, RoundingMode.HALF_UP)
                .toPlainString();
    }

    // =========================================
    // DATA MODELS
    // =========================================

    public record ProductVariant(
            int productId,
            String name,
            String size,
            BigDecimal price,
            int stockQuantity,
            byte[] imageData) {
    }

    private record Customer(
            int id,
            String firstName,
            String lastName,
            String phone) {

        private String displayName() {

            return (firstName + " " + lastName).trim();
        }
    }

    private record PreparationEmployee(
            int id,
            String firstName,
            String lastName) {

        @Override
        public String toString() {

            return (firstName + " " + lastName).trim();
        }
    }

    private record MaterialRequirement(
            int materialId,
            String name,
            String unit,
            BigDecimal requiredQuantity) {
    }

    private static class OrderValidationException extends SQLException {
        private static final long serialVersionUID = 1L;

        private OrderValidationException(String message) {
            super(message);
        }
    }

    // =========================================
    // CART LINE MODEL
    // =========================================

    public static final class CartLine {

        private final ProductVariant variant;

        private int quantity;

        private final String message;
        private final String decoration;
        private final String preparationType;

        public CartLine(
                ProductVariant variant,
                int quantity,
                String message,
                String decoration,
                String preparationType) {

            this.variant = variant;

            this.quantity = quantity;

            this.message = message == null ? "" : message;

            this.decoration =
                    decoration == null ? "" : decoration;

            this.preparationType = preparationType;
        }

        public ProductVariant getVariant() {
            return variant;
        }

        public int getQuantityValue() {
            return quantity;
        }

        private BigDecimal lineTotal() {

            return variant.price().multiply(
                    BigDecimal.valueOf(quantity)
            );
        }

        public String getProduct() {
            return variant.name();
        }

        public String getSize() {
            return variant.size();
        }

        public String getMessage() {
            return message;
        }

        public String getDecoration() {
            return decoration;
        }

        public String getQuantity() {
            return Integer.toString(quantity);
        }

        public String getPreparationType() {
            return preparationType;
        }

        public String getUnitPrice() {
            return money(variant.price());
        }

        public String getLineTotal() {
            return money(lineTotal());
        }

        private String getDetailsTooltip() {
            StringBuilder details = new StringBuilder()
                    .append("Size: ").append(variant.size())
                    .append("\nPreparation: ").append(preparationType)
                    .append("\nQuantity: ").append(quantity)
                    .append("\nUnit price: ").append(getUnitPrice())
                    .append("\nTotal: ").append(getLineTotal());

            if (!message.isBlank()) {
                details.append("\nMessage: ").append(message);
            }
            if (!decoration.isBlank()) {
                details.append("\nDecoration: ").append(decoration);
            }
            return details.toString();
        }
    }
}
