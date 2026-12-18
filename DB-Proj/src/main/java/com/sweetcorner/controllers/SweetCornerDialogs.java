package com.sweetcorner.controllers;

import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;
import javafx.stage.Window;

public final class SweetCornerDialogs {

    private static final String PANE_STYLE =
            "-fx-background-color: #FFFCFC;" +
                    "-fx-border-color: #F3DDE1;" +
                    "-fx-border-width: 1.5;" +
                    "-fx-border-radius: 16;" +
                    "-fx-background-radius: 16;" +
                    "-fx-padding: 18;";

    private static final String PRIMARY_BUTTON_STYLE =
            "-fx-background-color: #C45A87;" +
                    "-fx-text-fill: white;" +
                    "-fx-font-weight: bold;" +
                    "-fx-background-radius: 8;" +
                    "-fx-padding: 8 20 8 20;";

    private static final String SECONDARY_BUTTON_STYLE =
            "-fx-background-color: white;" +
                    "-fx-text-fill: #8D2346;" +
                    "-fx-border-color: #F3C7D4;" +
                    "-fx-border-radius: 8;" +
                    "-fx-background-radius: 8;" +
                    "-fx-padding: 8 20 8 20;";

    private SweetCornerDialogs() {
    }

    public static void show(
            Alert.AlertType type,
            String heading,
            String message) {

        show(type, heading, message, null);
    }

    public static void show(
            Alert.AlertType type,
            String heading,
            String message,
            Window owner) {

        Alert alert = new Alert(type);
        alert.setTitle("Sweet Corner");
        if (owner != null) {
            alert.initOwner(owner);
        }
        style(alert, heading, message, type);
        alert.showAndWait();
    }

    public static ButtonType confirm(String heading, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Sweet Corner");
        alert.getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
        style(alert, heading, message, Alert.AlertType.CONFIRMATION);
        return alert.showAndWait().orElse(ButtonType.CANCEL);
    }

    public static void styleForm(Dialog<?> dialog, String heading) {
        dialog.setTitle("Sweet Corner");
        DialogPane pane = dialog.getDialogPane();
        pane.setStyle(PANE_STYLE);
        pane.setHeader(createHeader("+", heading, "#C45A87", "#FCE7EC"));
        pane.setPrefWidth(470);
        styleButtons(pane);
    }

    private static void style(
            Dialog<?> dialog,
            String heading,
            String message,
            Alert.AlertType type) {

        DialogPane pane = dialog.getDialogPane();
        pane.setStyle(PANE_STYLE);

        String icon;
        String accent;
        String badgeBackground;

        switch (type) {
            case WARNING -> {
                icon = "!";
                accent = "#9A6415";
                badgeBackground = "#FFF0D2";
            }
            case ERROR -> {
                icon = "×";
                accent = "#A42E49";
                badgeBackground = "#FCE7EC";
            }
            case CONFIRMATION -> {
                icon = "?";
                accent = "#8D2346";
                badgeBackground = "#FCE7EC";
            }
            default -> {
                icon = "✓";
                accent = "#8D2346";
                badgeBackground = "#FCE7EC";
            }
        }

        pane.setHeader(createHeader(icon, heading, accent, badgeBackground));

        Label content = new Label(message == null ? "" : message);
        content.setWrapText(true);
        content.setMaxWidth(430);
        content.setStyle(
                "-fx-text-fill: #5E3A46;" +
                        "-fx-font-size: 13px;" +
                        "-fx-padding: 4 2 8 2;"
        );
        pane.setContent(content);
        pane.setPrefWidth(490);
        styleButtons(pane);
    }

    private static HBox createHeader(
            String icon,
            String heading,
            String accent,
            String badgeBackground) {

        Label badge = new Label(icon);
        badge.setAlignment(Pos.CENTER);
        badge.setMinSize(42, 42);
        badge.setPrefSize(42, 42);
        badge.setStyle(
                "-fx-background-color: " + badgeBackground + ";" +
                        "-fx-background-radius: 21;" +
                        "-fx-text-fill: " + accent + ";" +
                        "-fx-font-size: 21px;" +
                        "-fx-font-weight: bold;"
        );

        Label title = new Label(heading == null ? "Sweet Corner" : heading);
        title.setWrapText(true);
        title.setStyle(
                "-fx-text-fill: #7A1835;" +
                        "-fx-font-size: 17px;" +
                        "-fx-font-weight: bold;"
        );

        HBox header = new HBox(12, badge, title);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setStyle(
                "-fx-background-color: #FFF5F7;" +
                        "-fx-background-radius: 10;" +
                        "-fx-padding: 10 12 10 12;"
        );
        return header;
    }

    private static void styleButtons(DialogPane pane) {
        for (ButtonType type : pane.getButtonTypes()) {
            Node node = pane.lookupButton(type);
            if (node instanceof Button button) {
                boolean primary = type.getButtonData().isDefaultButton();
                button.setStyle(
                        primary ? PRIMARY_BUTTON_STYLE : SECONDARY_BUTTON_STYLE
                );
                button.setMinWidth(96);
            }
        }
    }
}
