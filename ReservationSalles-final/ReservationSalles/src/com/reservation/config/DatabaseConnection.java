package com.reservation.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Fournit une connexion JDBC (une connexion par opération => thread-safe). Paramètres lus dans config.properties. */
public final class DatabaseConnection {
    private DatabaseConnection() { }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                AppConfig.get("db.url"), AppConfig.get("db.user"), AppConfig.get("db.password"));
    }
}
