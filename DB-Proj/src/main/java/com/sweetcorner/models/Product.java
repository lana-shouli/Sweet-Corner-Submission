package com.sweetcorner.models;

import java.math.BigDecimal;

public class Product {

    private final int productId;
    private final String name;
    private final String size;
    private final BigDecimal price;
    private final int stockQuantity;

    public Product(int productId, String name,
                   String size, BigDecimal price,
                   int stockQuantity) {

        this.productId = productId;
        this.name = name;
        this.size = size;
        this.price = price;
        this.stockQuantity = stockQuantity;
    }

    public int getProductId() {
        return productId;
    }

    public String getName() {
        return name;
    }

    public String getSize() {
        return size;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public String getStockStatus() {

        if (stockQuantity == 0) {
            return "Out of Stock";
        }

        if (stockQuantity <= 5) {
            return "Low Stock";
        }

        return "In Stock";
    }
}