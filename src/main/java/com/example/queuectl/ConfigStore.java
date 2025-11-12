package com.example.queuectl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class ConfigStore {
    private final Connection conn;

    public ConfigStore(Connection conn) throws SQLException {
        this.conn = conn;
        try (Statement s = conn.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS config (k TEXT PRIMARY KEY, v TEXT)");
        }
    }

    /**
     * Sets a configuration key-value pair. Updates if key already exists.
     */
    public void set(String key, String value) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO config(k, v) VALUES(?, ?) ON CONFLICT(k) DO UPDATE SET v=excluded.v"
        )) {
            ps.setString(1, key);
            ps.setString(2, value);
            ps.executeUpdate();
        }
    }

    public String get(String key, String defaultValue) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT v FROM config WHERE k = ?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("v");
                }
                return defaultValue;
            }
        }
    }
}
