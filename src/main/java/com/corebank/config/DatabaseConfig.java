package com.corebank.config;

import com.corebank.exception.DatabaseOperationException;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public final class DatabaseConfig {

    private static volatile DatabaseConfig instance;

    private final String url;
    private final String username;
    private final String password;

    private DatabaseConfig() {
        Properties props = new Properties();
        boolean loaded = false;

        try (InputStream in = DatabaseConfig.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in != null) {
                props.load(in);
                loaded = true;
            }
        } catch (IOException ignored) {
        }

        // Fallback to local resources directory if not packaged on classpath
        if (!loaded) {
            try (InputStream in = new FileInputStream("src/main/resources/db.properties")) {
                props.load(in);
            } catch (IOException ignored) {
            }
        }

        this.url = props.getProperty(
                "db.url",
                "jdbc:mysql://localhost:3306/core_banking_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata"
        );
        this.username = props.getProperty("db.username", "root");
        this.password = props.getProperty("db.password", "root");

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("MySQL JDBC Driver not found on classpath.", e);
        }
    }

    public static DatabaseConfig getInstance() {
        if (instance == null) {
            synchronized (DatabaseConfig.class) {
                if (instance == null) {
                    instance = new DatabaseConfig();
                }
            }
        }
        return instance;
    }

    public Connection getConnection() throws DatabaseOperationException {
        try {
            return DriverManager.getConnection(url, username, password);
        } catch (SQLException e) {
            throw new DatabaseOperationException(
                    "Unable to connect to database. Check MySQL service and db.properties.", e);
        }
    }

    public boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (Exception e) {
            return false;
        }
    }
}
