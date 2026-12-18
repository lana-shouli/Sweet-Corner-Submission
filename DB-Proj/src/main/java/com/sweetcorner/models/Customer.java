package com.sweetcorner.models;

public class Customer {

    private int customerId;
    private String firstName;
    private String lastName;
    private String phone;

    public Customer(int customerId, String firstName,
                    String lastName, String phone) {

        this.customerId = customerId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
    }

    public int getCustomerId() {
        return customerId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getFullName() {
        return firstName + " " + lastName;
    }

    public String getPhone() {
        return phone;
    }
}