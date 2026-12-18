package com.sweetcorner.controllers;
import javafx.scene.layout.HBox;
import javafx.geometry.Pos;
import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.models.Supplier;
import javafx.collections.transformation.FilteredList;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.layout.GridPane;
import javafx.scene.control.ButtonBar.ButtonData;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import java.io.IOException;
import com.sweetcorner.NavigationManager;
import javafx.event.ActionEvent;
import javafx.scene.Node;
public class SupplierController {

    @FXML
    private TableView<Supplier> supplierTable;

    @FXML
    private TableColumn<Supplier, Integer> numberColumn;

    @FXML
    private TableColumn<Supplier, Integer> idColumn;

    @FXML
    private TableColumn<Supplier, String> nameColumn;

    @FXML
    private TableColumn<Supplier, String> phoneColumn;

    @FXML
    private TableColumn<Supplier, Void> actionsColumn;

    @FXML
    private TextField searchField;

    @FXML
    private Button addSupplierButton;

    private final ObservableList<Supplier> suppliers =
            FXCollections.observableArrayList();

    @FXML
    private void navigateSidebar(javafx.event.ActionEvent event) {
        ManagerSidebarNavigation.navigate(event);
    }

    @FXML
    public void initialize() {

        idColumn.setCellValueFactory(data ->
                new SimpleIntegerProperty(
                        data.getValue().getSupplierId()).asObject());

        nameColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getName()));

        phoneColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getPhone()));

        numberColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : String.valueOf(getIndex() + 1));
            }
        });

        loadSuppliers();
        setupSearch();
        addSupplierButton.setOnAction(event -> openAddSupplierDialog());
        setupActionsColumn();
    }

    private void loadSuppliers() {

        suppliers.clear();

        String sql = "SELECT supplier_id, name, phone "
                + "FROM supplier ORDER BY supplier_id";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                Supplier supplier = new Supplier(
                        rs.getInt("supplier_id"),
                        rs.getString("name"),
                        rs.getString("phone")
                );

                suppliers.add(supplier);
            }

        } catch (SQLException e) {

            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Database Error");
            alert.setHeaderText("Failed to load suppliers");
            alert.setContentText(e.getMessage());
            alert.showAndWait();
        }
    }
        private void setupSearch() {

            FilteredList<Supplier> filteredSuppliers =
                    new FilteredList<>(suppliers, supplier -> true);

            searchField.textProperty().addListener(
                    (observable, oldValue, newValue) -> {

                        filteredSuppliers.setPredicate(supplier -> {

                            if (newValue == null || newValue.trim().isEmpty()) {
                                return true;
                            }

                            String keyword = newValue.trim().toLowerCase();

                            return supplier.getName()
                                    .toLowerCase()
                                    .contains(keyword);
                        });
                    });

            supplierTable.setItems(filteredSuppliers);
        }
    private void openAddSupplierDialog() {

        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.setTitle("Sweet Corner - Add Supplier");
        dialog.setHeaderText("Add a New Supplier");

        ButtonType saveButtonType =
                new ButtonType("Save Supplier", ButtonData.OK_DONE);

        dialog.getDialogPane().getButtonTypes().addAll(
                saveButtonType, ButtonType.CANCEL
        );

        TextField idField = new TextField("Automatically assigned");
        idField.setEditable(false);
        idField.setFocusTraversable(false);

        TextField nameField = new TextField();
        nameField.setPromptText("Enter supplier name");

        TextField phoneField = new TextField();
        phoneField.setPromptText("Enter 10-digit phone number");

        GridPane grid = new GridPane();

        grid.setHgap(15);
        grid.setVgap(18);
        grid.setPadding(new Insets(25));

        grid.add(new Label("Supplier ID:"), 0, 0);
        grid.add(idField, 1, 0);

        grid.add(new Label("Supplier Name:"), 0, 1);
        grid.add(nameField, 1, 1);

        grid.add(new Label("Phone Number:"), 0, 2);
        grid.add(phoneField, 1, 2);

        idField.setPrefWidth(250);
        nameField.setPrefWidth(250);
        phoneField.setPrefWidth(250);

        dialog.getDialogPane().setContent(grid);

        dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/fxml/suppliers.css")
                        .toExternalForm()
        );

        dialog.getDialogPane().getStyleClass().add("supplier-dialog");

        Button saveButton = (Button) dialog.getDialogPane()
                .lookupButton(saveButtonType);

        saveButton.getStyleClass().add("add-button");

        saveButton.addEventFilter(
                javafx.event.ActionEvent.ACTION, event -> {

                    String name = nameField.getText().trim();
                    String phone = phoneField.getText().trim();

                    if (name.isEmpty() || phone.isEmpty()) {
                        showWarning("Please fill in all fields.");
                        event.consume();
                        return;
                    }

                    if (name.length() > 100) {
                        showWarning("Supplier name cannot exceed 100 characters.");
                        event.consume();
                        return;
                    }

                    if (!phone.matches("[0-9]{10}")) {
                        showWarning("Phone number must contain exactly 10 digits.");
                        event.consume();
                        return;
                    }

                    if (!addSupplier(name, phone)) {
                        event.consume();
                    }
                });

        dialog.showAndWait();
    }
    private boolean addSupplier(String name, String phone) {
        String sql = "INSERT INTO supplier "
                + "(supplier_id, name, phone) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int id = com.sweetcorner.AutomaticIds.nextSupplierId(conn);
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, id);
                    stmt.setString(2, name);
                    stmt.setString(3, phone);
                    stmt.executeUpdate();
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                showWarning("A supplier with this phone number already exists.");
            } else {
                showWarning("Failed to add supplier: " + e.getMessage());
            }
            return false;
        }

        searchField.clear();
        loadSuppliers();
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Success");
        alert.setHeaderText(null);
        alert.setContentText("Supplier added successfully!");
        alert.showAndWait();
        return true;
    }
    private void showWarning(String message) {

        Alert alert = new Alert(Alert.AlertType.WARNING);

        alert.setTitle("Sweet Corner");
        alert.setHeaderText(null);
        alert.setContentText(message);

        alert.showAndWait();
    }
    private void setupActionsColumn() {

        actionsColumn.setCellFactory(column -> new TableCell<>() {

            private final Button editButton = new Button("Edit");
            private final Button deleteButton = new Button("Delete");

            private final HBox buttons =
                    new HBox(10, editButton, deleteButton);

            {
                editButton.getStyleClass().add("edit-button");
                deleteButton.getStyleClass().add("delete-button");

                buttons.setAlignment(Pos.CENTER);

                editButton.setOnAction(event -> {
                    Supplier supplier = getTableRow().getItem();

                    if (supplier != null) {
                        openEditSupplierDialog(supplier);
                    }
                });
                deleteButton.setOnAction(event -> {
                    Supplier supplier = getTableRow().getItem();

                    if (supplier != null) {
                        confirmDeleteSupplier(supplier);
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
    private void openEditSupplierDialog(Supplier supplier) {

        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.setTitle("Sweet Corner - Edit Supplier");
        dialog.setHeaderText("Edit Supplier Information");

        ButtonType saveButtonType =
                new ButtonType("Save Changes", ButtonData.OK_DONE);

        dialog.getDialogPane().getButtonTypes().addAll(
                saveButtonType, ButtonType.CANCEL
        );

        TextField idField = new TextField(
                String.valueOf(supplier.getSupplierId())
        );

        idField.setEditable(false);

        TextField nameField = new TextField(supplier.getName());

        TextField phoneField = new TextField(supplier.getPhone());

        GridPane grid = new GridPane();

        grid.setHgap(15);
        grid.setVgap(18);
        grid.setPadding(new Insets(25));

        grid.add(new Label("Supplier ID:"), 0, 0);
        grid.add(idField, 1, 0);

        grid.add(new Label("Supplier Name:"), 0, 1);
        grid.add(nameField, 1, 1);

        grid.add(new Label("Phone Number:"), 0, 2);
        grid.add(phoneField, 1, 2);

        idField.setPrefWidth(250);
        nameField.setPrefWidth(250);
        phoneField.setPrefWidth(250);

        dialog.getDialogPane().setContent(grid);

        dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/fxml/suppliers.css")
                        .toExternalForm()
        );

        dialog.getDialogPane().getStyleClass()
                .add("supplier-dialog");

        Button saveButton = (Button) dialog.getDialogPane()
                .lookupButton(saveButtonType);

        saveButton.getStyleClass().add("add-button");

        saveButton.addEventFilter(
                javafx.event.ActionEvent.ACTION, event -> {

                    String name = nameField.getText().trim();
                    String phone = phoneField.getText().trim();

                    if (name.isEmpty() || phone.isEmpty()) {
                        showWarning("Please fill in all fields.");
                        event.consume();
                        return;
                    }

                    if (name.length() > 100) {
                        showWarning("Supplier name cannot exceed 100 characters.");
                        event.consume();
                        return;
                    }

                    if (!phone.matches("[0-9]{10}")) {
                        showWarning("Phone number must contain exactly 10 digits.");
                        event.consume();
                        return;
                    }

                    if (!updateSupplier(
                            supplier.getSupplierId(), name, phone)) {

                        event.consume();
                    }
                });

        dialog.showAndWait();
    }
    private boolean updateSupplier(int id, String name, String phone) {

        String sql = "UPDATE supplier "
                + "SET name = ?, phone = ? "
                + "WHERE supplier_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, name);
            stmt.setString(2, phone);
            stmt.setInt(3, id);

            int updatedRows = stmt.executeUpdate();

            if (updatedRows == 0) {
                showWarning("Supplier not found.");
                return false;
            }

            searchField.clear();
            loadSuppliers();

            Alert alert = new Alert(Alert.AlertType.INFORMATION);

            alert.setTitle("Success");
            alert.setHeaderText(null);
            alert.setContentText("Supplier updated successfully!");
            alert.showAndWait();

            return true;

        } catch (SQLException e) {

            showWarning("Failed to update supplier: " + e.getMessage());

            return false;
        }
    }
    private void confirmDeleteSupplier(Supplier supplier) {

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);

        alert.setTitle("Sweet Corner - Delete Supplier");
        alert.setHeaderText("Delete Supplier");

        alert.setContentText(
                "Are you sure you want to delete "
                        + supplier.getName() + "?"
        );

        alert.getDialogPane().getStylesheets().add(
                getClass().getResource("/fxml/suppliers.css")
                        .toExternalForm()
        );

        alert.getDialogPane().getStyleClass()
                .add("supplier-dialog");

        ButtonType deleteType = new ButtonType(
                "Delete", ButtonData.OK_DONE
        );

        alert.getButtonTypes().setAll(
                deleteType, ButtonType.CANCEL
        );

        Button deleteButton = (Button) alert.getDialogPane()
                .lookupButton(deleteType);

        deleteButton.getStyleClass().add("delete-button");

        alert.showAndWait().ifPresent(response -> {

            if (response == deleteType) {
                deleteSupplier(supplier.getSupplierId());
            }
        });
    }
    private void deleteSupplier(int id) {

        String sql = "DELETE FROM supplier WHERE supplier_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);

            int deletedRows = stmt.executeUpdate();

            if (deletedRows == 0) {
                showWarning("Supplier not found.");
                return;
            }

            searchField.clear();
            loadSuppliers();

            Alert alert = new Alert(Alert.AlertType.INFORMATION);

            alert.setTitle("Success");
            alert.setHeaderText(null);
            alert.setContentText("Supplier deleted successfully!");

            alert.showAndWait();

        } catch (SQLException e) {

            if ("23503".equals(e.getSQLState())) {

                showWarning(
                        "Cannot delete this supplier because "
                                + "it is linked to existing purchases."
                );

            } else {

                showWarning(
                        "Failed to delete supplier: "
                                + e.getMessage()
                );
            }
        }
    }
    // Navigation

    @FXML
    private void openDashboard() {
        NavigationManager.navigate(supplierTable,
                "dashboard.fxml", "Dashboard");
    }

    @FXML
    private void openOrders() {
        NavigationManager.navigate(supplierTable,
                "orders.fxml", "Orders");
    }

    @FXML
    private void openCustomers() {
        NavigationManager.navigate(supplierTable,
                "Customers.fxml", "Customers");
    }

    @FXML
    private void openProducts() {
        NavigationManager.navigate(supplierTable,
                "Products.fxml", "Products");
    }

    @FXML
    private void openEmployees() {
        NavigationManager.navigate(supplierTable,
                "Employees.fxml", "Employees");
    }

    @FXML
    private void openSuppliers() {
        NavigationManager.navigate(supplierTable,
                "Suppliers.fxml", "Suppliers");
    }

    @FXML
    private void openRawMaterials() {
        NavigationManager.navigate(supplierTable,
                "RawMaterials.fxml", "Raw Materials");
    }

    @FXML
    private void openPurchases() {
        NavigationManager.navigate(supplierTable,
                "Purchases.fxml", "Purchases");
    }

    @FXML
    private void openReports() {
        NavigationManager.navigate(supplierTable,
                "Reports.fxml", "Reports");
    }

    @FXML
    private void openProfile() {
        NavigationManager.navigate(supplierTable,
                "profilepage.fxml", "My Profile");
    }

    @FXML
    private void logout() {
        NavigationManager.logout(supplierTable);
    }
}
