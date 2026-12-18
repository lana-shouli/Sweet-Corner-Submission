package com.sweetcorner.models;

import java.math.BigDecimal;

public class RawMaterial {

    private final int materialId;
    private final String name;
    private final String unit;
    private final BigDecimal quantity;
    private final BigDecimal unitCost;
    private final BigDecimal minimumQuantity;

    public RawMaterial(int materialId, String name,
                       String unit, BigDecimal quantity,
                       BigDecimal unitCost,
                       BigDecimal minimumQuantity) {

        this.materialId = materialId;
        this.name = name;
        this.unit = unit;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.minimumQuantity = minimumQuantity;
    }

    public int getMaterialId() {
        return materialId;
    }

    public String getName() {
        return name;
    }

    public String getUnit() {
        return unit;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitCost() {
        return unitCost;
    }

    public BigDecimal getMinimumQuantity() {
        return minimumQuantity;
    }

    public String getStockStatus() {

        if (quantity.signum() == 0) {
            return "Out of Stock";
        }

        if (quantity.compareTo(minimumQuantity) <= 0) {
            return "Low Stock";
        }

        return "In Stock";
    }
}