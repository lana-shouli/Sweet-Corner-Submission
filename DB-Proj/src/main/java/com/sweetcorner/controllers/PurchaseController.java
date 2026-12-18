package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.models.Purchase;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.geometry.Pos;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.SimpleObjectProperty;
import com.sweetcorner.NavigationManager;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import java.sql.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.io.IOException;

public class PurchaseController {

    @FXML
    private TableView<Purchase> purchaseTable;

    @FXML
    private TableColumn<Purchase, Integer> idColumn;

    @FXML
    private TableColumn<Purchase, String> supplierColumn;

    @FXML
    private TableColumn<Purchase, LocalDate> dateColumn;

    @FXML
    private TableColumn<Purchase, String> paymentColumn;

    @FXML
    private TableColumn<Purchase, BigDecimal> totalColumn;

    @FXML
    private TableColumn<Purchase, Void> actionsColumn;

    @FXML
    private TextField searchField;

    @FXML
    private ComboBox<String> paymentFilter;

    @FXML
    private ComboBox<String> dateFilter;

    @FXML
    private Label totalPurchasesLabel;

    @FXML
    private Label totalCostLabel;

    @FXML
    private Label monthlyPurchasesLabel;

    private final ObservableList<Purchase> purchases =
            FXCollections.observableArrayList();

    private FilteredList<Purchase> filteredPurchases;


    // Initialize

    @FXML
    public void initialize() {

        idColumn.setCellValueFactory(data ->
                new SimpleIntegerProperty(
                        data.getValue().getPurchaseId()
                ).asObject());

        supplierColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getSupplierName()
                ));

        dateColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getPurchaseDate()
                ));

        paymentColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getPaymentMethod()
                ));

        totalColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getTotalCost()
                ));

        setupFilters();

        setupActionsColumn();

        loadPurchases();
    }


    // Load purchases

    private void loadPurchases() {

        String sql = """
                SELECT p.purchase_id,
                       p.purchase_date,
                       p.payment_method,
                       s.name AS supplier_name,
                       COALESCE(
                           SUM(pd.quantity * pd.unit_cost), 0
                       ) AS total_cost

                FROM purchase p

                JOIN supplier s
                  ON p.supplier_id = s.supplier_id

                LEFT JOIN purchase_detail pd
                  ON p.purchase_id = pd.purchase_id

                GROUP BY p.purchase_id,
                         p.purchase_date,
                         p.payment_method,
                         s.name

                ORDER BY p.purchase_date DESC,
                         p.purchase_id DESC
                """;

        ObservableList<Purchase> loaded =
                FXCollections.observableArrayList();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                loaded.add(new Purchase(

                        rs.getInt("purchase_id"),

                        rs.getString("supplier_name"),

                        rs.getDate("purchase_date")
                                .toLocalDate(),

                        rs.getString("payment_method"),

                        rs.getBigDecimal("total_cost")
                ));
            }

            purchases.setAll(loaded);

            updateStatistics();

        } catch (SQLException e) {

            showWarning(
                    "Failed to load purchases: "
                            + e.getMessage()
            );
        }
    }


    // Statistics

    private void updateStatistics() {

        BigDecimal totalCost = BigDecimal.ZERO;

        int monthlyPurchases = 0;

        LocalDate today = LocalDate.now();

        for (Purchase purchase : purchases) {

            totalCost = totalCost.add(
                    purchase.getTotalCost()
            );

            LocalDate date = purchase.getPurchaseDate();

            if (date.getYear() == today.getYear()
                    && date.getMonth() == today.getMonth()) {

                monthlyPurchases++;
            }
        }

        totalPurchasesLabel.setText(
                String.valueOf(purchases.size())
        );

        totalCostLabel.setText(
                totalCost.setScale(
                        2,
                        java.math.RoundingMode.HALF_UP
                ).toPlainString() + " NIS"
        );

        monthlyPurchasesLabel.setText(
                String.valueOf(monthlyPurchases)
        );
    }


    // Search and filtering

    private void setupFilters() {

        paymentFilter.getItems().addAll(
                "All Payments",
                "Cash",
                "Card"
        );

        paymentFilter.setValue("All Payments");

        dateFilter.getItems().addAll(
                "All Dates",
                "Today",
                "Last 7 Days",
                "This Month"
        );

        dateFilter.setValue("All Dates");

        filteredPurchases =
                new FilteredList<>(purchases, p -> true);

        searchField.textProperty().addListener(
                (obs, oldValue, newValue) -> applyFilters()
        );

        paymentFilter.valueProperty().addListener(
                (obs, oldValue, newValue) -> applyFilters()
        );

        dateFilter.valueProperty().addListener(
                (obs, oldValue, newValue) -> applyFilters()
        );

        SortedList<Purchase> sortedPurchases =
                new SortedList<>(filteredPurchases);

        sortedPurchases.comparatorProperty()
                .bind(purchaseTable.comparatorProperty());

        purchaseTable.setItems(sortedPurchases);
    }


    private void applyFilters() {

        String keyword =
                searchField.getText().trim().toLowerCase();

        String payment = paymentFilter.getValue();

        String dateRange = dateFilter.getValue();

        LocalDate today = LocalDate.now();

        filteredPurchases.setPredicate(purchase -> {

            boolean matchesSearch =
                    purchase.getSupplierName()
                            .toLowerCase().contains(keyword)

                            || String.valueOf(
                            purchase.getPurchaseId()
                    ).contains(keyword);

            boolean matchesPayment =
                    payment == null

                            || "All Payments".equals(payment)

                            || payment.equals(
                            purchase.getPaymentMethod()
                    );

            boolean matchesDate = true;

            LocalDate date =
                    purchase.getPurchaseDate();

            if (dateRange != null) {

                switch (dateRange) {

                    case "Today":

                        matchesDate = date.equals(today);

                        break;

                    case "Last 7 Days":

                        matchesDate =
                                !date.isBefore(today.minusDays(6))
                                        && !date.isAfter(today);

                        break;

                    case "This Month":

                        matchesDate =
                                date.getMonth() == today.getMonth()

                                        && date.getYear() == today.getYear();

                        break;
                }
            }

            return matchesSearch
                    && matchesPayment
                    && matchesDate;
        });
    }


    @FXML
    private void resetFilters() {

        searchField.clear();

        paymentFilter.setValue("All Payments");

        dateFilter.setValue("All Dates");
    }


    // View button

    private void setupActionsColumn() {

        actionsColumn.setCellFactory(column -> new TableCell<>() {

            private final Button viewButton =
                    new Button("View");

            {
                viewButton.getStyleClass().add("view-button");

                viewButton.setOnAction(event -> {

                    Purchase purchase =
                            getTableRow().getItem();

                    if (purchase != null) {

                        openPurchaseDetails(purchase);
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {

                super.updateItem(item, empty);

                setText(null);

                setGraphic(empty ? null : viewButton);

                setAlignment(Pos.CENTER);
            }
        });
    }


    // Temporary purchase details

    private void openPurchaseDetails(Purchase purchase) {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/fxml/PurchaseDetails.fxml"
                    )
            );

            Scene scene = new Scene(loader.load());

            PurchaseDetailsController controller =
                    loader.getController();

            controller.setPurchase(purchase);

            Stage stage = (Stage) purchaseTable
                    .getScene().getWindow();

            stage.setScene(scene);

            stage.setTitle("Sweet Corner - Purchase Details");

            stage.show();

        } catch (IOException e) {

            e.printStackTrace();

            showWarning("Could not open purchase details.");
        }
    }


    // Temporary until PurchaseForm is completed

    @FXML
    private void openNewPurchase() {

        navigateTo("/fxml/PurchaseForm.fxml", "New Purchase");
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
    private void openDashboard(ActionEvent event) {
        NavigationManager.navigate((Node) event.getSource(),
                "dashboard.fxml", "Dashboard");
    }

    @FXML
    private void openOrders(ActionEvent event) {
        NavigationManager.navigate((Node) event.getSource(),
                "orders.fxml", "Orders");
    }

    @FXML
    private void openCustomers(ActionEvent event) {
        NavigationManager.navigate((Node) event.getSource(),
                "Customers.fxml", "Customers");
    }

    @FXML
    private void openProducts(ActionEvent event) {
        NavigationManager.navigate((Node) event.getSource(),
                "Products.fxml", "Products");
    }

    @FXML
    private void openEmployees(ActionEvent event) {
        NavigationManager.navigate((Node) event.getSource(),
                "Employees.fxml", "Employees");
    }

    @FXML
    private void openSuppliers(ActionEvent event) {
        NavigationManager.navigate((Node) event.getSource(),
                "Suppliers.fxml", "Suppliers");
    }

    @FXML
    private void openRawMaterials(ActionEvent event) {
        NavigationManager.navigate((Node) event.getSource(),
                "RawMaterials.fxml", "Raw Materials");
    }

    @FXML
    private void openPurchases(ActionEvent event) {
        NavigationManager.navigate((Node) event.getSource(),
                "Purchases.fxml", "Purchases");
    }

    @FXML
    private void openReports(ActionEvent event) {
        NavigationManager.navigate((Node) event.getSource(),
                "Reports.fxml", "Reports");
    }

    @FXML
    private void logout(ActionEvent event) {
        NavigationManager.logout((Node) event.getSource());
    }


    private void navigateTo(String path, String title) {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(path)
            );

            Scene scene = new Scene(loader.load());

            Stage stage = (Stage) purchaseTable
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
    private void openProfile(ActionEvent event) {
        NavigationManager.navigate(
                (Node) event.getSource(),
                "profilepage.fxml",
                "My Profile"
        );
    }
}