package com.sweetcorner.controllers;

/** Shared password rules for account creation and password changes. */
public final class PasswordPolicy {
    private static final String PATTERN =
            "^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).{8,}$";

    private PasswordPolicy() { }

    public static boolean isValid(String password) {
        return password != null && password.matches(PATTERN);
    }

    public static String requirements() {
        return "Password must contain at least 8 characters, one uppercase letter, "
                + "one lowercase letter, one number, and one special character.";
    }
}
