package com.sweetcorner.models;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Order {

    private final int orderId;
    private final String customerName;
    private final LocalDate orderDate;
    private final LocalDate requiredDate;
    private final String paymentMethod;
    private final BigDecimal total;
    private final String status;

    public Order(int orderId, String customerName,
                 LocalDate orderDate, LocalDate requiredDate,
                 String paymentMethod, BigDecimal total,
                 String status) {

        this.orderId = orderId;
        this.customerName = customerName;
        this.orderDate = orderDate;
        this.requiredDate = requiredDate;
        this.paymentMethod = paymentMethod;
        this.total = total;
        this.status = status;
    }

    public int getOrderId() {
        return orderId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public LocalDate getRequiredDate() {
        return requiredDate;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public String getStatus() {
        return status;
    }
}