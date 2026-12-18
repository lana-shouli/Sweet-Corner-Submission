package com.sweetcorner;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Allocates the next ID while holding a PostgreSQL table lock until commit. */
public final class AutomaticIds {
    private AutomaticIds() {}

    public static int nextEmployeeId(Connection connection) throws SQLException {
        return nextId(connection, "employee", "employee_id");
    }

    public static int nextProductId(Connection connection) throws SQLException {
        return nextId(connection, "product", "product_id");
    }

    public static int nextPurchaseId(Connection connection) throws SQLException {
        return nextId(connection, "purchase", "purchase_id");
    }

    public static int nextSupplierId(Connection connection) throws SQLException {
        return nextId(connection, "supplier", "supplier_id");
    }

    private static int nextId(Connection connection, String table, String column)
            throws SQLException {
        if (connection.getAutoCommit()) {
            throw new SQLException("Automatic ID allocation requires a transaction.");
        }
        // Serialize inserts, including inserts made by other database clients.
        try (Statement statement = connection.createStatement()) {
            statement.execute("LOCK TABLE " + table + " IN SHARE ROW EXCLUSIVE MODE");
            try (ResultSet result = statement.executeQuery(
                    "SELECT COALESCE(MAX(" + column + "), 0)::bigint + 1 FROM " + table)) {
                result.next();
                long id = result.getLong(1);
                if (id > Integer.MAX_VALUE) {
                    throw new SQLException("No more IDs are available for " + table + ".");
                }
                return (int) id;
            }
        }
    }
}
