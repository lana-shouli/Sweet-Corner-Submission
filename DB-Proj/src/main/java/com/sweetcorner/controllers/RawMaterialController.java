package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.models.RawMaterial;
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

public class RawMaterialController {

    @FXML
    private TableView<RawMaterial> materialTable;

    @FXML
    private TableColumn<RawMaterial, Integer> idColumn;

    @FXML
    private TableColumn<RawMaterial, String> nameColumn;

    @FXML
    private TableColumn<RawMaterial, String> unitColumn;

    @FXML
    private TableColumn<RawMaterial, BigDecimal> quantityColumn;

    @FXML
    private TableColumn<RawMaterial, BigDecimal> costColumn;

    @FXML
    private TableColumn<RawMaterial, BigDecimal> minimumColumn;

    @FXML
    private TableColumn<RawMaterial, String> statusColumn;



    @FXML
    private TextField searchField;

    @FXML
    private ComboBox<String> stockFilter;



    @FXML
    private Label totalMaterialsLabel;

    @FXML
    private Label lowStockLabel;

    @FXML
    private Label outOfStockLabel;

    private final ObservableList<RawMaterial> materials =
            FXCollections.observableArrayList();

    private FilteredList<RawMaterial> filteredMaterials;


    // Initialize

    @FXML
    public void initialize() {

        idColumn.setCellValueFactory(data ->
                new SimpleIntegerProperty(
                        data.getValue().getMaterialId()
                ).asObject());

        nameColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getName()
                ));

        unitColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getUnit()
                ));

        quantityColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getQuantity()
                ));

        costColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getUnitCost()
                ));

        minimumColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getMinimumQuantity()
                ));

        statusColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getStockStatus()
                ));

        setupStatusColumn();

        setupSearch();



        loadMaterials();


    }


    // Load materials

    private void loadMaterials() {

        ObservableList<RawMaterial> loaded =
                FXCollections.observableArrayList();

        String sql = """
                SELECT material_id, name, unit,
                       quantity, unit_cost, minimum_quantity
                FROM raw_material
                ORDER BY material_id
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                loaded.add(new RawMaterial(
                        rs.getInt("material_id"),
                        rs.getString("name"),
                        rs.getString("unit"),
                        rs.getBigDecimal("quantity"),
                        rs.getBigDecimal("unit_cost"),
                        rs.getBigDecimal("minimum_quantity")
                ));
            }

            materials.setAll(loaded);

            updateStatistics();

        } catch (SQLException e) {

            showWarning(
                    "Failed to load materials: " + e.getMessage()
            );
        }
    }


    // Inventory statistics

    private void updateStatistics() {

        int lowStock = 0;

        int outOfStock = 0;

        for (RawMaterial material : materials) {

            String status = material.getStockStatus();

            if ("Low Stock".equals(status)) {
                lowStock++;
            }

            if ("Out of Stock".equals(status)) {
                outOfStock++;
            }
        }

        totalMaterialsLabel.setText(
                String.valueOf(materials.size())
        );

        lowStockLabel.setText(
                String.valueOf(lowStock)
        );

        outOfStockLabel.setText(
                String.valueOf(outOfStock)
        );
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


    // Search and filter

    private void setupSearch() {

        stockFilter.getItems().addAll(
                "All",
                "In Stock",
                "Low Stock",
                "Out of Stock"
        );

        stockFilter.setValue("All");

        filteredMaterials =
                new FilteredList<>(materials, material -> true);

        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> applyFilters()
        );

        stockFilter.valueProperty().addListener(
                (observable, oldValue, newValue) -> applyFilters()
        );

        SortedList<RawMaterial> sortedMaterials =
                new SortedList<>(filteredMaterials);

        sortedMaterials.comparatorProperty()
                .bind(materialTable.comparatorProperty());

        materialTable.setItems(sortedMaterials);
    }


    private void applyFilters() {

        String keyword =
                searchField.getText().trim().toLowerCase();

        String selectedStatus = stockFilter.getValue();

        filteredMaterials.setPredicate(material -> {

            boolean matchesSearch =
                    material.getName().toLowerCase().contains(keyword)

                            || material.getUnit().toLowerCase().contains(keyword)

                            || String.valueOf(material.getMaterialId())
                            .contains(keyword);

            boolean matchesStatus =
                    selectedStatus == null
                            || "All".equals(selectedStatus)
                            || selectedStatus.equals(material.getStockStatus());

            return matchesSearch && matchesStatus;
        });
    }


    // Action buttons



    // Add and edit material




    // Insert or update material




    // Confirm deletion



    // Delete material







    // Dialog styling

    private void applyDialogStyle(DialogPane pane) {

        pane.getStylesheets().add(
                getClass().getResource("/fxml/suppliers.css")
                        .toExternalForm()
        );

        pane.getStyleClass().add("supplier-dialog");
    }


    // Warning messages

    private void showWarning(String message) {

        Alert alert = new Alert(Alert.AlertType.WARNING);

        alert.setTitle("Sweet Corner");

        alert.setHeaderText(null);

        alert.setContentText(message);

        applyDialogStyle(alert.getDialogPane());

        alert.showAndWait();
    }


    // Success messages




    // Navigation

    // Navigation

    @FXML
    private void openDashboard() {
        NavigationManager.navigate(materialTable,
                "dashboard.fxml", "Dashboard");
    }

    @FXML
    private void openOrders() {
        NavigationManager.navigate(materialTable,
                "orders.fxml", "Orders");
    }

    @FXML
    private void openCustomers() {
        NavigationManager.navigate(materialTable,
                "Customers.fxml", "Customers");
    }

    @FXML
    private void openProducts() {
        NavigationManager.navigate(materialTable,
                "Products.fxml", "Products");
    }

    @FXML
    private void openEmployees() {
        NavigationManager.navigate(materialTable,
                "Employees.fxml", "Employees");
    }

    @FXML
    private void openSuppliers() {
        NavigationManager.navigate(materialTable,
                "Suppliers.fxml", "Suppliers");
    }

    @FXML
    private void openRawMaterials() {
        NavigationManager.navigate(materialTable,
                "RawMaterials.fxml", "Raw Materials");
    }

    @FXML
    private void openPurchases() {
        NavigationManager.navigate(materialTable,
                "Purchases.fxml", "Purchases");
    }

    @FXML
    private void openReports() {
        NavigationManager.navigate(materialTable,
                "Reports.fxml", "Reports");
    }

    @FXML
    private void openProfile() {
        NavigationManager.navigate(materialTable,
                "profilepage.fxml", "My Profile");
    }

    @FXML
    private void logout() {
        NavigationManager.logout(materialTable);
    }
    @FXML
    private void navigateSidebar(javafx.event.ActionEvent event) {
        ManagerSidebarNavigation.navigate(event);
    }

}