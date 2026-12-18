package com.sweetcorner.controllers;

import com.sweetcorner.DatabaseConnection;
import com.sweetcorner.AutomaticIds;
import com.sweetcorner.ProductImageStore;
import com.sweetcorner.models.Product;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import javafx.geometry.Insets;
import javafx.geometry.Pos;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.math.BigDecimal;
import java.sql.*;
import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

public class ProductFormController {

    @FXML
    private Label pageTitle;

    @FXML
    private TextField idField;

    @FXML
    private TextField nameField;

    @FXML
    private ComboBox<String> sizeCombo;

    @FXML
    private TextField priceField;

    @FXML
    private TextField stockField;

    @FXML
    private Button saveButton;

    @FXML private ImageView productImagePreview;
    @FXML private Label productImageNameLabel;

    @FXML
    private TableView<Ingredient> ingredientsTable;

    @FXML
    private TableColumn<Ingredient, String> materialColumn;

    @FXML
    private TableColumn<Ingredient, BigDecimal> quantityColumn;

    @FXML
    private TableColumn<Ingredient, String> unitColumn;

    @FXML
    private TableColumn<Ingredient, Void> actionsColumn;

    private final ObservableList<MaterialOption> materials =
            FXCollections.observableArrayList();

    private final ObservableList<Ingredient> ingredients =
            FXCollections.observableArrayList();

    private Product editingProduct;

    private Integer recipeId;

    private boolean readyToSave = false;
    private byte[] selectedImageData;
    private boolean removeExistingImage;


    // Initialize

    @FXML
    public void initialize() {

        idField.setText("Automatically assigned");
        idField.setEditable(false);
        idField.setFocusTraversable(false);

        sizeCombo.getItems().addAll(
                "Small", "Medium", "Large"
        );

        materialColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().material.name
                ));

        quantityColumn.setCellValueFactory(data ->
                new SimpleObjectProperty<>(
                        data.getValue().quantity
                ));

        unitColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().material.unit
                ));

        ingredientsTable.setItems(ingredients);

        setupActionsColumn();

        readyToSave = loadMaterials();

        saveButton.setDisable(!readyToSave);
    }


    // Load available raw materials

    private boolean loadMaterials() {

        String sql = """
                SELECT material_id, name, unit
                FROM raw_material
                ORDER BY name
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                materials.add(new MaterialOption(
                        rs.getInt("material_id"),
                        rs.getString("name"),
                        rs.getString("unit")
                ));
            }

            return true;

        } catch (SQLException e) {

            showWarning(
                    "Failed to load raw materials: "
                            + e.getMessage()
            );

            return false;
        }
    }


    // Set product when editing

    public void setProduct(Product product) {

        editingProduct = product;

        pageTitle.setText("Edit Product");

        saveButton.setText("Save Changes");

        idField.setText(
                String.valueOf(product.getProductId())
        );

        idField.setEditable(false);

        nameField.setText(product.getName());

        sizeCombo.setValue(product.getSize());

        priceField.setText(
                product.getPrice().toPlainString()
        );

        stockField.setText(
                String.valueOf(product.getStockQuantity())
        );

        loadExistingImage(product.getProductId());

        boolean recipeLoaded =
                loadRecipe(product.getProductId());

        readyToSave = readyToSave && recipeLoaded;

        saveButton.setDisable(!readyToSave);
    }

    @FXML
    private void chooseProductImage() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose Product Photo");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg")
        );
        File file = chooser.showOpenDialog(saveButton.getScene().getWindow());
        if (file == null) return;

        try {
            long size = Files.size(file.toPath());
            if (size <= 0 || size > 5L * 1024 * 1024) {
                showWarning("Choose an image smaller than 5 MB.");
                return;
            }
            BufferedImage decodedImage = ImageIO.read(file);
            if (decodedImage == null) {
                showWarning("This JPG/PNG file is damaged or uses an unsupported encoding. "
                        + "Try saving it again as JPG or PNG and select it once more.");
                return;
            }
            ByteArrayOutputStream normalizedImage = new ByteArrayOutputStream();
            if (!ImageIO.write(decodedImage, "png", normalizedImage)) {
                showWarning("The selected image could not be converted. Try another JPG or PNG.");
                return;
            }
            selectedImageData = normalizedImage.toByteArray();
            Image image = new Image(new ByteArrayInputStream(selectedImageData));
            if (image.isError()) {
                selectedImageData = null;
                showWarning("The selected image could not be previewed. Try another JPG or PNG.");
                return;
            }
            removeExistingImage = false;
            productImagePreview.setImage(image);
            productImageNameLabel.setText(file.getName());
        } catch (IOException exception) {
            showWarning("Could not read the selected image: " + exception.getMessage());
        }
    }

    @FXML
    private void removeProductImage() {
        selectedImageData = null;
        removeExistingImage = true;
        productImagePreview.setImage(null);
        productImageNameLabel.setText("No photo selected");
    }

    private void loadExistingImage(int productId) {
        selectedImageData = null;
        removeExistingImage = false;
        productImagePreview.setImage(null);
        productImageNameLabel.setText("No photo selected");
        selectedImageData = ProductImageStore.load(productId);
        if (selectedImageData != null) {
            productImagePreview.setImage(new Image(
                    new java.io.ByteArrayInputStream(selectedImageData)));
            productImageNameLabel.setText("Current photo");
        }
    }


    // Load existing recipe

    private boolean loadRecipe(int productId) {

        ingredients.clear();

        recipeId = null;

        String recipeSql = """
                SELECT recipe_id
                FROM product_recipe
                WHERE product_id = ?
                """;

        String detailsSql = """
                SELECT rd.material_id,
                       rm.name,
                       rm.unit,
                       rd.required_quantity
                FROM recipe_detail rd
                JOIN raw_material rm
                  ON rd.material_id = rm.material_id
                WHERE rd.recipe_id = ?
                ORDER BY rm.name
                """;

        try (Connection conn = DatabaseConnection.getConnection()) {

            try (PreparedStatement stmt =
                         conn.prepareStatement(recipeSql)) {

                stmt.setInt(1, productId);

                try (ResultSet rs = stmt.executeQuery()) {

                    if (rs.next()) {

                        recipeId = rs.getInt("recipe_id");

                        if (rs.next()) {

                            throw new SQLException(
                                    "Product has multiple recipes."
                            );
                        }
                    }
                }
            }

            // Existing product without a recipe

            if (recipeId == null) {

                return true;
            }

            try (PreparedStatement stmt =
                         conn.prepareStatement(detailsSql)) {

                stmt.setInt(1, recipeId);

                try (ResultSet rs = stmt.executeQuery()) {

                    while (rs.next()) {

                        MaterialOption material =
                                new MaterialOption(
                                        rs.getInt("material_id"),
                                        rs.getString("name"),
                                        rs.getString("unit")
                                );

                        ingredients.add(new Ingredient(
                                material,
                                rs.getBigDecimal(
                                        "required_quantity"
                                )
                        ));
                    }
                }
            }

            return true;

        } catch (SQLException e) {

            showWarning(
                    "Failed to load recipe: "
                            + e.getMessage()
            );

            return false;
        }
    }


    // Add ingredient

    @FXML
    private void addIngredient() {

        if (materials.isEmpty()) {

            showWarning(
                    "No raw materials available."
            );

            return;
        }

        openIngredientDialog(null);
    }


    // Add or edit ingredient dialog

    private void openIngredientDialog(Ingredient ingredient) {

        boolean editing = ingredient != null;

        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.initOwner(
                ingredientsTable.getScene().getWindow()
        );

        dialog.setTitle("Sweet Corner");

        dialog.setHeaderText(editing
                ? "Edit Ingredient"
                : "Add Recipe Ingredient");

        ButtonType saveType = new ButtonType(
                "Save",
                ButtonBar.ButtonData.OK_DONE
        );

        dialog.getDialogPane().getButtonTypes().addAll(
                saveType,
                ButtonType.CANCEL
        );

        ComboBox<MaterialOption> materialCombo =
                new ComboBox<>();

        materialCombo.setItems(materials);

        materialCombo.setPrefWidth(250);

        materialCombo.setPromptText("Select raw material");

        TextField quantityField = new TextField();

        quantityField.setPromptText("Required quantity");

        Label unitLabel = new Label("-");

        materialCombo.valueProperty().addListener(
                (observable, oldValue, newValue) -> {

                    unitLabel.setText(
                            newValue == null
                                    ? "-"
                                    : newValue.unit
                    );
                }
        );

        if (editing) {

            for (MaterialOption material : materials) {

                if (material.id == ingredient.material.id) {

                    materialCombo.setValue(material);

                    break;
                }
            }

            quantityField.setText(
                    ingredient.quantity.toPlainString()
            );
        }

        GridPane grid = new GridPane();

        grid.setHgap(15);

        grid.setVgap(18);

        grid.setPadding(new Insets(25));

        grid.add(new Label("Raw Material:"), 0, 0);
        grid.add(materialCombo, 1, 0);

        grid.add(new Label("Quantity:"), 0, 1);
        grid.add(quantityField, 1, 1);

        grid.add(new Label("Unit:"), 0, 2);
        grid.add(unitLabel, 1, 2);

        dialog.getDialogPane().setContent(grid);

        applyDialogStyle(dialog.getDialogPane());

        Button save = (Button) dialog.getDialogPane()
                .lookupButton(saveType);

        save.getStyleClass().add("add-button");

        save.addEventFilter(
                javafx.event.ActionEvent.ACTION,
                event -> {

                    MaterialOption selected =
                            materialCombo.getValue();

                    if (selected == null) {

                        showWarning(
                                "Please select a raw material."
                        );

                        event.consume();

                        return;
                    }

                    BigDecimal quantity;

                    try {

                        quantity = new BigDecimal(
                                quantityField.getText().trim()
                        );

                        if (quantity.signum() <= 0) {

                            throw new NumberFormatException();
                        }

                    } catch (NumberFormatException e) {

                        showWarning(
                                "Enter a quantity greater than zero."
                        );

                        event.consume();

                        return;
                    }

                    // Prevent duplicate ingredients

                    for (Ingredient item : ingredients) {

                        if (item != ingredient
                                && item.material.id == selected.id) {

                            showWarning(
                                    "This ingredient already exists."
                            );

                            event.consume();

                            return;
                        }
                    }

                    Ingredient newIngredient =
                            new Ingredient(selected, quantity);

                    if (editing) {

                        int index =
                                ingredients.indexOf(ingredient);

                        ingredients.set(index, newIngredient);

                    } else {

                        ingredients.add(newIngredient);
                    }
                }
        );

        dialog.showAndWait();
    }


    // Ingredient edit and delete buttons

    private void setupActionsColumn() {

        actionsColumn.setCellFactory(column -> new TableCell<>() {

            private final Button editButton =
                    new Button("Edit");

            private final Button deleteButton =
                    new Button("Delete");

            private final HBox buttons =
                    new HBox(5, editButton, deleteButton);

            {
                buttons.setAlignment(Pos.CENTER);

                editButton.getStyleClass().add("edit-button");

                deleteButton.getStyleClass().add("delete-button");

                editButton.setOnAction(event -> {

                    Ingredient item =
                            getTableRow().getItem();

                    if (item != null) {

                        openIngredientDialog(item);
                    }
                });

                deleteButton.setOnAction(event -> {

                    Ingredient item =
                            getTableRow().getItem();

                    if (item != null) {

                        ingredients.remove(item);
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


    // Save product and recipe

    @FXML
    private void saveProduct() {

        if (!readyToSave) {

            showWarning("Product form could not be loaded safely.");

            return;
        }

        String name = nameField.getText().trim();

        String size = sizeCombo.getValue();

        if (name.isEmpty()
                || name.length() > 100
                || size == null) {

            showWarning(
                    "Enter a valid product name and size."
            );

            return;
        }

        if (ingredients.isEmpty()) {

            showWarning(
                    "A product must have at least one recipe ingredient."
            );

            return;
        }

        int productId;

        BigDecimal price;

        try {

            price = new BigDecimal(
                    priceField.getText().trim()
            );

            if (price.signum() <= 0
                    || price.scale() > 2
                    || price.compareTo(
                    new BigDecimal("99999999.99")
            ) > 0) {

                throw new NumberFormatException();
            }

        } catch (NumberFormatException e) {

            showWarning(
                    "Enter a valid positive price."
            );

            return;
        }

        try (Connection conn = DatabaseConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {

                Integer currentRecipeId = null;

                if (editingProduct == null) {

                    productId = AutomaticIds.nextProductId(conn);

                    insertProduct(
                            conn, productId, name, size, price
                    );

                } else {

                    productId = editingProduct.getProductId();

                    updateProduct(
                            conn, productId, name, size, price
                    );

                    currentRecipeId =
                            findRecipeId(conn, productId);

                    if (!java.util.Objects.equals(
                            currentRecipeId, recipeId)) {

                        throw new SQLException(
                                "Recipe changed. Reopen the product."
                        );
                    }
                }

                if (currentRecipeId == null) {

                    currentRecipeId = createRecipe(
                            conn, name + " - " + size
                    );

                    linkProductRecipe(
                            conn, productId, currentRecipeId
                    );

                } else {

                    updateRecipe(
                            conn,
                            currentRecipeId,
                            name + " - " + size
                    );
                }

                replaceRecipeIngredients(
                        conn, currentRecipeId
                );

                conn.commit();

            } catch (SQLException e) {

                conn.rollback();

                throw e;
            }

        } catch (SQLException e) {

            showWarning(
                    "Failed to save product: "
                            + e.getMessage()
            );

            return;
        }

        try {
            if (selectedImageData != null) {
                ProductImageStore.save(productId, selectedImageData);
            } else if (removeExistingImage) {
                ProductImageStore.remove(productId);
            }
        } catch (IOException exception) {
            showWarning("Product saved, but its photo could not be saved locally: "
                    + exception.getMessage());
            return;
        }

        showSuccess("Product and recipe saved successfully!");

        openProducts();
    }


    // Insert new product with zero stock

    private void insertProduct(
            Connection conn,
            int id,
            String name,
            String size,
            BigDecimal price) throws SQLException {

        String sql = """
                INSERT INTO product
                (product_id, name, size, price, stock_quantity)
                VALUES (?, ?, ?, ?, 0)
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            stmt.setString(2, name);
            stmt.setString(3, size);
            stmt.setBigDecimal(4, price);

            stmt.executeUpdate();
        }
    }


    // Update product without changing stock

    private void updateProduct(
            Connection conn,
            int id,
            String name,
            String size,
            BigDecimal price) throws SQLException {

        String sql = """
                UPDATE product
                SET name = ?, size = ?, price = ?
                WHERE product_id = ?
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setString(1, name);
            stmt.setString(2, size);
            stmt.setBigDecimal(3, price);
            stmt.setInt(4, id);

            if (stmt.executeUpdate() != 1) {

                throw new SQLException("Product not found.");
            }
        }
    }


    // Find current recipe

    private Integer findRecipeId(
            Connection conn,
            int productId) throws SQLException {

        String sql = """
                SELECT recipe_id
                FROM product_recipe
                WHERE product_id = ?
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, productId);

            try (ResultSet rs = stmt.executeQuery()) {

                if (rs.next()) {

                    int id = rs.getInt("recipe_id");

                    if (rs.next()) {

                        throw new SQLException(
                                "Product has multiple recipes."
                        );
                    }

                    return id;
                }

                return null;
            }
        }
    }


    // Create recipe

    private int createRecipe(
            Connection conn,
            String recipeName) throws SQLException {

        // Prevent duplicate IDs during simultaneous creation

        try (Statement stmt = conn.createStatement()) {

            stmt.execute(
                    "LOCK TABLE recipe IN EXCLUSIVE MODE"
            );
        }

        int newId;

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT COALESCE(MAX(recipe_id), 0) + 1 FROM recipe"
             )) {

            rs.next();

            newId = rs.getInt(1);
        }

        String sql = """
                INSERT INTO recipe (recipe_id, recipe_name)
                VALUES (?, ?)
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, newId);

            stmt.setString(2, fitRecipeName(recipeName));

            stmt.executeUpdate();
        }

        return newId;
    }


    // Link product and recipe

    private void linkProductRecipe(
            Connection conn,
            int productId,
            int recipeId) throws SQLException {

        String sql = """
                INSERT INTO product_recipe
                (product_id, recipe_id)
                VALUES (?, ?)
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setInt(1, productId);

            stmt.setInt(2, recipeId);

            stmt.executeUpdate();
        }
    }


    // Update recipe name

    private void updateRecipe(
            Connection conn,
            int id,
            String name) throws SQLException {

        String sql = """
                UPDATE recipe
                SET recipe_name = ?
                WHERE recipe_id = ?
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(sql)) {

            stmt.setString(1, fitRecipeName(name));

            stmt.setInt(2, id);

            if (stmt.executeUpdate() != 1) {

                throw new SQLException("Recipe not found.");
            }
        }
    }


    private String fitRecipeName(String name) {

        return name.length() > 100
                ? name.substring(0, 100)
                : name;
    }


    // Replace recipe ingredients

    private void replaceRecipeIngredients(
            Connection conn,
            int recipeId) throws SQLException {

        String deleteSql = """
                DELETE FROM recipe_detail
                WHERE recipe_id = ?
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(deleteSql)) {

            stmt.setInt(1, recipeId);

            stmt.executeUpdate();
        }

        String insertSql = """
                INSERT INTO recipe_detail
                (recipe_id, material_id, required_quantity)
                VALUES (?, ?, ?)
                """;

        try (PreparedStatement stmt =
                     conn.prepareStatement(insertSql)) {

            for (Ingredient ingredient : ingredients) {

                stmt.setInt(1, recipeId);

                stmt.setInt(2, ingredient.material.id);

                stmt.setBigDecimal(3, ingredient.quantity);

                stmt.addBatch();
            }

            stmt.executeBatch();
        }
    }


    // Raw material option

    private static class MaterialOption {

        private final int id;

        private final String name;

        private final String unit;

        public MaterialOption(int id, String name, String unit) {

            this.id = id;

            this.name = name;

            this.unit = unit;
        }

        @Override
        public String toString() {

            return name;
        }
    }


    // Recipe ingredient

    public static class Ingredient {

        private final MaterialOption material;

        private final BigDecimal quantity;

        private Ingredient(
                MaterialOption material,
                BigDecimal quantity) {

            this.material = material;

            this.quantity = quantity;
        }
    }


    // Dialog styling

    private void applyDialogStyle(DialogPane pane) {

        pane.getStylesheets().add(
                getClass().getResource(
                        "/fxml/suppliers.css"
                ).toExternalForm()
        );

        pane.getStyleClass().add("supplier-dialog");
    }


    private void showWarning(String message) {

        Alert alert = new Alert(Alert.AlertType.WARNING);

        alert.setTitle("Sweet Corner");

        alert.setHeaderText(null);

        alert.setContentText(message);

        applyDialogStyle(alert.getDialogPane());

        alert.showAndWait();
    }


    private void showSuccess(String message) {

        Alert alert = new Alert(Alert.AlertType.INFORMATION);

        alert.setTitle("Success");

        alert.setHeaderText(null);

        alert.setContentText(message);

        applyDialogStyle(alert.getDialogPane());

        alert.showAndWait();
    }


    // Navigation

    @FXML
    private void openProducts() {

        navigateTo("/fxml/Products.fxml", "Products");
    }

    @FXML
    private void openDashboard() {

        navigateTo("/fxml/dashboard.fxml", "Dashboard");
    }

    @FXML
    private void openCustomers() {

        navigateTo("/fxml/Customers.fxml", "Customers");
    }

    @FXML
    private void openEmployees() {

        navigateTo("/fxml/Employees.fxml", "Employees");
    }

    @FXML
    private void openSuppliers() {

        navigateTo("/fxml/Suppliers.fxml", "Suppliers");
    }

    @FXML
    private void openRawMaterials() {

        navigateTo("/fxml/RawMaterials.fxml", "Raw Materials");
    }

    private void navigateTo(String path, String title) {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(path)
            );

            Scene scene = new Scene(loader.load());

            Stage stage = (Stage) ingredientsTable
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
    private void navigateSidebar(javafx.event.ActionEvent event) {
        ManagerSidebarNavigation.navigate(event);
    }

}
