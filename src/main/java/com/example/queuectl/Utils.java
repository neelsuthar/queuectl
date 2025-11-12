package com.example.queuectl;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Utility class providing helper methods for database connections and setup.
 */
public class Utils {

    /**
     * Opens (or creates) a persistent SQLite database named queuectl.db in the working directory.
     *
     * @return JDBC Connection object
     * @throws SQLException if connection fails
     */
    public static Connection openDb() throws SQLException {
        // Database file will be created automatically in the current working directory.
        String url = "jdbc:sqlite:queuectl.db";
        return DriverManager.getConnection(url);
    }
}
