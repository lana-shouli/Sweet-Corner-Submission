package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class PreparationDashboardController {
    @FXML private Button dashboardNavigationButton, tasksNavigationButton, productionNavigationButton, profileNavigationButton, logoutButton;
    @FXML private Button viewAllTasksButton, openTasksButton, openProductionButton;
    @FXML private Label welcomeLabel, dateLabel, timeLabel, dueTodayCountLabel, readyMonthCountLabel, lowMaterialsCountLabel, stockUnitsLabel;
    @FXML private TableView<RecentTask> recentTasksTable;
    @FXML private TableColumn<RecentTask, Number> orderIdColumn;
    @FXML private TableColumn<RecentTask, String> customerColumn, itemsColumn, dueDateColumn, statusColumn;
    @FXML private BarChart<String, Number> weeklyTasksChart;

    private final ObservableList<RecentTask> recentTasks = FXCollections.observableArrayList();
    private int employeeId;
    private Stage mainStage;
    private Scene dashboardScene;
    private Timeline clock;

    @FXML private void initialize() {
        if (!dashboardNavigationButton.getStyleClass().contains("active")) dashboardNavigationButton.getStyleClass().add("active");
        dashboardNavigationButton.setOnAction(event -> refreshDashboard());
        tasksNavigationButton.setOnAction(event -> openTasks());
        productionNavigationButton.setOnAction(event -> openProduction());
        profileNavigationButton.setOnAction(event -> openProfile());
        logoutButton.setOnAction(event -> logout());
        viewAllTasksButton.setOnAction(event -> openTasks());
        openTasksButton.setOnAction(event -> openTasks());
        openProductionButton.setOnAction(event -> openProduction());

        orderIdColumn.setCellValueFactory(data -> new SimpleIntegerProperty(data.getValue().orderId));
        customerColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().customer));
        itemsColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().items));
        dueDateColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().dueDate));
        statusColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().status));
        statusColumn.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) { setText(null); setGraphic(null); return; }
                Label badge = new Label(status);
                String bg = switch (status) { case "Pending" -> "#FFF0D9"; case "Preparing" -> "#F1E2F2"; case "Ready" -> "#EEF4E2"; default -> "#FCE7EC"; };
                String fg = switch (status) { case "Pending" -> "#8A4B13"; case "Preparing" -> "#713A79"; case "Ready" -> "#49652C"; default -> "#7A1835"; };
                badge.setStyle("-fx-background-color:" + bg + ";-fx-text-fill:" + fg + ";-fx-background-radius:14;-fx-padding:4 9;-fx-font-weight:bold;-fx-font-size:10px;");
                setGraphic(badge); setText(null); setAlignment(Pos.CENTER);
            }
        });
        recentTasksTable.setItems(recentTasks);
        if (!recentTasksTable.getStyleClass().contains("preparation-dashboard-table")) recentTasksTable.getStyleClass().add("preparation-dashboard-table");
        recentTasksTable.setFixedCellSize(42);
        recentTasksTable.setStyle("-fx-fixed-cell-size:42px;");
        recentTasksTable.setRowFactory(table -> {
            TableRow<RecentTask> row = new TableRow<>();
            row.setMinHeight(42); row.setPrefHeight(42); row.setMaxHeight(42);
            return row;
        });
        recentTasksTable.setPlaceholder(new Label("No preparation tasks assigned yet."));
        weeklyTasksChart.setAnimated(false);
        weeklyTasksChart.setLegendVisible(false);
        weeklyTasksChart.setCategoryGap(12);
        updateClock();
        clock = new Timeline(new KeyFrame(Duration.seconds(30), event -> updateClock()));
        clock.setCycleCount(Timeline.INDEFINITE);
        clock.play();
    }

    public void setEmployeeId(int employeeId) {
        this.employeeId = employeeId;
        refreshDashboard();
    }

    private void refreshDashboard() {
        if (employeeId <= 0 || recentTasksTable == null) return;
        String employeeSql = "SELECT first_name FROM employee WHERE employee_id = ?";
        String statsSql = """
                SELECT COUNT(*) FILTER (WHERE required_date = CURRENT_DATE AND status IN ('Pending','Preparing')) AS due_today_count,
                       COUNT(*) FILTER (WHERE status = 'Ready'
                           AND order_date >= CURRENT_DATE - INTERVAL '1 month'
                           AND order_date <= CURRENT_DATE) AS ready_month_count
                FROM orders WHERE preparation_employee_id = (SELECT preparation_employee_id FROM preparation_employee WHERE employee_id = ?)
                """;
        String stockSql = "SELECT COALESCE(SUM(stock_quantity), 0) AS finished_units, (SELECT COUNT(*) FROM raw_material WHERE quantity <= minimum_quantity) AS low_materials FROM product";
        String tasksSql = """
                SELECT o.order_id, c.first_name, c.last_name,
                       STRING_AGG(p.name || ' (' || p.size || ') × ' || oi.ordered_quantity, ', ' ORDER BY p.name) AS items,
                       o.required_date, o.status
                FROM orders o
                JOIN customer c ON c.customer_id = o.customer_id
                JOIN order_item oi ON oi.order_id = o.order_id AND oi.preparation_type = 'Made to Order'
                JOIN product p ON p.product_id = oi.product_id
                WHERE o.preparation_employee_id = (SELECT preparation_employee_id FROM preparation_employee WHERE employee_id = ?) AND o.status IN ('Pending','Preparing','Ready')
                GROUP BY o.order_id, c.first_name, c.last_name, o.required_date, o.status
                ORDER BY o.required_date, o.order_id DESC
                LIMIT 6
                """;
        String chartSql = """
                SELECT days.day::date AS task_day, COUNT(o.order_id) AS order_count
                FROM generate_series(CURRENT_DATE - 6, CURRENT_DATE, INTERVAL '1 day') AS days(day)
                LEFT JOIN orders o ON o.order_date = days.day::date
                     AND o.preparation_employee_id = (SELECT preparation_employee_id FROM preparation_employee WHERE employee_id = ?)
                     AND o.status IN ('Pending','Preparing','Ready')
                GROUP BY days.day ORDER BY days.day
                """;
        try (Connection connection = DatabaseConnection.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(employeeSql)) {
                statement.setInt(1, employeeId);
                try (ResultSet result = statement.executeQuery()) {
                    String firstName = result.next() ? result.getString(1) : null;
                    welcomeLabel.setText("Welcome back, " + (firstName == null || firstName.isBlank() ? "Preparation Employee" : firstName));
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(statsSql)) {
                statement.setInt(1, employeeId);
                try (ResultSet result = statement.executeQuery()) {
                    if (result.next()) {
                        dueTodayCountLabel.setText(String.valueOf(result.getInt("due_today_count")));
                        readyMonthCountLabel.setText(String.valueOf(result.getInt("ready_month_count")));
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(stockSql); ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    stockUnitsLabel.setText(String.valueOf(result.getInt("finished_units")));
                    lowMaterialsCountLabel.setText(String.valueOf(result.getInt("low_materials")));
                }
            }
            recentTasks.clear();
            try (PreparedStatement statement = connection.prepareStatement(tasksSql)) {
                statement.setInt(1, employeeId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        String customer = (result.getString("first_name") + " " + result.getString("last_name")).trim();
                        java.sql.Date due = result.getDate("required_date");
                        recentTasks.add(new RecentTask(result.getInt("order_id"), customer,
                                result.getString("items"), due == null ? "—" : due.toLocalDate().format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)),
                                result.getString("status")));
                    }
                }
            }
            loadWeeklyChart(connection, chartSql);
        } catch (Exception exception) {
            exception.printStackTrace();
            SweetCornerDialogs.show(Alert.AlertType.ERROR, "Dashboard could not be loaded",
                    "Could not load preparation dashboard data. Check the database connection and try again.", mainStage);
        }
    }

    private void loadWeeklyChart(Connection connection, String sql) throws Exception {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        DateTimeFormatter labelFormat = DateTimeFormatter.ofPattern("EEE", Locale.US);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    LocalDate day = result.getDate("task_day").toLocalDate();
                    XYChart.Data<String, Number> point = new XYChart.Data<>(day.format(labelFormat), result.getInt("order_count"));
                    series.getData().add(point);
                }
            }
        }
        weeklyTasksChart.getData().setAll(series);
        for (XYChart.Data<String, Number> point : series.getData()) {
            if (point.getNode() != null) point.getNode().setStyle("-fx-bar-fill:#C45A87;");
            point.nodeProperty().addListener((obs, oldNode, node) -> {
                if (node != null) node.setStyle("-fx-bar-fill:#C45A87;");
            });
        }
    }

    private void updateClock() {
        LocalDateTime now = LocalDateTime.now();
        dateLabel.setText(now.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)));
        timeLabel.setText(now.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US)));
    }

    private void openTasks() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/preparationtasks.fxml"));
            Parent page = loader.load();
            loader.<PreparationTasksController>getController().setEmployeeId(employeeId);
            Stage stage = currentStage();
            stage.setScene(new Scene(page)); stage.setTitle("Sweet Corner - Tasks");
            stopClock();
        } catch (Exception exception) { exception.printStackTrace(); showNavigationError("Tasks"); }
    }

    private void openProduction() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/Stock Production.fxml"));
            Parent page = loader.load();
            loader.<PreparationStockProductionController>getController().setEmployeeId(employeeId);
            Stage stage = currentStage();
            stage.setScene(new Scene(page)); stage.setTitle("Sweet Corner - Production");
            stopClock();
        } catch (Exception exception) { exception.printStackTrace(); showNavigationError("Production"); }
    }

    private void openProfile() {
        try {
            Stage stage = currentStage();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/profilepage.fxml"));
            Parent page = loader.load();
            ProfileController controller = loader.getController();
            dashboardScene = stage.getScene();
            controller.setPreparationNavigation(employeeId, this::returnToDashboard, this::openProduction, this::openTasks, this::logout);
            stage.setScene(new Scene(page)); stage.setTitle("Sweet Corner - Preparation Employee Profile");
            stopClock();
        } catch (Exception exception) { exception.printStackTrace(); showNavigationError("Profile"); }
    }

    private void returnToDashboard() {
        Stage stage = currentStage();
        if (dashboardScene != null) stage.setScene(dashboardScene);
        stage.setTitle("Sweet Corner - Preparation Dashboard");
        if (clock != null) clock.play();
        refreshDashboard();
    }

    private void logout() {
        try {
            Stage stage = currentStage();
            stage.setScene(new Scene(FXMLLoader.load(getClass().getResource("/fxml/loginpagefinal.fxml"))));
            stage.setTitle("Sweet Corner");
            stopClock();
        } catch (Exception exception) { exception.printStackTrace(); showNavigationError("Login"); }
    }

    private void stopClock() { if (clock != null) clock.stop(); }

    private Stage currentStage() {
        if (mainStage != null) return mainStage;
        if (dashboardNavigationButton.getScene() != null && dashboardNavigationButton.getScene().getWindow() instanceof Stage stage) mainStage = stage;
        if (mainStage == null) throw new IllegalStateException("Application window is not available.");
        return mainStage;
    }

    private void showNavigationError(String page) {
        SweetCornerDialogs.show(Alert.AlertType.ERROR, "Page could not be opened", "The " + page + " page could not be opened.", mainStage);
    }

    public static final class RecentTask {
        private final int orderId;
        private final String customer, items, dueDate, status;
        RecentTask(int orderId, String customer, String items, String dueDate, String status) {
            this.orderId = orderId; this.customer = customer; this.items = items; this.dueDate = dueDate; this.status = status;
        }
    }
}
