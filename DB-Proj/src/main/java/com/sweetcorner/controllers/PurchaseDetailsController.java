package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.models.Purchase;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.SimpleObjectProperty;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import javafx.print.PrinterJob;
import javafx.print.PageLayout;
import javafx.scene.transform.Scale;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.format.DateTimeFormatter;
import java.io.IOException;

public class PurchaseDetailsController {

    @FXML
    private Label purchaseIdLabel;

    @FXML
    private Label supplierLabel;

    @FXML
    private Label dateLabel;

    @FXML
    private Label paymentLabel;

    @FXML
    private Label totalCostLabel;

    @FXML
    private VBox printArea;

    @FXML
    private TableView<PurchaseMaterial> materialsTable;

    @FXML
    private TableColumn<PurchaseMaterial, Integer> materialIdColumn;

    @FXML
    private TableColumn<PurchaseMaterial, String> materialNameColumn;

    @FXML
    private TableColumn<PurchaseMaterial, String> unitColumn;

    @FXML
    private TableColumn<PurchaseMaterial, BigDecimal> quantityColumn;

    @FXML
    private TableColumn<PurchaseMaterial, BigDecimal> unitCostColumn;

    @FXML
    private TableColumn<PurchaseMaterial, BigDecimal> totalColumn;

    private final ObservableList<PurchaseMaterial> materials =
            FXCollections.observableArrayList();

    private Purchase purchase;

    private boolean detailsLoaded;


    // Initialize

    @FXML
    public void initialize() {

        materialIdColumn.setCellValueFactory(data ->
                new SimpleIntegerProperty(
                        data.getValue().materialId
                ).asObject());

        materialNameColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().name
                ));

        unitColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().unit
                ));

        quantityColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().quantity
                ));

        unitCostColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().unitCost
                ));

        totalColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().getTotal()
                ));

        formatMoneyColumn(unitCostColumn);
        formatMoneyColumn(totalColumn);

        materialsTable.setItems(materials);
    }


    // Set selected purchase

    public void setPurchase(Purchase purchase) {

        this.purchase = purchase;

        purchaseIdLabel.setText(
                String.valueOf(purchase.getPurchaseId())
        );

        supplierLabel.setText(
                purchase.getSupplierName()
        );

        dateLabel.setText(
                purchase.getPurchaseDate().format(
                        DateTimeFormatter.ofPattern("dd/MM/yyyy")
                )
        );

        paymentLabel.setText(
                purchase.getPaymentMethod()
        );

        loadPurchaseMaterials();
    }


    // Load purchased materials

    private void loadPurchaseMaterials() {

        materials.clear();

        detailsLoaded = false;

        totalCostLabel.setText("-");

        String sql = """
                SELECT pd.material_id,
                       rm.name,
                       rm.unit,
                       pd.quantity,
                       pd.unit_cost

                FROM purchase_detail pd

                JOIN raw_material rm
                  ON pd.material_id = rm.material_id

                WHERE pd.purchase_id = ?

                ORDER BY pd.material_id
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, purchase.getPurchaseId());

            try (ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {

                    materials.add(new PurchaseMaterial(

                            rs.getInt("material_id"),

                            rs.getString("name"),

                            rs.getString("unit"),

                            rs.getBigDecimal("quantity"),

                            rs.getBigDecimal("unit_cost")
                    ));
                }
            }

            calculateTotal();

            detailsLoaded = true;

        } catch (SQLException e) {

            materials.clear();

            showWarning(
                    "Failed to load purchase details: "
                            + e.getMessage()
            );
        }
    }


    // Calculate total purchase cost

    private void calculateTotal() {

        BigDecimal total = BigDecimal.ZERO;

        for (PurchaseMaterial material : materials) {

            total = total.add(material.getTotal());
        }

        totalCostLabel.setText(

                total.setScale(2, RoundingMode.HALF_UP)
                        .toPlainString() + " NIS"
        );
    }


    // Format money columns

    private void formatMoneyColumn(
            TableColumn<PurchaseMaterial, BigDecimal> column) {

        column.setCellFactory(col -> new TableCell<>() {

            @Override
            protected void updateItem(
                    BigDecimal value, boolean empty) {

                super.updateItem(value, empty);

                if (empty || value == null) {

                    setText(null);

                } else {

                    setText(
                            value.setScale(
                                    2, RoundingMode.HALF_UP
                            ).toPlainString()
                    );
                }
            }
        });
    }


    // Print purchase

    @FXML
    private void printPurchase() {

        if (!detailsLoaded || materials.isEmpty()) {

            showWarning("No purchase details available to print.");

            return;
        }

        PrinterJob job = PrinterJob.createPrinterJob();

        if (job == null) {

            showWarning("No printer available.");

            return;
        }

        if (!job.showPrintDialog(
                printArea.getScene().getWindow())) {

            return;
        }

        double oldTableHeight = materialsTable.getPrefHeight();

        Scale scale = null;

        try {

            materialsTable.setPrefHeight(
                    60 + materials.size() * 46
            );

            printArea.applyCss();
            printArea.layout();

            PageLayout pageLayout =
                    job.getJobSettings().getPageLayout();

            double scaleX =
                    pageLayout.getPrintableWidth()
                            / printArea.getBoundsInLocal().getWidth();

            double scaleY =
                    pageLayout.getPrintableHeight()
                            / printArea.getBoundsInLocal().getHeight();

            double factor = Math.min(
                    1.0, Math.min(scaleX, scaleY)
            );

            scale = new Scale(factor, factor);

            printArea.getTransforms().add(scale);

            boolean printed = job.printPage(printArea);

            if (printed) {

                job.endJob();

            } else {

                job.cancelJob();

                showWarning("Printing failed.");
            }

        } finally {

            if (scale != null) {

                printArea.getTransforms().remove(scale);
            }

            materialsTable.setPrefHeight(oldTableHeight);
        }
    }


    // Back to purchases

    @FXML
    private void goBack() {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/Purchases.fxml")
            );

            Scene scene = new Scene(loader.load());

            Stage stage = (Stage) materialsTable
                    .getScene().getWindow();

            stage.setScene(scene);

            stage.setTitle("Sweet Corner - Purchases");

            stage.show();

        } catch (IOException e) {

            e.printStackTrace();

            showWarning("Could not open purchases page.");
        }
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


    // Purchased Material Model

    public static class PurchaseMaterial {

        private final int materialId;

        private final String name;

        private final String unit;

        private final BigDecimal quantity;

        private final BigDecimal unitCost;

        public PurchaseMaterial(
                int materialId,
                String name,
                String unit,
                BigDecimal quantity,
                BigDecimal unitCost) {

            this.materialId = materialId;

            this.name = name;

            this.unit = unit;

            this.quantity = quantity;

            this.unitCost = unitCost;
        }

        public BigDecimal getTotal() {

            return quantity.multiply(unitCost);
        }
    }
}