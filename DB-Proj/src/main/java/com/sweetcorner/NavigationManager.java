package com.sweetcorner;

import com.sweetcorner.controllers.ManagerSidebarNavigation;
import javafx.scene.Node;

/** Bridges the added manager pages to the project's existing navigation. */
public final class NavigationManager {

    private NavigationManager() { }

    public static void navigate(Node node, String file, String title) {
        ManagerSidebarNavigation.navigate(node, file, title);
    }

    public static void logout(Node node) {
        ManagerSidebarNavigation.navigate(node, "loginpagefinal.fxml", "Login");
    }
}
