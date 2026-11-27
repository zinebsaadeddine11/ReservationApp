package fr.appreservation.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DatabaseConnection {
    private DatabaseConnection() {}

    public static Connection getConnection() throws SQLException {
        String url = setting("app.db.url", "APP_DB_URL", "jdbc:postgresql://localhost:5432/ReservationDB");
        String user = setting("app.db.user", "APP_DB_USER", "postgres");
        String password = setting("app.db.password", "APP_DB_PASSWORD", "postgresz");
        return DriverManager.getConnection(url, user, password);
    }

    private static String setting(String property, String environment, String fallback) {
        if (System.getProperties().containsKey(property)) return System.getProperty(property);
        String value = System.getenv(environment);
        return value == null ? fallback : value;
    }
}
