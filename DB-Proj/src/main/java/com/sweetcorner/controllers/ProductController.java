package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.models.Product;
import com.sweetcorner.NavigationManager;
import javafx.event.ActionEvent;
import javafx.scene.Node;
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
import javafx.beans.property.SimpleObjectProperty;

import java.math.BigDecimal;
import java.sql.*;
import java.io.IOException;

public class ProductController {

    @FXML
    private TableView<Product> productTable;

    @FXML
    private TableColumn<Product, Integer> idColumn;

    @FXML
    private TableColumn<Product, String> nameColumn;

    @FXML
    private TableColumn<Product, String> sizeColumn;

    @FXML
    private TableColumn<Product, BigDecimal> priceColumn;

    @FXML
    private TableColumn<Product, Integer> stockColumn;

    @FXML
    private TableColumn<Product, String> statusColumn;

    @FXML
    private TableColumn<Product, Void> actionsColumn;

    @FXML
    private TextField searchField;

    @FXML
    private ComboBox<String> stockFilter;

    @FXML
    private Button addProductButton;

    private final ObservableList<Product> products =
            FXCollections.observableArrayList();

    private FilteredList<Product> filteredProducts;


    // Initialize

    @FXML
    public void initialize() {

        idColumn.setCellValueFactory(data ->
                new SimpleIntegerProperty(
                        data.getValue().getProductId()
                ).asObject());

        nameColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getName()
                ));

        sizeColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getSize()
                ));

        priceColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getPrice()
                ));

        stockColumn.setCellValueFactory(data ->
                new SimpleIntegerProperty(
                        data.getValue().getStockQuantity()
                ).asObject());

        statusColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getStockStatus()
                ));

        setupStatusColumn();

        loadProducts();

        setupSearch();

        setupActionsColumn();

        addProductButton.setOnAction(
                event -> openProductForm(null)
        );

    }


    // Load products

    private void loadProducts() {

        products.clear();

        String sql = """
                SELECT product_id, name, size,
                       price, stock_quantity
                FROM product
                ORDER BY product_id
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                products.add(new Product(
                        rs.getInt("product_id"),
                        rs.getString("name"),
                        rs.getString("size"),
                        rs.getBigDecimal("price"),
                        rs.getInt("stock_quantity")
                ));
            }

        } catch (SQLException e) {

            showWarning(
                    "Failed to load products: " + e.getMessage()
            );
        }
    }


    // Stock status colors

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

                    case "In Stock":
                        badge.getStyleClass().add("stock-in");
                        break;

                    case "Low Stock":
                        badge.getStyleClass().add("stock-low");
                        break;

                    case "Out of Stock":
                        badge.getStyleClass().add("stock-out");
                        break;
                }

                setGraphic(badge);
                setAlignment(Pos.CENTER);
            }
        });
    }


    // Search and filtering

    private void setupSearch() {

        stockFilter.getItems().addAll(
                "All",
                "In Stock",
                "Low Stock",
                "Out of Stock"
        );

        stockFilter.setValue("All");

        filteredProducts =
                new FilteredList<>(products, product -> true);

        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> applyFilters()
        );

        stockFilter.valueProperty().addListener(
                (observable, oldValue, newValue) -> applyFilters()
        );

        SortedList<Product> sortedProducts =
                new SortedList<>(filteredProducts);

        sortedProducts.comparatorProperty()
                .bind(productTable.comparatorProperty());

        productTable.setItems(sortedProducts);
    }

    private void applyFilters() {

        String keyword =
                searchField.getText().trim().toLowerCase();

        String selectedStatus = stockFilter.getValue();

        filteredProducts.setPredicate(product -> {

            boolean matchesSearch =
                    product.getName().toLowerCase().contains(keyword)

                            || product.getSize().toLowerCase().contains(keyword)

                            || String.valueOf(product.getProductId())
                            .contains(keyword);

            boolean matchesStatus =
                    selectedStatus == null
                            || "All".equals(selectedStatus)
                            || selectedStatus.equals(product.getStockStatus());

            return matchesSearch && matchesStatus;
        });
    }


    // Action buttons

    private void setupActionsColumn() {

        actionsColumn.setCellFactory(column -> new TableCell<>() {

            private final Button editButton = new Button("Edit");

            private final Button deleteButton = new Button("Delete");

            private final HBox buttons =
                    new HBox(5, editButton, deleteButton);

            {
                editButton.getStyleClass().add("edit-button");
                deleteButton.getStyleClass().add("delete-button");

                editButton.setStyle("-fx-padding: 6 8;");
                deleteButton.setStyle("-fx-padding: 6 8;");

                buttons.setAlignment(Pos.CENTER);

                editButton.setOnAction(event -> {

                    Product product = getTableRow().getItem();

                    if (product != null) {
                        openProductForm(product);
                    }
                });

                deleteButton.setOnAction(event -> {

                    Product product = getTableRow().getItem();

                    if (product != null) {
                        confirmDeleteProduct(product);
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {

                super.updateItem(item, empty);

                setText(null);

                if (empty || getTableRow().getItem() == null) {

                    setGraphic(null);

                } else {

                    Product product = getTableRow().getItem();

                    deleteButton.setDisable(
                            product.getStockQuantity() != 0
                    );

                    setGraphic(buttons);
                }
            }
        });
    }












    // Confirm deletion

    private void confirmDeleteProduct(Product product) {

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);

        alert.setTitle("Sweet Corner");

        alert.setHeaderText("Delete Product");

        alert.setContentText(
                "Are you sure you want to delete "
                        + product.getName() + "?"
        );

        ButtonType deleteType =
                new ButtonType("Delete", ButtonData.OK_DONE);

        alert.getButtonTypes().setAll(
                deleteType, ButtonType.CANCEL
        );

        applyDialogStyle(alert.getDialogPane());

        Button deleteButton = (Button) alert.getDialogPane()
                .lookupButton(deleteType);

        deleteButton.getStyleClass().add("delete-button");

        alert.showAndWait().ifPresent(response -> {

            if (response == deleteType) {
                deleteProduct(product.getProductId());
            }
        });
    }


    // Delete product

    private void deleteProduct(int id) {

        try (Connection conn = DatabaseConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {

                // Check stock quantity

                String stockSql = """
                    SELECT stock_quantity
                    FROM product
                    WHERE product_id = ?
                    FOR UPDATE
                    """;

                try (PreparedStatement stmt =
                             conn.prepareStatement(stockSql)) {

                    stmt.setInt(1, id);

                    try (ResultSet rs = stmt.executeQuery()) {

                        if (!rs.next()) {

                            conn.rollback();
                            showWarning("Product not found.");
                            return;
                        }

                        if (rs.getInt("stock_quantity") != 0) {

                            conn.rollback();
                            showWarning(
                                    "Cannot delete a product with available stock."
                            );
                            return;
                        }
                    }
                }

                // Check existing orders

                String orderSql = """
                    SELECT 1
                    FROM order_item
                    WHERE product_id = ?
                    """;

                try (PreparedStatement stmt =
                             conn.prepareStatement(orderSql)) {

                    stmt.setInt(1, id);

                    try (ResultSet rs = stmt.executeQuery()) {

                        if (rs.next()) {

                            conn.rollback();
                            showWarning(
                                    "Cannot delete a product linked to existing orders."
                            );
                            return;
                        }
                    }
                }

                // Find associated recipe

                Integer recipeId = null;

                String recipeSql = """
                    SELECT recipe_id
                    FROM product_recipe
                    WHERE product_id = ?
                    """;

                try (PreparedStatement stmt =
                             conn.prepareStatement(recipeSql)) {

                    stmt.setInt(1, id);

                    try (ResultSet rs = stmt.executeQuery()) {

                        if (rs.next()) {

                            recipeId = rs.getInt("recipe_id");

                            if (rs.next()) {
                                throw new SQLException(
                                        "Product has multiple recipes."
                                );
                            }
                        }
                    }
                }

                if (recipeId != null) {

                    // Check that recipe is not shared

                    String checkRecipeSql = """
                        SELECT 1
                        FROM product_recipe
                        WHERE recipe_id = ?
                        AND product_id <> ?
                        """;

                    try (PreparedStatement stmt =
                                 conn.prepareStatement(checkRecipeSql)) {

                        stmt.setInt(1, recipeId);
                        stmt.setInt(2, id);

                        try (ResultSet rs = stmt.executeQuery()) {

                            if (rs.next()) {
                                throw new SQLException(
                                        "Recipe is linked to another product."
                                );
                            }
                        }
                    }

                    // Delete product-recipe relationship

                    try (PreparedStatement stmt =
                                 conn.prepareStatement(
                                         "DELETE FROM product_recipe WHERE product_id = ?"
                                 )) {

                        stmt.setInt(1, id);
                        stmt.executeUpdate();
                    }

                    // Delete recipe ingredients

                    try (PreparedStatement stmt =
                                 conn.prepareStatement(
                                         "DELETE FROM recipe_detail WHERE recipe_id = ?"
                                 )) {

                        stmt.setInt(1, recipeId);
                        stmt.executeUpdate();
                    }

                    // Delete recipe

                    try (PreparedStatement stmt =
                                 conn.prepareStatement(
                                         "DELETE FROM recipe WHERE recipe_id = ?"
                                 )) {

                        stmt.setInt(1, recipeId);
                        stmt.executeUpdate();
                    }
                }

                // Delete product

                try (PreparedStatement stmt =
                             conn.prepareStatement(
                                     "DELETE FROM product WHERE product_id = ? AND stock_quantity = 0"
                             )) {

                    stmt.setInt(1, id);

                    if (stmt.executeUpdate() != 1) {
                        throw new SQLException("Product could not be deleted.");
                    }
                }

                conn.commit();

            } catch (SQLException e) {

                conn.rollback();
                throw e;
            }

        } catch (SQLException e) {

            showWarning(
                    "Failed to delete product: " + e.getMessage()
            );

            return;
        }

        resetFilters();

        loadProducts();

        showSuccess("Product and its recipe deleted successfully!");
    }


    private void resetFilters() {

        searchField.clear();

        stockFilter.setValue("All");
    }


    // Dialog styling

    private void applyDialogStyle(DialogPane pane) {

        pane.getStylesheets().add(
                getClass().getResource("/fxml/suppliers.css")
                        .toExternalForm()
        );

        pane.getStyleClass().add("supplier-dialog");
    }


    private void showWarning(String message) {

        Alert alert = new Alert(Alert.AlertType.WARNING);

        alert.setTitle("Sweet Corner");

        alert.setHeaderText(null);

        alert.setContentText(message);

        applyDialogStyle(alert.getDialogPane());

        alert.showAndWait();
    }


    private void showSuccess(String message) {

        Alert alert = new Alert(Alert.AlertType.INFORMATION);

        alert.setTitle("Success");

        alert.setHeaderText(null);

        alert.setContentText(message);

        applyDialogStyle(alert.getDialogPane());

        alert.showAndWait();
    }


    // Navigation

    @FXML
    private void openDashboard() {
        NavigationManager.navigate(productTable,
                "dashboard.fxml", "Dashboard");
    }

    @FXML
    private void openOrders() {
        NavigationManager.navigate(productTable,
                "orders.fxml", "Orders");
    }

    @FXML
    private void openCustomers() {
        NavigationManager.navigate(productTable,
                "Customers.fxml", "Customers");
    }

    @FXML
    private void openProducts() {
        NavigationManager.navigate(productTable,
                "Products.fxml", "Products");
    }

    @FXML
    private void openEmployees() {
        NavigationManager.navigate(productTable,
                "Employees.fxml", "Employees");
    }

    @FXML
    private void openSuppliers() {
        NavigationManager.navigate(productTable,
                "Suppliers.fxml", "Suppliers");
    }

    @FXML
    private void openRawMaterials() {
        NavigationManager.navigate(productTable,
                "RawMaterials.fxml", "Raw Materials");
    }

    @FXML
    private void openPurchases() {
        NavigationManager.navigate(productTable,
                "Purchases.fxml", "Purchases");
    }

    @FXML
    private void openReports() {
        NavigationManager.navigate(productTable,
                "Reports.fxml", "Reports");
    }

    @FXML
    private void openProfile() {
        NavigationManager.navigate(productTable,
                "profilepage.fxml", "My Profile");
    }

    @FXML
    private void logout() {
        NavigationManager.logout(productTable);
    }
    private void openProductForm(Product product) {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/fxml/ProductForm.fxml"
                    )
            );

            Scene scene = new Scene(loader.load());

            ProductFormController controller =
                    loader.getController();

            if (product != null) {

                controller.setProduct(product);
            }

            Stage stage = (Stage) productTable
                    .getScene().getWindow();

            stage.setScene(scene);

            stage.setTitle(product == null
                    ? "Sweet Corner - Add Product"
                    : "Sweet Corner - Edit Product");

            stage.show();

        } catch (IOException e) {

            e.printStackTrace();

            showWarning("Failed to open product form.");
        }
    }
    @FXML
    private void navigateSidebar(javafx.event.ActionEvent event) {
        ManagerSidebarNavigation.navigate(event);
    }

}