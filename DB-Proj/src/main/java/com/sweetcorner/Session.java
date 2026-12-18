package com.sweetcorner;

public class Session {

    private static int employeeId;
    private static String firstName;
    private static String lastName;
    private static String role;

    public static void start(int id, String first,
                             String last, String employeeRole) {

        employeeId = id;
        firstName = first;
        lastName = last;
        role = employeeRole;
    }

    public static int getEmployeeId() {
        return employeeId;
    }

    public static String getFirstName() {
        return firstName;
    }

    public static String getLastName() {
        return lastName;
    }

    public static String getRole() {
        return role;
    }

    public static boolean isManager() {
        return "Manager".equals(role);
    }

    public static boolean isLoggedIn() {
        return role != null;
    }

    public static void clear() {

        employeeId = 0;
        firstName = null;
        lastName = null;
        role = null;
    }
}