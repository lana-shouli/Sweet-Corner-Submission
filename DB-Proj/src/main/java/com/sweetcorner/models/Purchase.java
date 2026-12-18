package com.sweetcorner.models;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Purchase {

    private final int purchaseId;
    private final String supplierName;
    private final LocalDate purchaseDate;
    private final String paymentMethod;
    private final BigDecimal totalCost;

    public Purchase(int purchaseId,
                    String supplierName,
                    LocalDate purchaseDate,
                    String paymentMethod,
                    BigDecimal totalCost) {

        this.purchaseId = purchaseId;
        this.supplierName = supplierName;
        this.purchaseDate = purchaseDate;
        this.paymentMethod = paymentMethod;
        this.totalCost = totalCost;
    }

    public int getPurchaseId() {
        return purchaseId;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public LocalDate getPurchaseDate() {
        return purchaseDate;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public BigDecimal getTotalCost() {
        return totalCost;
    }
}