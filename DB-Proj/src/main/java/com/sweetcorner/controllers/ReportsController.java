package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.NavigationManager;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.AnchorPane;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperExportManager;
import javafx.stage.FileChooser;
import java.nio.file.Files;
import java.util.Locale;
import net.sf.jasperreports.engine.export.JRPrintServiceExporter;
import net.sf.jasperreports.engine.type.OrientationEnum;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimplePrintServiceExporterConfiguration;
import javax.print.PrintServiceLookup;
import javax.print.attribute.HashPrintRequestAttributeSet;
import javax.print.attribute.standard.MediaSizeName;
import javax.print.attribute.standard.OrientationRequested;

import java.io.InputStream;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class ReportsController {
    @FXML private AnchorPane reportPage;
    @FXML private ToggleGroup reportChoices;
    @FXML private ToggleButton salesOption;
    @FXML private ToggleButton inventoryOption;
    @FXML private ToggleButton purchasesOption;
    @FXML private ToggleButton productionOption;
    @FXML private ToggleButton loyaltyOption;
    @FXML private DatePicker fromDatePicker;
    @FXML private DatePicker toDatePicker;
    @FXML private Label reportNote;
    private LocalDate previousFrom;
    private LocalDate previousTo;

    @FXML
    public void initialize() {
        fromDatePicker.setValue(LocalDate.now().withDayOfMonth(1));
        toDatePicker.setValue(LocalDate.now());
        reportChoices.selectedToggleProperty().addListener((obs, old, selected) -> {
            if (selected == null && old != null) {
                reportChoices.selectToggle(old);
            } else {
                updateDateRange(old, selected);
                updateSelection();
            }
        });
        updateSelection();
    }

    private void updateDateRange(Toggle old, Toggle selected) {
        if (selected == productionOption && old != productionOption) {
            previousFrom = fromDatePicker.getValue();
            previousTo = toDatePicker.getValue();
            fromDatePicker.setValue(LocalDate.now());
            toDatePicker.setValue(LocalDate.now().plusDays(7));
        } else if (old == productionOption && selected != productionOption) {
            fromDatePicker.setValue(previousFrom);
            toDatePicker.setValue(previousTo);
        }
    }
    private void updateSelection() {
        var selected = reportChoices.getSelectedToggle();
        boolean snapshot = selected == inventoryOption || selected == loyaltyOption;
        fromDatePicker.setDisable(snapshot);
        toDatePicker.setDisable(snapshot);
        reportNote.setText(selected == inventoryOption ? "Current product and raw material stock. Dates do not apply."
                : selected == loyaltyOption ? "Current loyalty eligibility and discount usage. Dates do not apply."
                : selected == productionOption ? "Pending made-to-order items by required date."
                : selected == purchasesOption ? "Purchases within the selected dates."
                : "Completed sales within the selected dates.");
    }

    @FXML
    private void printReport() {
        try {
            JasperPrint report = createReport();
            if (report != null) printWithPageSettings(report);
        } catch (Exception e) {
            e.printStackTrace();
            showMessage(Alert.AlertType.ERROR, "Could not print the report: " + e.getMessage());
        }
    }

    @FXML
    private void saveReportAsPdf() {
        var selected = reportChoices.getSelectedToggle();
        String name = selected == inventoryOption ? "InventoryReport"
                : selected == purchasesOption ? "PurchasesReport"
                : selected == productionOption ? "ProductionPlanning"
                : selected == loyaltyOption ? "CustomerLoyalty" : "SalesReport";
        var chooser = new FileChooser();
        chooser.setTitle("Save report as PDF");
        chooser.setInitialFileName(name + ".pdf");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF files", "*.pdf"));
        var file = chooser.showSaveDialog(reportPage.getScene().getWindow());
        if (file == null) return;
        var path = file.toPath();
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            path = path.resolveSibling(file.getName() + ".pdf");
        }
        try {
            JasperPrint report = createReport();
            if (report == null) return;
            byte[] pdf = JasperExportManager.exportReportToPdf(report);
            Files.write(path, pdf);
            showMessage(Alert.AlertType.INFORMATION, "PDF saved successfully.");
        } catch (Exception e) {
            e.printStackTrace();
            showMessage(Alert.AlertType.ERROR, "Could not save the PDF: " + e.getMessage());
        }
    }

    private JasperPrint createReport() throws Exception {
        var selected = reportChoices.getSelectedToggle();
        boolean snapshot = selected == inventoryOption || selected == loyaltyOption;
        LocalDate from = fromDatePicker.getValue();
        LocalDate to = toDatePicker.getValue();
        if (!snapshot && (from == null || to == null || from.isAfter(to))) {
            showMessage(Alert.AlertType.WARNING, "Select a valid date range.");
            return null;
        }
        String template = selected == inventoryOption ? "InventoryReport_BrandedFinal"
                : selected == purchasesOption ? "PurchasesReport_BrandedFinal"
                : selected == productionOption ? "ProductionPlanningReport"
                : selected == loyaltyOption ? "CustomerLoyaltyReport" : "SalesReport_BrandedFinal";
        try (InputStream source = getClass().getResourceAsStream("/reports/" + template + ".jrxml")) {
            if (source == null) throw new IllegalStateException("Report template was not found.");
            var compiled = JasperCompileManager.compileReport(source);
            Map<String, Object> parameters = new HashMap<>();
            if (!snapshot) {
                parameters.put("START_DATE", java.sql.Date.valueOf(from));
                parameters.put("END_DATE", java.sql.Date.valueOf(to));
            }
            try (Connection connection = DatabaseConnection.getConnection()) {
                return JasperFillManager.fillReport(compiled, parameters, connection);
            }
        }
    }
    private void printWithPageSettings(JasperPrint report) throws net.sf.jasperreports.engine.JRException {
        var attributes = new HashPrintRequestAttributeSet();
        attributes.add(MediaSizeName.ISO_A4);
        attributes.add(report.getOrientation() == OrientationEnum.LANDSCAPE
                ? OrientationRequested.LANDSCAPE : OrientationRequested.PORTRAIT);

        var configuration = new SimplePrintServiceExporterConfiguration();
        configuration.setPrintRequestAttributeSet(attributes);
        configuration.setDisplayPageDialog(false);
        configuration.setDisplayPrintDialog(true);

        var defaultPrinter = PrintServiceLookup.lookupDefaultPrintService();
        if (defaultPrinter != null) configuration.setPrintService(defaultPrinter);

        var exporter = new JRPrintServiceExporter();
        exporter.setExporterInput(new SimpleExporterInput(report));
        exporter.setConfiguration(configuration);
        exporter.exportReport();
    }
    private void showMessage(Alert.AlertType type, String message) {
        Alert alert = new Alert(type);
        alert.setTitle("Sweet Corner");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
    // Navigation

    @FXML
    private void openDashboard() {
        NavigationManager.navigate(reportPage,
                "dashboard.fxml", "Dashboard");
    }

    @FXML
    private void openOrders() {
        NavigationManager.navigate(reportPage,
                "orders.fxml", "Orders");
    }

    @FXML
    private void openCustomers() {
        NavigationManager.navigate(reportPage,
                "Customers.fxml", "Customers");
    }

    @FXML
    private void openProducts() {
        NavigationManager.navigate(reportPage,
                "Products.fxml", "Products");
    }

    @FXML
    private void openEmployees() {
        NavigationManager.navigate(reportPage,
                "Employees.fxml", "Employees");
    }

    @FXML
    private void openSuppliers() {
        NavigationManager.navigate(reportPage,
                "Suppliers.fxml", "Suppliers");
    }

    @FXML
    private void openRawMaterials() {
        NavigationManager.navigate(reportPage,
                "RawMaterials.fxml", "Raw Materials");
    }

    @FXML
    private void openPurchases() {
        NavigationManager.navigate(reportPage,
                "Purchases.fxml", "Purchases");
    }

    @FXML
    private void openReports() {
        NavigationManager.navigate(reportPage,
                "Reports.fxml", "Reports");
    }

    @FXML
    private void openProfile() {
        NavigationManager.navigate(reportPage,
                "profilepage.fxml", "My Profile");
    }

    @FXML
    private void logout() {
        NavigationManager.logout(reportPage);
    }
}
