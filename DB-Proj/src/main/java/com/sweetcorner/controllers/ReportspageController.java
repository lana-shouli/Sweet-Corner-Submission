package com.sweetcorner.controllers;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;

import java.util.Map;

public class ReportspageController {
    @FXML private VBox sidebarContainer;

    @FXML
    private void initialize() {
        Map<String, String> icons = Map.ofEntries(
                Map.entry("Dashboard", "dashboard.png"),
                Map.entry("Orders", "orders.png"),
                Map.entry("Customers", "customers.png"),
                Map.entry("Products", "products.png"),
                Map.entry("Employees", "employees.png"),
                Map.entry("Suppliers", "suppliers.png"),
                Map.entry("Raw Material", "raw_material.png"),
                Map.entry("Purchases", "suppliers.png"),
                Map.entry("Reports", "reports.png"),
                Map.entry("Profile", "profile.png"),
                Map.entry("Logout", "logout.png"));
        String buttonStyle = "-fx-background-color:transparent;-fx-background-radius:7;"
                + "-fx-text-fill:white;-fx-font-size:14px;-fx-font-weight:bold;"
                + "-fx-alignment:CENTER_LEFT;-fx-padding:0 15 0 18;"
                + "-fx-graphic-text-gap:14;-fx-cursor:hand;";

        for (Node node : sidebarContainer.getChildren()) {
            if (!(node instanceof Button button)) continue;
            button.setMaxWidth(Double.MAX_VALUE);
            button.setPrefHeight(42);
            button.setStyle(buttonStyle);
            String icon = icons.get(button.getText());
            if (icon != null) {
                var resource = getClass().getResource("/images/sidebar-icons/" + icon);
                if (resource != null) {
                    ImageView image = new ImageView(new Image(resource.toExternalForm()));
                    image.setFitWidth(22);
                    image.setFitHeight(22);
                    image.setPreserveRatio(true);
                    button.setGraphic(image);
                }
            }
            if ("Reports".equals(button.getText())) {
                button.setStyle(buttonStyle.replace(
                        "-fx-background-color:transparent", "-fx-background-color:#C45A87"));
            }
        }
    }

    @FXML
    private void navigateSidebar(javafx.event.ActionEvent event) {
        ManagerSidebarNavigation.navigate(event);
    }
}
