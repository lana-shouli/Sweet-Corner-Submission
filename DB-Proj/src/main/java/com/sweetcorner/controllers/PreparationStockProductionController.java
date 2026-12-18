package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.Parent;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PreparationStockProductionController {
    @FXML private ComboBox<ProductOption> productComboBox;
    @FXML private Spinner<Integer> quantitySpinner;
    @FXML private Label welcomeLabel, todayLabel;
    @FXML private Label finishedUnitsLabel, productsInStockLabel, lowMaterialsLabel, currentStockLabel, recipeStatusLabel;
    @FXML private Button recordProductionButton, logoutButton;
    @FXML private Button dashboardNavigationButton, stockProductionNavigationButton;
    @FXML private Button preparationTasksNavigationButton, profileNavigationButton;
    @FXML private TableView<MaterialRequirement> materialsTable;
    @FXML private TableColumn<MaterialRequirement, String> materialNameColumn, requiredColumn, availableColumn, unitColumn, availabilityColumn;
    @FXML private TableView<StockRow> finishedStockTable;
    @FXML private TableColumn<StockRow, String> stockProductColumn, stockSizeColumn, stockQuantityColumn;

    private final ObservableList<ProductOption> products = FXCollections.observableArrayList();
    private final ObservableList<MaterialRequirement> materialRows = FXCollections.observableArrayList();
    private final ObservableList<StockRow> stockRows = FXCollections.observableArrayList();
    private int employeeId;
    private Stage mainStage;
    private Scene stockProductionScene;

    @FXML
    private void initialize() {
        todayLabel.setText(LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)));
        welcomeLabel.setText("Plan and record finished products");
        quantitySpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 999, 1));
        quantitySpinner.setEditable(true);
        productComboBox.setItems(products);
        materialsTable.setItems(materialRows);
        finishedStockTable.setItems(stockRows);
        materialsTable.getStyleClass().add("sweet-table");
        finishedStockTable.getStyleClass().add("sweet-table");
        materialsTable.setFixedCellSize(27);
        finishedStockTable.setFixedCellSize(27);

        materialNameColumn.setCellValueFactory(new PropertyValueFactory<>("materialName"));
        requiredColumn.setCellValueFactory(new PropertyValueFactory<>("required"));
        availableColumn.setCellValueFactory(new PropertyValueFactory<>("available"));
        unitColumn.setCellValueFactory(new PropertyValueFactory<>("unit"));
        availabilityColumn.setCellValueFactory(new PropertyValueFactory<>("availability"));
        availabilityColumn.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) { setText(null); setGraphic(null); setStyle(""); return; }
                boolean enough = "Available".equals(value);
                Label badge = new Label(value);
                badge.setAlignment(Pos.CENTER);
                badge.setStyle("-fx-padding:4 9;-fx-background-radius:12;-fx-font-size:10px;-fx-font-weight:bold;-fx-text-fill:"
                        + (enough ? "#49652C" : "#A42E49") + ";-fx-background-color:" + (enough ? "#E6F0D8" : "#FCE7EC") + ";");
                setText(null);
                setGraphic(badge);
                setAlignment(Pos.CENTER);
                setStyle("-fx-background-color:transparent;");
            }
        });
        stockProductColumn.setCellValueFactory(new PropertyValueFactory<>("productName"));
        stockSizeColumn.setCellValueFactory(new PropertyValueFactory<>("size"));
        stockQuantityColumn.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        materialsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        finishedStockTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        materialsTable.setPlaceholder(new Label("Select a product to see recipe requirements."));
        finishedStockTable.setPlaceholder(new Label("No finished products are listed."));

        productComboBox.setOnAction(event -> refreshMaterialRequirements());
        quantitySpinner.valueProperty().addListener((observable, oldValue, newValue) -> refreshMaterialRequirements());
        quantitySpinner.getEditor().textProperty().addListener((observable, oldValue, newValue) -> {
            try {
                int quantity = Integer.parseInt(newValue.trim());
                if (quantity >= 1 && quantity <= 999 && quantity != quantitySpinner.getValue()) quantitySpinner.getValueFactory().setValue(quantity);
            } catch (RuntimeException ignored) { /* Keep the last valid batch size while editing. */ }
        });
        recordProductionButton.setOnAction(event -> recordProduction());
        dashboardNavigationButton.setOnAction(event -> openPreparationDashboard());
        stockProductionNavigationButton.setOnAction(event -> { setActiveNavigation(stockProductionNavigationButton); refreshAll(); });
        preparationTasksNavigationButton.setOnAction(event -> openPreparationTasks());
        profileNavigationButton.setOnAction(event -> openProfile());
        logoutButton.setOnAction(event -> logout());
        setActiveNavigation(stockProductionNavigationButton);
        recordProductionButton.setDisable(true);
        refreshAll();
    }

    public void setEmployeeId(int employeeId) {
        this.employeeId = employeeId;
    }

    private void openPreparationDashboard() {
        try {
            mainStage = currentStage();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/preparation_dashboard.fxml"));
            Parent page = loader.load();
            loader.<PreparationDashboardController>getController().setEmployeeId(employeeId);
            mainStage.setScene(new Scene(page));
            mainStage.setTitle("Sweet Corner - Preparation Dashboard");
        } catch (Exception exception) {
            exception.printStackTrace();
            showMessage(Alert.AlertType.ERROR, "Dashboard unavailable", "The preparation dashboard could not be opened.");
        }
    }

    private void openProfile() {
        if (employeeId <= 0) {
            showMessage(Alert.AlertType.ERROR, "Profile unavailable", "Please sign in again to open your profile.");
            return;
        }
        try {
            mainStage = currentStage();
            if (mainStage == null) throw new IllegalStateException("The application window is not available.");
            stockProductionScene = mainStage.getScene();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/profilepage.fxml"));
            Parent page = loader.load();
            ProfileController controller = loader.getController();
            controller.setPreparationNavigation(employeeId, this::openPreparationDashboard, this::returnToProduction, this::openPreparationTasks, this::logout);
            mainStage.setScene(new Scene(page));
            mainStage.setTitle("Sweet Corner - Preparation Employee Profile");
        } catch (Exception exception) {
            exception.printStackTrace();
            showMessage(Alert.AlertType.ERROR, "Profile could not be opened", "The preparation employee profile page could not be opened.");
        }
    }

    private void openPreparationTasks() {
        try {
            mainStage = currentStage();
            if (mainStage == null) throw new IllegalStateException("The application window is not available.");
            if (mainStage.getScene() == preparationTasksNavigationButton.getScene()) {
                stockProductionScene = mainStage.getScene();
            }
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/preparationtasks.fxml"));
            Parent page = loader.load();
            PreparationTasksController controller = loader.getController();
            controller.setEmployeeId(employeeId);
            mainStage.setScene(new Scene(page));
            mainStage.setTitle("Sweet Corner - Preparation Tasks");
        } catch (Exception exception) {
            exception.printStackTrace();
            showMessage(Alert.AlertType.ERROR, "Preparation Tasks unavailable", "The preparation tasks page could not be opened.");
        }
    }

    private void setActiveNavigation(Button active) {
        for (Button button : new Button[]{dashboardNavigationButton, stockProductionNavigationButton, preparationTasksNavigationButton, profileNavigationButton}) {
            button.setStyle("");
        }
        active.setStyle("-fx-background-color:#C45A87;-fx-background-radius:8;-fx-text-fill:white;-fx-font-size:14px;-fx-font-weight:bold;-fx-alignment:CENTER_LEFT;-fx-padding:0 10 0 20;-fx-graphic-text-gap:12;");
    }

    private void returnToProduction() {
        if (mainStage != null && stockProductionScene != null) {
            mainStage.setScene(stockProductionScene);
            mainStage.setTitle("Sweet Corner - Stock Production");
            setActiveNavigation(stockProductionNavigationButton);
            refreshAll();
        }
    }

    private void refreshAll() {
        loadProducts();
        refreshMaterialRequirements();
        refreshStats();
        loadFinishedStock();
    }

    private void loadProducts() {
        ProductOption selected = productComboBox.getValue();
        Integer selectedId = selected == null ? null : selected.productId();
        products.clear();
        String sql = "SELECT p.product_id, p.name, p.size, p.stock_quantity FROM product p JOIN product_recipe pr ON pr.product_id=p.product_id ORDER BY p.name,p.size";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) products.add(new ProductOption(result.getInt("product_id"), result.getString("name"), result.getString("size"), result.getInt("stock_quantity")));
        } catch (SQLException exception) {
            exception.printStackTrace();
            showMessage(Alert.AlertType.ERROR, "Products could not be loaded", "Check the database connection and try again.");
        }
        if (selectedId != null) products.stream().filter(product -> product.productId() == selectedId).findFirst().ifPresent(productComboBox::setValue);
        if (productComboBox.getValue() == null && !products.isEmpty()) productComboBox.getSelectionModel().selectFirst();
        updateCurrentStockLabel();
    }

    private void refreshMaterialRequirements() {
        materialRows.clear();
        ProductOption product = productComboBox.getValue();
        if (product == null) {
            recipeStatusLabel.setText("Select a product to preview the ingredients.");
            updateRecordButtonState();
            return;
        }
        int quantity = currentRequestedQuantity();
        updateCurrentStockLabel();
        String sql = "SELECT rm.material_id,rm.name,rm.unit,rd.required_quantity,rm.quantity FROM product_recipe pr JOIN recipe_detail rd ON rd.recipe_id=pr.recipe_id JOIN raw_material rm ON rm.material_id=rd.material_id WHERE pr.product_id=? ORDER BY rm.material_id";
        try (Connection connection = DatabaseConnection.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, product.productId());
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    BigDecimal required = result.getBigDecimal("required_quantity").multiply(BigDecimal.valueOf(quantity));
                    BigDecimal available = result.getBigDecimal("quantity");
                    materialRows.add(new MaterialRequirement(result.getInt("material_id"), result.getString("name"), format(required), format(available), result.getString("unit"), available.compareTo(required) >= 0 ? "Available" : "Insufficient"));
                }
            }
            if (materialRows.isEmpty()) recipeStatusLabel.setText("No recipe is linked to this product. Production cannot be recorded.");
            else if (hasInsufficientMaterials()) recipeStatusLabel.setText("Some ingredients are short for this batch. Reduce the quantity or restock the listed materials.");
            else recipeStatusLabel.setText("All recipe ingredients are available for " + quantity + " item(s).");
        } catch (SQLException exception) {
            exception.printStackTrace();
            recipeStatusLabel.setText("Recipe ingredients could not be checked. Try again.");
        }
        updateRecordButtonState();
    }

    private boolean hasInsufficientMaterials() { return materialRows.stream().anyMatch(row -> !"Available".equals(row.getAvailability())); }

    private int currentRequestedQuantity() {
        if (quantitySpinner.getValue() != null) return quantitySpinner.getValue();
        try { return Math.max(1, Integer.parseInt(quantitySpinner.getEditor().getText().trim())); }
        catch (RuntimeException exception) { return 1; }
    }

    private void updateCurrentStockLabel() {
        ProductOption selected = productComboBox.getValue();
        currentStockLabel.setText(selected == null ? "—" : Integer.toString(selected.stockQuantity()));
    }

    private void updateRecordButtonState() {
        recordProductionButton.setDisable(productComboBox.getValue() == null || currentRequestedQuantity() <= 0 || materialRows.isEmpty() || hasInsufficientMaterials());
    }

    private void recordProduction() {
        ProductOption product = productComboBox.getValue();
        int quantity = currentRequestedQuantity();
        if (product == null || quantity <= 0) {
            showMessage(Alert.AlertType.WARNING, "Production details are incomplete", "Choose a product and a valid quantity before recording production.");
            return;
        }
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                lockProduct(connection, product.productId());
                List<LockedMaterial> requirements = loadLockedRequirements(connection, product.productId(), quantity);
                if (requirements.isEmpty()) throw new SQLException("No recipe is linked to the selected product.");
                List<String> shortages = new ArrayList<>();
                for (LockedMaterial material : requirements) {
                    if (material.available().compareTo(material.required()) < 0) shortages.add(material.name() + " (short " + format(material.required().subtract(material.available())) + " " + material.unit() + ")");
                }
                if (!shortages.isEmpty()) {
                    connection.rollback();
                    showMessage(Alert.AlertType.WARNING, "Not enough recipe materials", String.join(", ", shortages));
                    refreshMaterialRequirements();
                    return;
                }
                consumeMaterials(connection, requirements);
                increaseFinishedStock(connection, product.productId(), quantity);
                connection.commit();
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            showMessage(Alert.AlertType.ERROR, "Production could not be recorded", friendlyError(exception));
            refreshMaterialRequirements();
            return;
        }
        showMessage(Alert.AlertType.INFORMATION, "Production recorded", quantity + " " + product.displayName() + " added to finished stock. Recipe ingredients were deducted.");
        loadProducts();
        refreshMaterialRequirements();
        refreshStats();
        loadFinishedStock();
    }

    private void lockProduct(Connection connection, int productId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT product_id FROM product WHERE product_id=? FOR UPDATE")) {
            statement.setInt(1, productId);
            try (ResultSet result = statement.executeQuery()) { if (!result.next()) throw new SQLException("The selected product is no longer available."); }
        }
    }

    private List<LockedMaterial> loadLockedRequirements(Connection connection, int productId, int quantity) throws SQLException {
        String sql = "SELECT rm.material_id,rm.name,rm.unit,rd.required_quantity,rm.quantity FROM product_recipe pr JOIN recipe_detail rd ON rd.recipe_id=pr.recipe_id JOIN raw_material rm ON rm.material_id=rd.material_id WHERE pr.product_id=? ORDER BY rm.material_id FOR UPDATE OF rm";
        List<LockedMaterial> requirements = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, productId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    BigDecimal needed = result.getBigDecimal("required_quantity").multiply(BigDecimal.valueOf(quantity));
                    requirements.add(new LockedMaterial(result.getInt("material_id"), result.getString("name"), result.getString("unit"), needed, result.getBigDecimal("quantity")));
                }
            }
        }
        return requirements;
    }

    private void consumeMaterials(Connection connection, List<LockedMaterial> materials) throws SQLException {
        String sql = "UPDATE raw_material SET quantity=quantity-? WHERE material_id=? AND quantity>=?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (LockedMaterial material : materials) {
                statement.setBigDecimal(1, material.required());
                statement.setInt(2, material.materialId());
                statement.setBigDecimal(3, material.required());
                if (statement.executeUpdate() != 1) throw new SQLException("Material stock changed while production was being recorded. Refresh and retry.");
            }
        }
    }

    private void increaseFinishedStock(Connection connection, int productId, int quantity) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("UPDATE product SET stock_quantity=stock_quantity+? WHERE product_id=?")) {
            statement.setInt(1, quantity);
            statement.setInt(2, productId);
            if (statement.executeUpdate() != 1) throw new SQLException("Could not update finished-product stock.");
        }
    }

    private void refreshStats() {
        String sql = "SELECT (SELECT COALESCE(SUM(stock_quantity),0) FROM product) AS finished_units,(SELECT COUNT(*) FROM product WHERE stock_quantity>0) AS products_in_stock,(SELECT COUNT(*) FROM raw_material WHERE quantity<=minimum_quantity) AS low_materials";
        try (Connection connection = DatabaseConnection.getConnection(); PreparedStatement statement = connection.prepareStatement(sql); ResultSet result = statement.executeQuery()) {
            if (result.next()) {
                finishedUnitsLabel.setText(Integer.toString(result.getInt("finished_units")));
                productsInStockLabel.setText(Integer.toString(result.getInt("products_in_stock")));
                lowMaterialsLabel.setText(Integer.toString(result.getInt("low_materials")));
            }
        } catch (SQLException exception) { exception.printStackTrace(); }
    }

    private void loadFinishedStock() {
        stockRows.clear();
        try (Connection connection = DatabaseConnection.getConnection(); PreparedStatement statement = connection.prepareStatement("SELECT name,size,stock_quantity FROM product ORDER BY name,size"); ResultSet result = statement.executeQuery()) {
            while (result.next()) stockRows.add(new StockRow(result.getString("name"), result.getString("size"), Integer.toString(result.getInt("stock_quantity"))));
        } catch (SQLException exception) {
            exception.printStackTrace();
            showMessage(Alert.AlertType.ERROR, "Finished stock unavailable", "The finished-product stock could not be loaded.");
        }
    }

    private String friendlyError(Exception exception) { return exception.getMessage() == null || exception.getMessage().isBlank() ? "Please check the database and try again." : exception.getMessage(); }
    private String format(BigDecimal value) { return value == null ? "0" : value.stripTrailingZeros().toPlainString(); }

    private void showMessage(Alert.AlertType type, String heading, String message) {
        Stage owner = productComboBox.getScene() == null ? null : (Stage) productComboBox.getScene().getWindow();
        SweetCornerDialogs.show(type, heading, message, owner);
    }

    private void logout() {
        try {
            Stage stage = currentStage();
            if (stage == null) throw new IllegalStateException("The application window is not available.");
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/loginpagefinal.fxml"));
            stage.setScene(new Scene(loader.load()));
            stage.setTitle("Sweet Corner");
        } catch (Exception exception) {
            exception.printStackTrace();
            showMessage(Alert.AlertType.ERROR, "Could not log out", "The login page could not be opened.");
        }
    }

    private Stage currentStage() {
        if (mainStage != null) return mainStage;
        if (profileNavigationButton != null && profileNavigationButton.getScene() != null
                && profileNavigationButton.getScene().getWindow() instanceof Stage stage) {
            mainStage = stage;
        }
        return mainStage;
    }

    private static class ProductOption {
        private final int productId;
        private final String name;
        private final String size;
        private final int stockQuantity;
        ProductOption(int productId, String name, String size, int stockQuantity) { this.productId = productId; this.name = name; this.size = size; this.stockQuantity = stockQuantity; }
        int productId() { return productId; }
        int stockQuantity() { return stockQuantity; }
        String displayName() { return name + " (" + size + ")"; }
        @Override public String toString() { return displayName(); }
    }

    public static class MaterialRequirement {
        private final int materialId;
        private final String materialName, required, available, unit, availability;
        MaterialRequirement(int id, String name, String required, String available, String unit, String availability) { this.materialId=id; this.materialName=name; this.required=required; this.available=available; this.unit=unit; this.availability=availability; }
        public int getMaterialId() { return materialId; }
        public String getMaterialName() { return materialName; }
        public String getRequired() { return required; }
        public String getAvailable() { return available; }
        public String getUnit() { return unit; }
        public String getAvailability() { return availability; }
    }

    public static class StockRow {
        private final SimpleStringProperty productName, size, quantity;
        StockRow(String productName, String size, String quantity) { this.productName=new SimpleStringProperty(productName); this.size=new SimpleStringProperty(size); this.quantity=new SimpleStringProperty(quantity); }
        public String getProductName() { return productName.get(); }
        public String getSize() { return size.get(); }
        public String getQuantity() { return quantity.get(); }
    }

    private record LockedMaterial(int materialId, String name, String unit, BigDecimal required, BigDecimal available) { }
}
