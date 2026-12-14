package com.ecommerce.util;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Manages JDBC connections to the MySQL 8 database.
 * Loads credentials from environment variables first, falling back to an external
 * gitignored config.properties file. Never hardcodes database passwords.
 */
public final class DBConnection {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/ecommerce_shop?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String CONFIG_FILE = "config.properties";

    private static String dbUrl;
    private static String dbUser;
    private static String dbPassword;
    private static boolean initialized = false;

    private DBConnection() {
    }

    private static synchronized void loadConfig() throws SQLException {
        if (initialized) {
            return;
        }
        Properties props = new Properties();
        try (InputStream in = new FileInputStream(CONFIG_FILE)) {
            props.load(in);
        } catch (IOException ignored) {
            // config.properties is optional when environment variables are provided
        }

        dbUrl = resolve("ECOMMERCE_DB_URL", props.getProperty("db.url"), DEFAULT_URL);
        dbUser = resolve("ECOMMERCE_DB_USER", props.getProperty("db.user"), null);
        dbPassword = resolve("ECOMMERCE_DB_PASSWORD", props.getProperty("db.password"), null);

        if (dbUser == null || dbUser.isBlank() || dbPassword == null) {
            throw new SQLException(
                    "Database credentials are not configured. Set ECOMMERCE_DB_USER and ECOMMERCE_DB_PASSWORD " +
                    "environment variables or create config.properties from config.properties.example.");
        }

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL Connector/J driver not found on classpath.", e);
        }
        initialized = true;
    }

    private static String resolve(String envKey, String propVal, String fallback) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        if (propVal != null && !propVal.isBlank()) {
            return propVal.trim();
        }
        return fallback;
    }

    public static Connection getConnection() throws SQLException {
        loadConfig();
        return DriverManager.getConnection(dbUrl, dbUser, dbPassword);
    }

    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && conn.isValid(3);
        } catch (SQLException e) {
            return false;
        }
    }
}
