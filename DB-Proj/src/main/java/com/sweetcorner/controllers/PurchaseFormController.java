package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.NavigationManager;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.stage.Stage;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.sql.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.io.IOException;

public class PurchaseFormController {

    @FXML
    private TextField purchaseIdField;

    @FXML
    private ComboBox<SupplierOption> supplierCombo;

    @FXML
    private DatePicker purchaseDatePicker;

    @FXML
    private ComboBox<String> paymentCombo;

    @FXML
    private TableView<PurchaseItem> itemsTable;

    @FXML
    private TableColumn<PurchaseItem, String> materialColumn;

    @FXML
    private TableColumn<PurchaseItem, String> unitColumn;

    @FXML
    private TableColumn<PurchaseItem, BigDecimal> quantityColumn;

    @FXML
    private TableColumn<PurchaseItem, BigDecimal> costColumn;

    @FXML
    private TableColumn<PurchaseItem, BigDecimal> totalColumn;

    @FXML
    private TableColumn<PurchaseItem, Void> actionsColumn;

    @FXML
    private Label totalCostLabel;

    @FXML
    private Button saveButton;

    private final ObservableList<SupplierOption> suppliers =
            FXCollections.observableArrayList();

    private final ObservableList<MaterialOption> materials =
            FXCollections.observableArrayList();

    private final ObservableList<PurchaseItem> items =
            FXCollections.observableArrayList();

    private boolean readyToSave;


    @FXML
    public void initialize() {

        purchaseIdField.setText("Automatically assigned");
        purchaseIdField.setEditable(false);
        purchaseIdField.setFocusTraversable(false);

        purchaseDatePicker.setValue(LocalDate.now());

        paymentCombo.getItems().addAll("Cash", "Card");

        paymentCombo.setValue("Cash");

        materialColumn.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().name));

        unitColumn.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().unit));

        quantityColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(data.getValue().quantity));

        costColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(data.getValue().unitCost));

        totalColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(data.getValue().getTotal()));

        itemsTable.setItems(items);

        setupActionsColumn();

        readyToSave = loadOptions();

        saveButton.setDisable(!readyToSave);
    }


    // Load suppliers and raw materials

    private boolean loadOptions() {

        suppliers.clear();

        materials.clear();

        try (Connection conn = DatabaseConnection.getConnection()) {

            String supplierSql = """
                    SELECT supplier_id, name
                    FROM supplier
                    ORDER BY name
                    """;

            try (PreparedStatement stmt =
                         conn.prepareStatement(supplierSql);
                 ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {

                    suppliers.add(new SupplierOption(
                            rs.getInt("supplier_id"),
                            rs.getString("name")
                    ));
                }
            }

            String materialSql = """
                    SELECT material_id, name, unit, unit_cost
                    FROM raw_material
                    ORDER BY name
                    """;

            try (PreparedStatement stmt =
                         conn.prepareStatement(materialSql);
                 ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {

                    materials.add(new MaterialOption(
                            rs.getInt("material_id"),
                            rs.getString("name"),
                            rs.getString("unit"),
                            rs.getBigDecimal("unit_cost")
                    ));
                }
            }

            supplierCombo.setItems(suppliers);

            return true;

        } catch (SQLException e) {

            showWarning("Failed to load data: " + e.getMessage());

            return false;
        }
    }


    // Add existing material

    @FXML
    private void addExistingMaterial() {

        if (materials.isEmpty()) {

            showWarning("No existing raw materials found.");

            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.setTitle("Sweet Corner");

        dialog.setHeaderText("Add Existing Raw Material");

        dialog.getDialogPane().getButtonTypes().addAll(
                ButtonType.OK, ButtonType.CANCEL
        );

        ComboBox<MaterialOption> combo = new ComboBox<>();

        combo.setItems(materials);

        combo.setPrefWidth(250);

        TextField quantityField = new TextField();

        TextField costField = new TextField();

        Label unitLabel = new Label("-");

        combo.valueProperty().addListener((obs, oldValue, value) -> {

            if (value != null) {

                unitLabel.setText(value.unit);

                costField.setText(
                        value.cost.toPlainString()
                );
            }
        });

        GridPane grid = createGrid();

        grid.add(new Label("Material:"), 0, 0);
        grid.add(combo, 1, 0);

        grid.add(new Label("Unit:"), 0, 1);
        grid.add(unitLabel, 1, 1);

        grid.add(new Label("Quantity:"), 0, 2);
        grid.add(quantityField, 1, 2);

        grid.add(new Label("Unit Cost:"), 0, 3);
        grid.add(costField, 1, 3);

        dialog.getDialogPane().setContent(grid);

        styleDialog(dialog.getDialogPane());

        Button save = (Button) dialog.getDialogPane()
                .lookupButton(ButtonType.OK);

        save.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {

            try {

                MaterialOption selected = combo.getValue();

                if (selected == null) {

                    throw new IllegalArgumentException(
                            "Select a raw material."
                    );
                }

                BigDecimal quantity =
                        readDecimal(quantityField, true);

                BigDecimal cost =
                        readDecimal(costField, false);

                checkDuplicate(selected.id);

                items.add(new PurchaseItem(
                        selected.id,
                        selected.name,
                        selected.unit,
                        quantity,
                        cost,
                        BigDecimal.ZERO,
                        false
                ));

                updateTotal();

            } catch (IllegalArgumentException e) {

                showWarning(e.getMessage());

                event.consume();
            }
        });

        dialog.showAndWait();
    }


    // Register new material inside purchase

    @FXML
    private void addNewMaterial() {

        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.setTitle("Sweet Corner");

        dialog.setHeaderText("Register New Raw Material");

        dialog.getDialogPane().getButtonTypes().addAll(
                ButtonType.OK, ButtonType.CANCEL
        );

        TextField idField = new TextField();

        TextField nameField = new TextField();

        TextField unitField = new TextField();

        TextField quantityField = new TextField();

        TextField costField = new TextField();

        TextField minimumField = new TextField();

        unitField.setPromptText("kg, g, L, pcs");

        GridPane grid = createGrid();

        grid.add(new Label("Material ID:"), 0, 0);
        grid.add(idField, 1, 0);

        grid.add(new Label("Material Name:"), 0, 1);
        grid.add(nameField, 1, 1);

        grid.add(new Label("Unit:"), 0, 2);
        grid.add(unitField, 1, 2);

        grid.add(new Label("Purchased Quantity:"), 0, 3);
        grid.add(quantityField, 1, 3);

        grid.add(new Label("Unit Cost:"), 0, 4);
        grid.add(costField, 1, 4);

        grid.add(new Label("Minimum Quantity:"), 0, 5);
        grid.add(minimumField, 1, 5);

        dialog.getDialogPane().setContent(grid);

        styleDialog(dialog.getDialogPane());

        Button save = (Button) dialog.getDialogPane()
                .lookupButton(ButtonType.OK);

        save.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {

            try {

                int id = Integer.parseInt(
                        idField.getText().trim()
                );

                String name = nameField.getText().trim();

                String unit = unitField.getText().trim();

                if (id <= 0 || name.isEmpty() || unit.isEmpty()
                        || name.length() > 100
                        || unit.length() > 20) {

                    throw new IllegalArgumentException(
                            "Enter valid material information."
                    );
                }

                checkDuplicate(id);

                for (MaterialOption material : materials) {

                    if (material.id == id) {

                        throw new IllegalArgumentException(
                                "Material ID already exists."
                        );
                    }
                }

                BigDecimal quantity =
                        readDecimal(quantityField, true);

                BigDecimal cost =
                        readDecimal(costField, false);

                BigDecimal minimum =
                        readDecimal(minimumField, false);

                items.add(new PurchaseItem(
                        id, name, unit,
                        quantity, cost, minimum, true
                ));

                updateTotal();

            } catch (IllegalArgumentException e) {

                showWarning(
                        e instanceof NumberFormatException
                                ? "Enter valid numeric values."
                                : e.getMessage()
                );

                event.consume();
            }
        });

        dialog.showAndWait();
    }


    // Prevent duplicate materials

    private void checkDuplicate(int materialId) {

        for (PurchaseItem item : items) {

            if (item.materialId == materialId) {

                throw new IllegalArgumentException(
                        "This material is already in the purchase."
                );
            }
        }
    }


    // Edit and remove purchase items before saving

    private void setupActionsColumn() {

        actionsColumn.setCellFactory(column -> new TableCell<>() {

            private final Button editButton = new Button("Edit");

            private final Button deleteButton = new Button("Remove");

            private final HBox buttons =
                    new HBox(5, editButton, deleteButton);

            {
                buttons.setAlignment(Pos.CENTER);

                editButton.getStyleClass().add("edit-button");

                deleteButton.getStyleClass().add("delete-button");

                editButton.setOnAction(event -> {

                    PurchaseItem item = getTableRow().getItem();

                    if (item != null) {

                        editItem(item);
                    }
                });

                deleteButton.setOnAction(event -> {

                    PurchaseItem item = getTableRow().getItem();

                    if (item != null) {

                        items.remove(item);

                        updateTotal();
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {

                super.updateItem(item, empty);

                setText(null);

                setGraphic(empty ? null : buttons);
            }
        });
    }


    private void editItem(PurchaseItem item) {

        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.setTitle("Sweet Corner");

        dialog.setHeaderText("Edit " + item.name);

        dialog.getDialogPane().getButtonTypes().addAll(
                ButtonType.OK, ButtonType.CANCEL
        );

        TextField quantityField = new TextField(
                item.quantity.toPlainString()
        );

        TextField costField = new TextField(
                item.unitCost.toPlainString()
        );

        GridPane grid = createGrid();

        grid.add(new Label("Quantity:"), 0, 0);
        grid.add(quantityField, 1, 0);

        grid.add(new Label("Unit Cost:"), 0, 1);
        grid.add(costField, 1, 1);

        dialog.getDialogPane().setContent(grid);

        styleDialog(dialog.getDialogPane());

        Button save = (Button) dialog.getDialogPane()
                .lookupButton(ButtonType.OK);

        save.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {

            try {

                BigDecimal quantity =
                        readDecimal(quantityField, true);

                BigDecimal cost =
                        readDecimal(costField, false);

                item.quantity = quantity;

                item.unitCost = cost;

                itemsTable.refresh();

                updateTotal();

            } catch (IllegalArgumentException e) {

                showWarning(e.getMessage());

                event.consume();
            }
        });

        dialog.showAndWait();
    }


    // Calculate total purchase cost

    private void updateTotal() {

        BigDecimal total = BigDecimal.ZERO;

        for (PurchaseItem item : items) {

            total = total.add(item.getTotal());
        }

        totalCostLabel.setText(
                total.setScale(2, RoundingMode.HALF_UP)
                        .toPlainString() + " NIS"
        );
    }


    // Save purchase and update stock

    @FXML
    private void savePurchase() {

        if (!readyToSave) {

            showWarning("Required data could not be loaded.");

            return;
        }

        SupplierOption supplier = supplierCombo.getValue();

        LocalDate date = purchaseDatePicker.getValue();

        String payment = paymentCombo.getValue();

        if (supplier == null || date == null
                || payment == null) {

            showWarning("Complete all purchase information.");

            return;
        }

        if (date.isAfter(LocalDate.now())) {

            showWarning("Purchase date cannot be in the future.");

            return;
        }

        if (items.isEmpty()) {

            showWarning("Add at least one raw material.");

            return;
        }

        Alert confirmation =
                new Alert(Alert.AlertType.CONFIRMATION);

        confirmation.setTitle("Sweet Corner");

        confirmation.setHeaderText("Confirm Material Receipt");

        confirmation.setContentText(
                "Confirm that all listed materials have been received."
        );

        styleDialog(confirmation.getDialogPane());

        if (confirmation.showAndWait().orElse(ButtonType.CANCEL)
                != ButtonType.OK) {

            return;
        }

        try (Connection conn = DatabaseConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {

                int purchaseId = com.sweetcorner.AutomaticIds.nextPurchaseId(conn);
                insertPurchase(
                        conn, purchaseId, date,
                        payment, supplier.id
                );

                for (PurchaseItem item : items) {

                    if (item.newMaterial) {

                        insertNewMaterial(conn, item);
                    }

                    insertPurchaseDetail(
                            conn, purchaseId, item
                    );

                    updateMaterialStock(conn, item);
                }

                conn.commit();

            } catch (SQLException e) {

                conn.rollback();

                throw e;
            }

        } catch (SQLException e) {

            if ("23505".equals(e.getSQLState())) {

                showWarning("A material ID or another unique value already exists.");

            } else {

                showWarning(
                        "Failed to save purchase: "
                                + e.getMessage()
                );
            }

            return;
        }

        saveButton.setDisable(true);

        Alert success =
                new Alert(Alert.AlertType.INFORMATION);

        success.setTitle("Success");

        success.setHeaderText(null);

        success.setContentText(
                "Purchase saved and raw material stock updated!"
        );

        styleDialog(success.getDialogPane());

        success.showAndWait();

        openPurchases();
    }


    // Insert purchase record

    private void insertPurchase(
            Connection conn,
            int id,
            LocalDate date,
            String payment,
            int supplierId) throws SQLException {

        String sql = """
                INSERT INTO purchase
                (purchase_id, purchase_date,
                 payment_method, supplier_id)
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, id);

            stmt.setDate(2, Date.valueOf(date));

            stmt.setString(3, payment);

            stmt.setInt(4, supplierId);

            stmt.executeUpdate();
        }
    }


    // Insert newly registered raw material

    private void insertNewMaterial(
            Connection conn,
            PurchaseItem item) throws SQLException {

        String sql = """
                INSERT INTO raw_material
                (material_id, name, unit, quantity,
                 unit_cost, minimum_quantity)
                VALUES (?, ?, ?, 0, ?, ?)
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, item.materialId);

            stmt.setString(2, item.name);

            stmt.setString(3, item.unit);

            stmt.setBigDecimal(4, item.unitCost);

            stmt.setBigDecimal(5, item.minimumQuantity);

            stmt.executeUpdate();
        }
    }


    // Save purchase details

    private void insertPurchaseDetail(
            Connection conn,
            int purchaseId,
            PurchaseItem item) throws SQLException {

        String sql = """
                INSERT INTO purchase_detail
                (purchase_id, material_id, quantity, unit_cost)
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, purchaseId);

            stmt.setInt(2, item.materialId);

            stmt.setBigDecimal(3, item.quantity);

            stmt.setBigDecimal(4, item.unitCost);

            stmt.executeUpdate();
        }
    }


    // Increase stock after receiving materials

    private void updateMaterialStock(
            Connection conn,
            PurchaseItem item) throws SQLException {

        String sql = """
                UPDATE raw_material
                SET quantity = quantity + ?,
                    unit_cost = ?
                WHERE material_id = ?
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setBigDecimal(1, item.quantity);

            stmt.setBigDecimal(2, item.unitCost);

            stmt.setInt(3, item.materialId);

            if (stmt.executeUpdate() != 1) {

                throw new SQLException(
                        "Material could not be updated."
                );
            }
        }
    }


    // Numeric validation

    private BigDecimal readDecimal(
            TextField field, boolean positive) {

        try {

            BigDecimal value = new BigDecimal(
                    field.getText().trim()
            );

            if (value.signum() < 0
                    || (positive && value.signum() == 0)
                    || value.scale() > 2
                    || value.compareTo(
                    new BigDecimal("99999999.99")
            ) > 0) {

                throw new NumberFormatException();
            }

            return value;

        } catch (NumberFormatException e) {

            throw new IllegalArgumentException(
                    "Enter valid quantities and costs with up to two decimal places."
            );
        }
    }


    // Supplier option

    private static class SupplierOption {

        private final int id;
        private final String name;

        SupplierOption(int id, String name) {

            this.id = id;

            this.name = name;
        }

        @Override
        public String toString() {

            return name + " (#" + id + ")";
        }
    }


    // Material option

    private static class MaterialOption {

        private final int id;

        private final String name;

        private final String unit;

        private final BigDecimal cost;

        MaterialOption(
                int id, String name,
                String unit, BigDecimal cost) {

            this.id = id;

            this.name = name;

            this.unit = unit;

            this.cost = cost;
        }

        @Override
        public String toString() {

            return name + " (" + unit + ", #" + id + ")";
        }
    }


    // Purchase item model

    public static class PurchaseItem {

        private final int materialId;

        private final String name;

        private final String unit;

        private BigDecimal quantity;

        private BigDecimal unitCost;

        private final BigDecimal minimumQuantity;

        private final boolean newMaterial;

        PurchaseItem(
                int materialId,
                String name,
                String unit,
                BigDecimal quantity,
                BigDecimal unitCost,
                BigDecimal minimumQuantity,
                boolean newMaterial) {

            this.materialId = materialId;

            this.name = name;

            this.unit = unit;

            this.quantity = quantity;

            this.unitCost = unitCost;

            this.minimumQuantity = minimumQuantity;

            this.newMaterial = newMaterial;
        }

        public BigDecimal getTotal() {

            return quantity.multiply(unitCost);
        }
    }


    private GridPane createGrid() {

        GridPane grid = new GridPane();

        grid.setPadding(new Insets(25));

        grid.setHgap(15);

        grid.setVgap(15);

        return grid;
    }


    private void styleDialog(DialogPane pane) {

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

        styleDialog(alert.getDialogPane());

        alert.showAndWait();
    }


    // Navigation

    @FXML
    private void openDashboard() {
        NavigationManager.navigate(itemsTable, "dashboard.fxml", "Dashboard");
    }

    @FXML
    private void openOrders() {
        NavigationManager.navigate(itemsTable, "orders.fxml", "Orders");
    }

    @FXML
    private void openCustomers() {
        NavigationManager.navigate(itemsTable, "Customers.fxml", "Customers");
    }

    @FXML
    private void openProducts() {
        NavigationManager.navigate(itemsTable, "Products.fxml", "Products");
    }

    @FXML
    private void openEmployees() {
        NavigationManager.navigate(itemsTable, "Employees.fxml", "Employees");
    }

    @FXML
    private void openSuppliers() {
        NavigationManager.navigate(itemsTable, "Suppliers.fxml", "Suppliers");
    }

    @FXML
    private void openRawMaterials() {
        NavigationManager.navigate(itemsTable, "RawMaterials.fxml", "Raw Materials");
    }

    @FXML
    private void openPurchases() {
        NavigationManager.navigate(itemsTable, "Purchases.fxml", "Purchases");
    }

    @FXML
    private void openReports() {
        NavigationManager.navigate(itemsTable, "Reports.fxml", "Reports");
    }

    @FXML
    private void openProfile() {
        NavigationManager.navigate(itemsTable, "profilepage.fxml", "My Profile");
    }

    @FXML
    private void logout() {
        NavigationManager.logout(itemsTable);
    }
}