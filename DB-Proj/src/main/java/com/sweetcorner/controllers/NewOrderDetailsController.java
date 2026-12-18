package com.sweetcorner.controllers;

import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

public class NewOrderDetailsController {
    @FXML private Button dashboardNavigationButton;
    @FXML private Button sidebarNewOrderButton;
    @FXML private Button ordersNavigationButton;
    @FXML private Button customersNavigationButton;
    @FXML private Button profileNavigationButton;
    @FXML private Button logoutNavigationButton;
    @FXML private VBox smallOptionBox;
    @FXML private VBox mediumOptionBox;
    @FXML private VBox largeOptionBox;
    @FXML private RadioButton smallSizeButton;
    @FXML private RadioButton mediumSizeButton;
    @FXML private RadioButton largeSizeButton;
    @FXML private Label smallPriceLabel;
    @FXML private Label mediumPriceLabel;
    @FXML private Label largePriceLabel;
    @FXML private Label smallStockLabel;
    @FXML private Label mediumStockLabel;
    @FXML private Label largeStockLabel;
    @FXML private TextField cakeMessageField;
    @FXML private RadioButton chocolatePiecesRadioButton;
    @FXML private RadioButton fruitsRadioButton;
    @FXML private RadioButton caramelRadioButton;
    @FXML private RadioButton noDecorationRadioButton;
    @FXML private Spinner<Integer> quantitySpinner;
    @FXML private RadioButton fromStockButton;
    @FXML private RadioButton madeToOrderButton;
    @FXML private Button productNameButton;
    @FXML private Button addToOrderButton;
    @FXML private Button cancelButton;
    @FXML private Button backToProductsButton;
    @FXML private ImageView productImageView;

    private final ToggleGroup sizeGroup = new ToggleGroup();
    private final ToggleGroup preparationGroup = new ToggleGroup();
    private final ToggleGroup decorationGroup = new ToggleGroup();
    private List<NewOrderController.ProductVariant> variants = List.of();
    private Consumer<NewOrderController.CartLine> onAdd;
    private Runnable onCancel;
    private Runnable onOrders;
    private Runnable onProfile;
    private Runnable onCustomers;
    private Runnable onLogout;
    private Runnable onDashboard;

    @FXML private void initialize() {
        smallSizeButton.setToggleGroup(sizeGroup);
        mediumSizeButton.setToggleGroup(sizeGroup);
        largeSizeButton.setToggleGroup(sizeGroup);
        fromStockButton.setToggleGroup(preparationGroup);
        madeToOrderButton.setToggleGroup(preparationGroup);
        chocolatePiecesRadioButton.setToggleGroup(decorationGroup);
        fruitsRadioButton.setToggleGroup(decorationGroup);
        caramelRadioButton.setToggleGroup(decorationGroup);
        noDecorationRadioButton.setToggleGroup(decorationGroup);
        quantitySpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 99, 1));
        fromStockButton.setOnAction(event -> validateFromStockSelection());
        smallSizeButton.setOnAction(event -> validateFromStockSelection());
        mediumSizeButton.setOnAction(event -> validateFromStockSelection());
        largeSizeButton.setOnAction(event -> validateFromStockSelection());
        smallOptionBox.setVisible(false); smallOptionBox.setManaged(false);
        mediumOptionBox.setVisible(false); mediumOptionBox.setManaged(false);
        largeOptionBox.setVisible(false); largeOptionBox.setManaged(false);
        addToOrderButton.setOnAction(event -> addToOrder());
        cancelButton.setOnAction(event -> cancel());
        backToProductsButton.setOnAction(event -> cancel());
        dashboardNavigationButton.setOnAction(event -> run(onDashboard != null ? onDashboard : onOrders));
        sidebarNewOrderButton.setOnAction(event -> cancel());
        ordersNavigationButton.setOnAction(event -> run(onOrders));
        customersNavigationButton.setOnAction(event -> run(onCustomers));
        profileNavigationButton.setOnAction(event -> run(onProfile));
        logoutNavigationButton.setOnAction(event -> run(onLogout));
        configureSidebarAnimations();
    }

    public void setProduct(String productName,
                           List<NewOrderController.ProductVariant> variants,
                           Consumer<NewOrderController.CartLine> onAdd,
                           Runnable onCancel,
                           Runnable onOrders,
                           NewOrderController.CartLine lineToEdit,
                           Runnable onProfile,
                           Runnable onCustomers,
                           Runnable onLogout,
                           Runnable onDashboard) {
        this.variants = variants.stream()
                .sorted(Comparator.comparingInt(variant -> sizeRank(variant.size())))
                .toList();
        this.onAdd = onAdd;
        this.onCancel = onCancel;
        this.onOrders = onOrders;
        this.onProfile = onProfile;
        this.onCustomers = onCustomers;
        this.onLogout = onLogout;
        this.onDashboard = onDashboard;
        productNameButton.setText(productName);
        addToOrderButton.setText(lineToEdit == null ? "Add to Order" : "Save Changes");
        productImageView.setImage(loadImage(productName, this.variants));
        configureSize(smallOptionBox, smallSizeButton, smallPriceLabel, smallStockLabel, "Small");
        configureSize(mediumOptionBox, mediumSizeButton, mediumPriceLabel, mediumStockLabel, "Medium");
        configureSize(largeOptionBox, largeSizeButton, largePriceLabel, largeStockLabel, "Large");
        boolean hasStock = variants.stream().anyMatch(variant -> variant.stockQuantity() > 0);
        fromStockButton.setDisable(!hasStock);
        if (hasStock) {
            fromStockButton.setSelected(true);
            variants.stream()
                    .filter(variant -> variant.stockQuantity() > 0)
                    .findFirst()
                    .ifPresent(variant -> buttonFor(variant.size()).setSelected(true));
        } else {
            madeToOrderButton.setSelected(true);
            variants.stream().findFirst()
                    .ifPresent(variant -> buttonFor(variant.size()).setSelected(true));
        }

        if (lineToEdit != null) {
            variants.stream()
                    .filter(variant -> variant.size().equalsIgnoreCase(lineToEdit.getSize()))
                    .findFirst()
                    .ifPresent(variant -> buttonFor(variant.size()).setSelected(true));
            quantitySpinner.getValueFactory().setValue(lineToEdit.getQuantityValue());
            cakeMessageField.setText(lineToEdit.getMessage());

            String decoration = lineToEdit.getDecoration();
            String singleDecoration = decoration == null || decoration.isBlank()
                    ? ""
                    : decoration.split(",", 2)[0].trim();
            chocolatePiecesRadioButton.setSelected(singleDecoration.equalsIgnoreCase("Chocolate Pieces"));
            fruitsRadioButton.setSelected(singleDecoration.equalsIgnoreCase("Fruits"));
            caramelRadioButton.setSelected(singleDecoration.equalsIgnoreCase("Caramel Drizzle"));
            noDecorationRadioButton.setSelected(singleDecoration.isBlank() || singleDecoration.equalsIgnoreCase("None"));

            if ("Ready Stock".equalsIgnoreCase(lineToEdit.getPreparationType())) {
                fromStockButton.setSelected(true);
            } else {
                madeToOrderButton.setSelected(true);
            }
        }
    }

    private void run(Runnable action) {
        if (action != null) {
            action.run();
        }
    }
    private void configureSidebarAnimations() {
        List<Button> buttons = List.of(
                dashboardNavigationButton,
                sidebarNewOrderButton,
                ordersNavigationButton,
                customersNavigationButton,
                profileNavigationButton,
                logoutNavigationButton
        );

        for (Button button : buttons) {
            button.setOnMouseEntered(event -> animateSidebarButton(button, 4, 1.08));
            button.setOnMouseExited(event -> animateSidebarButton(button, 0, 1));
        }
    }

    private void animateSidebarButton(Button button, double translateX, double iconScale) {
        TranslateTransition slide = new TranslateTransition(Duration.millis(150), button);
        slide.setToX(translateX);
        slide.playFromStart();

        if (button.getGraphic() != null) {
            ScaleTransition iconPulse = new ScaleTransition(Duration.millis(150), button.getGraphic());
            iconPulse.setToX(iconScale);
            iconPulse.setToY(iconScale);
            iconPulse.playFromStart();
        }
    }

    private void validateFromStockSelection() {
        if (!fromStockButton.isSelected()
                || !(sizeGroup.getSelectedToggle() instanceof RadioButton selectedSize)) {
            return;
        }

        if (!(selectedSize.getUserData()
                instanceof NewOrderController.ProductVariant variant)) {
            fromStockButton.setSelected(false);
            madeToOrderButton.setSelected(true);
            showWarning("This size is not configured in the product database.");
            return;
        }

        int requestedQuantity = quantitySpinner.getValue();
        if (variant.stockQuantity() < requestedQuantity) {
            fromStockButton.setSelected(false);
            madeToOrderButton.setSelected(true);
            showWarning(
                    "Not enough stock for " + variant.size() + ". "
                            + "Available stock: " + variant.stockQuantity()
                            + ". Switched to Made to Order."
            );
        }
    }

    private void configureSize(VBox box, RadioButton button, Label price, Label stock, String size) {
        NewOrderController.ProductVariant variant = variants.stream()
                .filter(item -> item.size().trim().equalsIgnoreCase(size)).findFirst().orElse(null);

        box.setVisible(true);
        box.setManaged(true);

        if (variant == null) {
            button.setText(size);
            button.setSelected(false);
            button.setDisable(true);
            button.setUserData(null);
            price.setText("N/A");
            stock.setText("Stock: 0");
            return;
        }

        button.setDisable(false);
        button.setText(variant.size());
        price.setText(variant.price().stripTrailingZeros().toPlainString() + " NIS");
        stock.setText("Stock: " + variant.stockQuantity());
        button.setUserData(variant);
    }

    private RadioButton buttonFor(String size) {
        return switch (size.toLowerCase()) {
            case "small" -> smallSizeButton;
            case "medium" -> mediumSizeButton;
            case "large" -> largeSizeButton;
            default -> smallSizeButton;
        };
    }

    private void addToOrder() {
        if (!(sizeGroup.getSelectedToggle() instanceof RadioButton selectedSize)
                || !(selectedSize.getUserData() instanceof NewOrderController.ProductVariant variant)) {
            showWarning("Choose an available size."); return;
        }
        if (preparationGroup.getSelectedToggle() == null) { showWarning("Choose a preparation type."); return; }
        int quantity = quantitySpinner.getValue();
        boolean readyStock = preparationGroup.getSelectedToggle() == fromStockButton;
        if (readyStock && variant.stockQuantity() < quantity) {
            showWarning("There is not enough stock for this size. Reduce the quantity or choose Made to Order."); return;
        }
        String decoration = decorationGroup.getSelectedToggle() instanceof RadioButton selectedDecoration
                ? selectedDecoration.getText()
                : "";
        String preparationType = readyStock ? "Ready Stock" : "Made to Order";
        onAdd.accept(new NewOrderController.CartLine(variant, quantity, cakeMessageField.getText(),
                decoration, preparationType));
    }

    private Image loadImage(String name,
                            List<NewOrderController.ProductVariant> variants) {
        byte[] customImage = variants.stream()
                .map(NewOrderController.ProductVariant::imageData)
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse(null);
        if (customImage != null) {
            return new Image(new java.io.ByteArrayInputStream(customImage));
        }
        String key = name.toLowerCase();
        String file = key.contains("brown") ? "brownies.png" : key.contains("chocolate") ? "chocolate.png" : key.contains("vanilla") ? "vanilla.png"
                : key.contains("red velvet") ? "red-velvet.png" : key.contains("cheese") ? "cheesecake.png" : "mainicon.png";
        return new Image(getClass().getResourceAsStream("/images/neworderpic/" + file));
    }

    private int sizeRank(String size) {
        return switch (size.toLowerCase()) { case "small" -> 1; case "medium" -> 2; case "large" -> 3; default -> 4; };
    }

    private void cancel() { if (onCancel != null) onCancel.run(); }
    private void showWarning(String message) {
        SweetCornerDialogs.show(
                Alert.AlertType.WARNING,
                "Check product availability",
                message
        );
    }
}
