package com.sweetcorner;

import javafx.scene.control.Alert;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;

import java.io.InputStream;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Map;

public final class CustomerInvoicePdf {
    private CustomerInvoicePdf() {}

    public static JasperPrint create(int orderId, Integer cashierEmployeeId) throws Exception {
        try (var connection = DatabaseConnection.getConnection();
             InputStream template = CustomerInvoicePdf.class.getResourceAsStream("/reports/CustomerInvoice.jrxml")) {
            if (template == null) throw new IllegalStateException("Invoice template not found.");
            if (cashierEmployeeId != null) {
                try (var check = connection.prepareStatement("""
                        SELECT 1 FROM orders o JOIN cashier c ON c.cashier_id = o.cashier_id
                        WHERE o.order_id = ? AND c.employee_id = ?
                        """)) {
                    check.setInt(1, orderId);
                    check.setInt(2, cashierEmployeeId);
                    try (var result = check.executeQuery()) {
                        if (!result.next()) throw new IllegalArgumentException("Order is not assigned to this cashier.");
                    }
                }
            }
            var compiled = JasperCompileManager.compileReport(template);
            JasperPrint report = JasperFillManager.fillReport(compiled, new java.util.HashMap<>(Map.of("ORDER_ID", orderId)), connection);
            if (report.getPages().isEmpty()) throw new IllegalStateException("No invoice items found.");
            return report;
        }
    }

    public static void save(Window owner, int orderId, Integer cashierEmployeeId) {
        var chooser = new FileChooser();
        chooser.setTitle("Save customer invoice as PDF");
        chooser.setInitialFileName("CustomerInvoice-" + orderId + ".pdf");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF files", "*.pdf"));
        var file = chooser.showSaveDialog(owner);
        if (file == null) return;
        var path = file.toPath();
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            path = path.resolveSibling(file.getName() + ".pdf");
        }
        try {
            byte[] pdf = JasperExportManager.exportReportToPdf(create(orderId, cashierEmployeeId));
            Files.write(path, pdf);
            message(Alert.AlertType.INFORMATION, "Invoice PDF saved successfully.");
        } catch (Exception e) {
            e.printStackTrace();
            message(Alert.AlertType.ERROR, "Could not save the invoice: " + e.getMessage());
        }
    }

    private static void message(Alert.AlertType type, String text) {
        var alert = new Alert(type);
        alert.setTitle("Sweet Corner");
        alert.setHeaderText(null);
        alert.setContentText(text);
        alert.showAndWait();
    }
}
