package com.sweetcorner.models;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Employee {

    private int employeeId;
    private String firstName;
    private String lastName;
    private String phone;
    private BigDecimal salary;
    private LocalDate hireDate;
    private String username;
    private String status;
    private String role;

    public Employee(int employeeId, String firstName,
                    String lastName, String phone,
                    BigDecimal salary, LocalDate hireDate,
                    String username, String status,
                    String role) {

        this.employeeId = employeeId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
        this.salary = salary;
        this.hireDate = hireDate;
        this.username = username;
        this.status = status;
        this.role = role;
    }

    public int getEmployeeId() {
        return employeeId;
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

    public BigDecimal getSalary() {
        return salary;
    }

    public LocalDate getHireDate() {
        return hireDate;
    }

    public String getUsername() {
        return username;
    }

    public String getStatus() {
        return status;
    }

    public String getRole() {
        return role;
    }
}