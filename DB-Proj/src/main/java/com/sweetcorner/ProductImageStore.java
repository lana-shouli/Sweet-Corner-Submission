package com.sweetcorner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Stores optional product photos locally, without changing the database. */
public final class ProductImageStore {

    private ProductImageStore() { }

    private static Path imagePath(int productId) {
        return Path.of(System.getProperty("user.home"), ".sweetcorner",
                "product-images", "product-" + productId + ".img");
    }

    public static byte[] load(int productId) {
        Path path = imagePath(productId);
        try {
            return Files.exists(path) ? Files.readAllBytes(path) : null;
        } catch (IOException exception) {
            return null;
        }
    }

    public static void save(int productId, byte[] imageData) throws IOException {
        Path path = imagePath(productId);
        Files.createDirectories(path.getParent());
        Files.write(path, imageData);
    }

    public static void remove(int productId) throws IOException {
        Files.deleteIfExists(imagePath(productId));
    }
}
