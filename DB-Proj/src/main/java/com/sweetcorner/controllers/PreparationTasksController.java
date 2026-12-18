package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class PreparationTasksController {
    @FXML private Button dashboardNavigationButton, stockProductionNavigationButton, preparationTasksNavigationButton, profileNavigationButton, logoutButton;
    @FXML private Button allTasksButton, pendingFilterButton, preparingFilterButton, readyFilterButton;
    @FXML private Label pendingCountLabel, preparingCountLabel, readyCountLabel, tableHeadingLabel, taskCountLabel;
    @FXML private TextField searchField;
    @FXML private TableView<TaskRow> tasksTable;
    @FXML private TableColumn<TaskRow, Number> orderIdColumn;
    @FXML private TableColumn<TaskRow, String> customerColumn, itemsColumn, dueDateColumn, statusColumn;
    @FXML private TableColumn<TaskRow, Void> actionColumn;

    private final ObservableList<TaskRow> rows = FXCollections.observableArrayList();
    private FilteredList<TaskRow> filteredRows;
    private int employeeId;
    private String selectedStatus = "All";
    private Stage mainStage;
    private Scene preparationTasksScene;

    @FXML private void initialize() {
        dashboardNavigationButton.setOnAction(event -> openDashboard());
        stockProductionNavigationButton.setOnAction(event -> openStockProduction());
        preparationTasksNavigationButton.setOnAction(event -> { setActiveNavigation(preparationTasksNavigationButton); loadTasks(); });
        profileNavigationButton.setOnAction(event -> openProfile());
        logoutButton.setOnAction(event -> logout());

        orderIdColumn.setCellValueFactory(value -> new SimpleIntegerProperty(value.getValue().orderId));
        customerColumn.setCellValueFactory(value -> new SimpleStringProperty(value.getValue().customer));
        itemsColumn.setCellValueFactory(value -> new SimpleStringProperty(value.getValue().items));
        dueDateColumn.setCellValueFactory(value -> new SimpleStringProperty(value.getValue().dueDate));
        statusColumn.setCellValueFactory(value -> new SimpleStringProperty(value.getValue().status));
        statusColumn.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) { setText(null); setGraphic(null); return; }
                Label badge = new Label(value);
                String bg = switch (value) { case "Pending" -> "#FFF0D9"; case "Preparing" -> "#F1E2F2"; case "Ready" -> "#EEF4E2"; default -> "#FCE7EC"; };
                String fg = switch (value) { case "Pending" -> "#8A4B13"; case "Preparing" -> "#713A79"; case "Ready" -> "#49652C"; default -> "#7A1835"; };
                badge.setStyle("-fx-background-color:" + bg + ";-fx-text-fill:" + fg + ";-fx-background-radius:14;-fx-padding:5 12;-fx-font-weight:bold;-fx-font-size:11px;");
                setGraphic(badge); setText(null); setAlignment(Pos.CENTER);
            }
        });
        actionColumn.setCellFactory(column -> new TableCell<>() {
            private final Button action = new Button();
            @Override protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getIndex() < 0 || getIndex() >= getTableView().getItems().size()) { setGraphic(null); return; }
                TaskRow row = getTableView().getItems().get(getIndex());
                String label = switch (row.status) { case "Pending" -> "▶  Start"; case "Preparing" -> "✓  Mark Ready"; default -> "View"; };
                action.setText(label);
                action.setMinWidth(108);
                action.setMinHeight(24);
                action.setPrefHeight(24);
                action.setMaxHeight(24);
                action.setMaxWidth(Double.MAX_VALUE);
                action.getStyleClass().remove("task-action-view");
                if (!action.getStyleClass().contains("task-action-button")) action.getStyleClass().add("task-action-button");
                if (row.status.equals("Ready")) action.getStyleClass().add("task-action-view");
                action.setOnAction(event -> { if (row.status.equals("Pending")) startOrder(row); else if (row.status.equals("Preparing")) updateStatus(row, "Ready"); else showTask(row); });
                setGraphic(action); setAlignment(Pos.CENTER);
            }
        });

        filteredRows = new FilteredList<>(rows, row -> true);
        if (!tasksTable.getStyleClass().contains("task-table")) tasksTable.getStyleClass().add("task-table");
        tasksTable.setFixedCellSize(54);
        tasksTable.setStyle("-fx-fixed-cell-size:54px;");
        tasksTable.setRowFactory(table -> {
            TableRow<TaskRow> row = new TableRow<>();
            row.setMinHeight(54);
            row.setPrefHeight(54);
            row.setMaxHeight(54);
            return row;
        });
        tasksTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tasksTable.setItems(filteredRows);
        tasksTable.setPlaceholder(new Label("No assigned preparation tasks."));
        searchField.textProperty().addListener((obs, old, value) -> applyFilter());
        allTasksButton.setOnAction(event -> selectFilter("All"));
        pendingFilterButton.setOnAction(event -> selectFilter("Pending"));
        preparingFilterButton.setOnAction(event -> selectFilter("Preparing"));
        readyFilterButton.setOnAction(event -> selectFilter("Ready"));
        setActiveNavigation(preparationTasksNavigationButton);
        selectFilter("All");
    }

    public void setEmployeeId(int employeeId) { this.employeeId = employeeId; loadTasks(); }

    private void loadTasks() {
        if (employeeId <= 0 || tasksTable == null) return;
        String sql = """
                SELECT o.order_id,
                       TRIM(c.first_name || ' ' || c.last_name) AS customer_name,
                       STRING_AGG(p.name || ' (' || p.size || ') × ' || oi.ordered_quantity, ', ' ORDER BY p.name) AS items,
                       o.required_date,
                       o.status
                FROM orders o
                JOIN customer c ON c.customer_id = o.customer_id
                JOIN order_item oi ON oi.order_id = o.order_id AND oi.preparation_type = 'Made to Order'
                JOIN product p ON p.product_id = oi.product_id
                WHERE o.preparation_employee_id = (SELECT preparation_employee_id FROM preparation_employee WHERE employee_id = ?)
                  AND o.status IN ('Pending', 'Preparing', 'Ready')
                GROUP BY o.order_id, c.first_name, c.last_name, o.required_date, o.status
                ORDER BY o.required_date, o.order_id DESC
                """;
        String countSql = "SELECT status, COUNT(*) FROM orders WHERE preparation_employee_id = (SELECT preparation_employee_id FROM preparation_employee WHERE employee_id = ?) AND status IN ('Pending','Preparing','Ready') GROUP BY status";
        ObservableList<TaskRow> loaded = FXCollections.observableArrayList();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    LocalDate due = result.getDate("required_date").toLocalDate();
                    loaded.add(new TaskRow(result.getInt("order_id"), result.getString("customer_name"), result.getString("items"), due.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)), result.getString("status")));
                }
            }
            try (PreparedStatement counts = connection.prepareStatement(countSql)) {
                counts.setInt(1, employeeId);
                try (ResultSet result = counts.executeQuery()) {
                    int pending = 0, preparing = 0, ready = 0;
                    while (result.next()) switch (result.getString(1)) {
                        case "Pending" -> pending = result.getInt(2);
                        case "Preparing" -> preparing = result.getInt(2);
                        case "Ready" -> ready = result.getInt(2);
                    }
                    pendingCountLabel.setText(String.valueOf(pending));
                    preparingCountLabel.setText(String.valueOf(preparing));
                    readyCountLabel.setText(String.valueOf(ready));
                }
            }
            rows.setAll(loaded);
            applyFilter();
        } catch (Exception exception) {
            exception.printStackTrace();
            showError("Could not load your preparation tasks.");
        }
    }

    private void startOrder(TaskRow row) {
        String lockOrderSql = "SELECT order_id FROM orders WHERE order_id = ? AND preparation_employee_id = (SELECT preparation_employee_id FROM preparation_employee WHERE employee_id = ?) AND status = 'Pending' FOR UPDATE";
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement lockOrder = connection.prepareStatement(lockOrderSql)) {
                    lockOrder.setInt(1, row.orderId);
                    lockOrder.setInt(2, employeeId);
                    try (ResultSet result = lockOrder.executeQuery()) {
                        if (!result.next()) {
                            connection.rollback();
                            showInformation("This task has already been updated.");
                            return;
                        }
                    }
                }

                List<String> productsWithoutRecipe = findProductsWithoutRecipe(connection, row.orderId);
                if (!productsWithoutRecipe.isEmpty()) {
                    connection.rollback();
                    showStartWarning("Cannot start this order because these Made to Order products have no recipe ingredients:\n\n"
                            + String.join("\n", productsWithoutRecipe));
                    return;
                }

                List<RawMaterialRequirement> requirements = loadMaterialRequirements(connection, row.orderId);
                List<RawMaterialRequirement> lockedRequirements = new ArrayList<>();
                List<String> shortages = new ArrayList<>();
                for (RawMaterialRequirement requirement : requirements) {
                    BigDecimal available = lockMaterialQuantity(connection, requirement.materialId());
                    if (available == null) {
                        shortages.add(requirement.name() + " (material record is unavailable)");
                    } else if (available.compareTo(requirement.required()) < 0) {
                        shortages.add(requirement.name() + " (needed: " + format(requirement.required()) + " "
                                + requirement.unit() + ", available: " + format(available) + " "
                                + requirement.unit() + ")");
                    } else {
                        lockedRequirements.add(new RawMaterialRequirement(requirement.materialId(), requirement.name(),
                                requirement.unit(), requirement.required()));
                    }
                }

                if (!shortages.isEmpty()) {
                    connection.rollback();
                    String message = "Cannot start this order yet. Some raw materials are still insufficient. "
                            + "The order was accepted because its required date is at least 3 days after the order date, "
                            + "allowing time to purchase the materials. Please complete the purchase before starting:\n\n"
                            + String.join("\n", shortages);
                    showStartWarning(message);
                    return;
                }

                String deductSql = "UPDATE raw_material SET quantity = quantity - ? WHERE material_id = ? AND quantity >= ?";
                try (PreparedStatement deduct = connection.prepareStatement(deductSql)) {
                    for (RawMaterialRequirement requirement : lockedRequirements) {
                        deduct.setBigDecimal(1, requirement.required());
                        deduct.setInt(2, requirement.materialId());
                        deduct.setBigDecimal(3, requirement.required());
                        if (deduct.executeUpdate() != 1) {
                            throw new SQLException("Raw material stock changed while the order was starting. Refresh and try again.");
                        }
                    }
                }

                String updateOrderSql = "UPDATE orders SET status = 'Preparing' WHERE order_id = ? AND preparation_employee_id = (SELECT preparation_employee_id FROM preparation_employee WHERE employee_id = ?) AND status = 'Pending'";
                try (PreparedStatement updateOrder = connection.prepareStatement(updateOrderSql)) {
                    updateOrder.setInt(1, row.orderId);
                    updateOrder.setInt(2, employeeId);
                    if (updateOrder.executeUpdate() != 1) {
                        throw new SQLException("This task has already been updated.");
                    }
                }

                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
            loadTasks();
        } catch (SQLException exception) {
            exception.printStackTrace();
            showStartError(exception.getMessage() == null ? "Could not start this task and deduct its raw materials." : exception.getMessage());
        }
    }

    private List<String> findProductsWithoutRecipe(Connection connection, int orderId) throws SQLException {
        String sql = """
                SELECT DISTINCT p.name, p.size
                FROM order_item oi
                JOIN product p ON p.product_id = oi.product_id
                LEFT JOIN product_recipe pr ON pr.product_id = oi.product_id
                LEFT JOIN recipe_detail rd ON rd.recipe_id = pr.recipe_id
                WHERE oi.order_id = ?
                  AND oi.preparation_type = 'Made to Order'
                  AND (pr.product_id IS NULL OR rd.recipe_id IS NULL)
                ORDER BY p.name, p.size
                """;
        List<String> missing = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, orderId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) missing.add(result.getString("name") + " (" + result.getString("size") + ")");
            }
        }
        return missing;
    }

    private List<RawMaterialRequirement> loadMaterialRequirements(Connection connection, int orderId) throws SQLException {
        String sql = """
                SELECT rm.material_id, rm.name, rm.unit,
                       SUM(rd.required_quantity * oi.ordered_quantity) AS required_quantity
                FROM order_item oi
                JOIN product_recipe pr ON pr.product_id = oi.product_id
                JOIN recipe_detail rd ON rd.recipe_id = pr.recipe_id
                JOIN raw_material rm ON rm.material_id = rd.material_id
                WHERE oi.order_id = ?
                  AND oi.preparation_type = 'Made to Order'
                GROUP BY rm.material_id, rm.name, rm.unit
                ORDER BY rm.material_id
                """;
        List<RawMaterialRequirement> requirements = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, orderId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) requirements.add(new RawMaterialRequirement(result.getInt("material_id"),
                        result.getString("name"), result.getString("unit"), result.getBigDecimal("required_quantity")));
            }
        }
        return requirements;
    }

    private BigDecimal lockMaterialQuantity(Connection connection, int materialId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT quantity FROM raw_material WHERE material_id = ? FOR UPDATE")) {
            statement.setInt(1, materialId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getBigDecimal("quantity") : null;
            }
        }
    }

    private void updateStatus(TaskRow row, String newStatus) {
        String sql = "UPDATE orders SET status = ? WHERE order_id = ? AND preparation_employee_id = (SELECT preparation_employee_id FROM preparation_employee WHERE employee_id = ?) AND status = ?";
        try (Connection connection = DatabaseConnection.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newStatus); statement.setInt(2, row.orderId); statement.setInt(3, employeeId); statement.setString(4, row.status);
            if (statement.executeUpdate() == 1) loadTasks(); else showInformation("This task has already been updated.");
        } catch (SQLException exception) {
            exception.printStackTrace(); showError("Could not update this task.");
        }
    }

    private String format(BigDecimal value) { return value == null ? "0" : value.stripTrailingZeros().toPlainString(); }

    private void showStartWarning(String message) {
        SweetCornerDialogs.show(Alert.AlertType.WARNING, "Cannot Start Order", message, owner());
    }

    private void showStartError(String message) {
        SweetCornerDialogs.show(Alert.AlertType.ERROR, "Could Not Start Order", message, owner());
    }

    private void showTask(TaskRow row) {
        SweetCornerDialogs.show(Alert.AlertType.INFORMATION, "Order #" + row.orderId,
                "Customer: " + row.customer + "\nItems: " + row.items + "\nRequired date: " + row.dueDate + "\nStatus: " + row.status, owner());
    }

    private void selectFilter(String status) {
        selectedStatus = status;
        allTasksButton.getStyleClass().remove("selected"); pendingFilterButton.getStyleClass().remove("selected"); preparingFilterButton.getStyleClass().remove("selected"); readyFilterButton.getStyleClass().remove("selected");
        Button active = switch (status) { case "Pending" -> pendingFilterButton; case "Preparing" -> preparingFilterButton; case "Ready" -> readyFilterButton; default -> allTasksButton; };
        if (!active.getStyleClass().contains("selected")) active.getStyleClass().add("selected");
        tableHeadingLabel.setText(status.equals("All") ? "All Tasks" : status + " Tasks");
        applyFilter();
    }

    private void applyFilter() {
        if (filteredRows == null) return;
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        filteredRows.setPredicate(row -> (selectedStatus.equals("All") || row.status.equals(selectedStatus))
                && (query.isEmpty() || String.valueOf(row.orderId).contains(query) || row.customer.toLowerCase(Locale.ROOT).contains(query)));
        taskCountLabel.setText(filteredRows.size() + (filteredRows.size() == 1 ? " task" : " tasks"));
    }

    private void openPreparationTasks() {
        setActiveNavigation(preparationTasksNavigationButton);
        if (preparationTasksScene != null) {
            mainStage = owner();
            if (mainStage != null) mainStage.setScene(preparationTasksScene);
            else return;
            mainStage.setTitle("Sweet Corner - Tasks");
        }
        loadTasks();
    }
    private void openDashboard() {
        try {
            mainStage = owner();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/preparation_dashboard.fxml"));
            Parent page = loader.load();
            loader.<PreparationDashboardController>getController().setEmployeeId(employeeId);
            mainStage.setScene(new Scene(page));
            mainStage.setTitle("Sweet Corner - Preparation Dashboard");
        } catch (Exception exception) { exception.printStackTrace(); showError("The preparation dashboard could not be opened."); }
    }

    private void openStockProduction() {
        try {
            mainStage = owner();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/Stock Production.fxml")); Parent page = loader.load();
            PreparationStockProductionController controller = loader.getController(); controller.setEmployeeId(employeeId);
            mainStage.setScene(new Scene(page)); mainStage.setTitle("Sweet Corner - Production");
        } catch (Exception exception) { exception.printStackTrace(); showError("Production page could not be opened."); }
    }
    private void openProfile() {
        try {
            mainStage = owner(); preparationTasksScene = mainStage.getScene();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/profilepage.fxml")); Parent page = loader.load();
            ProfileController controller = loader.getController(); controller.setPreparationNavigation(employeeId, this::openDashboard, this::openStockProduction, this::openPreparationTasks, this::logout);
            mainStage.setScene(new Scene(page)); mainStage.setTitle("Sweet Corner - Preparation Employee Profile");
        } catch (Exception exception) { exception.printStackTrace(); showError("The preparation employee profile page could not be opened."); }
    }
    private void logout() {
        try { mainStage = owner(); mainStage.setScene(new Scene(FXMLLoader.load(getClass().getResource("/fxml/loginpagefinal.fxml")))); mainStage.setTitle("Sweet Corner"); }
        catch (Exception exception) { exception.printStackTrace(); showError("The login page could not be opened."); }
    }
    private Stage owner() {
        if (mainStage != null) return mainStage;
        if (tasksTable != null && tasksTable.getScene() != null && tasksTable.getScene().getWindow() instanceof Stage stage) {
            mainStage = stage;
        }
        return mainStage;
    }
    private void setActiveNavigation(Button active) {
        for (Button button : new Button[]{dashboardNavigationButton, stockProductionNavigationButton, preparationTasksNavigationButton, profileNavigationButton}) {
            button.getStyleClass().remove("active");
            if (button == active && !button.getStyleClass().contains("active")) button.getStyleClass().add("active");
        }
    }
    private void showError(String message) { SweetCornerDialogs.show(Alert.AlertType.ERROR, "Tasks could not be loaded", message, tasksTable.getScene() == null ? null : owner()); }
    private void showInformation(String message) { SweetCornerDialogs.show(Alert.AlertType.INFORMATION, "Preparation Tasks", message, owner()); }

    private record RawMaterialRequirement(int materialId, String name, String unit, BigDecimal required) { }

    public static final class TaskRow {
        private final int orderId; private final String customer, items, dueDate, status;
        TaskRow(int orderId, String customer, String items, String dueDate, String status) { this.orderId = orderId; this.customer = customer; this.items = items; this.dueDate = dueDate; this.status = status; }
    }
}
